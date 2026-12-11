package ma.kouzina.api.security;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

/** Bounded single-instance limiter; replace with a shared store before horizontally scaling. */
public final class WindowRateLimiter {
    private record Window(long start, int count) { }
    private final Map<String, Window> windows = new HashMap<>();
    private final Clock clock;
    private final int capacity;
    public WindowRateLimiter(Clock clock, int capacity) { this.clock = clock; this.capacity = capacity; }
    public synchronized boolean allow(String key, int limit) {
        long now = clock.millis();
        Window current = windows.get(key);
        if (current == null || now - current.start() >= 60000) {
            if (windows.size() >= capacity) windows.entrySet().removeIf(e -> now - e.getValue().start() >= 60000);
            if (current == null && windows.size() >= capacity) return false;
            windows.put(key, new Window(now, 1)); return true;
        }
        if (current.count() >= limit) return false;
        windows.put(key, new Window(current.start(), current.count() + 1)); return true;
    }
}
