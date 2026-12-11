package ma.kouzina.api.fooddata;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.function.Supplier;
import static ma.kouzina.api.fooddata.FoodDataModels.*;

/** One bounded cache/rolling request budget per provider, shared by every user in this instance. */
final class FoodDataCache<T> {
    private record Entry<T>(Lookup<T> value, Instant expires) { }
    private final LinkedHashMap<String, Entry<T>> entries = new LinkedHashMap<>(16, .75f, true);
    private final ArrayDeque<Instant> requests = new ArrayDeque<>();
    private final Clock clock;
    private final Duration ttl;
    private Instant blockedUntil = Instant.MIN;
    private Status blockedStatus = Status.UNAVAILABLE;
    FoodDataCache(Clock clock, Duration ttl) { this.clock = clock; this.ttl = ttl; }

    // Single-flight for cache misses, independent locks for nutrition and prices. No automatic retries.
    synchronized Lookup<T> get(String key, Source source, Supplier<T> load) {
        Instant now = clock.instant();
        Entry<T> entry = entries.get(key);
        if (entry != null && now.isBefore(entry.expires())) return entry.value().asCached();
        entries.remove(key);
        if (now.isBefore(blockedUntil)) return new Lookup<>(blockedStatus, null, source, null, false);
        while (!requests.isEmpty() && !requests.peekFirst().isAfter(now.minusSeconds(60))) requests.removeFirst();
        if (requests.size() >= 12) return new Lookup<>(Status.RATE_LIMITED, null, source, null, false);
        requests.addLast(now);
        try {
            T data = load.get();
            Instant fetched = clock.instant();
            var value = new Lookup<>(data == null ? Status.NOT_FOUND : Status.AVAILABLE, data, source, fetched, false);
            entries.put(key, new Entry<>(value, fetched.plus(data == null ? Duration.ofMinutes(10) : ttl)));
            if (entries.size() > 256) entries.remove(entries.keySet().iterator().next());
            return value;
        } catch (FoodDataGateway.Failure ex) {
            blockedUntil = clock.instant().plus(ex.retryAfter); blockedStatus = ex.status;
            return new Lookup<>(ex.status, null, source, null, false);
        }
    }
}
