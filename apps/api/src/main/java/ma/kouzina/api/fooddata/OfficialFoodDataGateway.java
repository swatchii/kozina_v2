package ma.kouzina.api.fooddata;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import static ma.kouzina.api.fooddata.FoodDataModels.*;

@Component
public final class OfficialFoodDataGateway implements FoodDataGateway {
    static final int MAX_BYTES = 512 * 1024;
    private final HttpClient http;
    private final ObjectMapper json;
    private final Clock clock;
    private final String environment;
    private final Map<Provider, URI> endpoints;

    @Autowired
    public OfficialFoodDataGateway(ObjectMapper json, Clock clock,
            @Value("${app.food-data.environment:production}") String environment) {
        this(json, clock, environment,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build(),
                endpoints(environment));
    }

    // Package-private injection lets contract tests use a local HTTP server; production destinations are fixed above.
    OfficialFoodDataGateway(ObjectMapper json, Clock clock, String environment, HttpClient http, Map<Provider, URI> endpoints) {
        this.json = json; this.clock = clock; this.environment = environment; this.http = http; this.endpoints = endpoints;
    }

    private static Map<Provider, URI> endpoints(String mode) {
        return switch (mode) {
            case "production" -> Map.of(Provider.OPEN_FOOD_FACTS, URI.create("https://world.openfoodfacts.org"),
                    Provider.OPEN_PRICES, URI.create("https://prices.openfoodfacts.org"));
            case "staging" -> Map.of(Provider.OPEN_FOOD_FACTS, URI.create("https://world.openfoodfacts.net"),
                    Provider.OPEN_PRICES, URI.create("https://prices.openfoodfacts.net"));
            case "disabled" -> Map.of();
            default -> throw new IllegalArgumentException("FOOD_DATA_ENVIRONMENT must be production, staging or disabled");
        };
    }

    @Override public String environment() { return environment; }

    @Override public JsonNode get(Provider provider, String path) {
        if (environment.equals("disabled")) throw new Failure(Status.DISABLED, Duration.ofMinutes(1));
        // Only internally constructed paths are accepted. No arbitrary URL, redirect, credentials or outbound POST.
        if (!path.startsWith("/api/") || path.contains("..") || path.contains("\\") || path.contains("\r") || path.contains("\n"))
            throw new IllegalArgumentException("Invalid food data path");
        URI base = endpoints.get(provider);
        URI uri = base.resolve(path);
        if (!base.getAuthority().equals(uri.getAuthority())) throw new IllegalArgumentException("Invalid food data destination");
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(6))
                .header("User-Agent", "Kouzina/0.1 (+https://github.com/swatchii/kozina_v2)")
                .header("Accept", "application/json").GET();
        if (environment.equals("staging") && provider == Provider.OPEN_FOOD_FACTS)
            request.header("Authorization", "Basic b2ZmOm9mZg=="); // Public staging credentials documented by OFF.
        try {
            // A byte-array subscriber keeps the request deadline active through body completion.
            // The bounded subscriber cancels before buffering an oversized response.
            var pending = http.sendAsync(request.build(), ignored -> new BoundedBodySubscriber(MAX_BYTES));
            HttpResponse<byte[]> response;
            try { response = pending.get(6, TimeUnit.SECONDS); }
            catch (Exception failure) { pending.cancel(true); throw failure; }
            int status = response.statusCode();
            if (status == 429 || status == 503) throw new Failure(status == 429 ? Status.RATE_LIMITED : Status.UNAVAILABLE,
                    retryAfter(response.headers().firstValue("Retry-After").orElse("60")));
            if (status == 404 && provider == Provider.OPEN_FOOD_FACTS) return json.createObjectNode().put("status", "not_found");
            if (status != 200 || !response.headers().firstValue("Content-Type").orElse("").toLowerCase(java.util.Locale.ROOT).contains("json"))
                throw new Failure(Status.UNAVAILABLE, Duration.ofMinutes(1));
            JsonNode body = json.readTree(response.body());
            if (body == null || !body.isObject()) throw new Failure(Status.UNAVAILABLE, Duration.ofMinutes(1));
            return body;
        } catch (Failure ex) { throw ex; }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt(); throw new Failure(Status.UNAVAILABLE, Duration.ofMinutes(1));
        } catch (Exception ex) { throw new Failure(Status.UNAVAILABLE, Duration.ofMinutes(1)); }
    }

    private Duration retryAfter(String header) {
        try { return Duration.ofSeconds(Math.max(60, Math.min(604800, Long.parseLong(header)))); }
        catch (RuntimeException ignored) {
            try {
                long seconds = Duration.between(clock.instant(), ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()).getSeconds();
                return Duration.ofSeconds(Math.max(60, Math.min(604800, seconds)));
            } catch (RuntimeException invalid) { return Duration.ofMinutes(1); }
        }
    }
}
