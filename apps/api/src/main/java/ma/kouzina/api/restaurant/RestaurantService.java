package ma.kouzina.api.restaurant;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Provider-agnostic restaurant search. Default provider is OSM Overpass (free, no key).
 * Additional providers can be added as RestaurantProvider beans and will only be used when enabled/configured.
 * No paid provider is activated by default.
 */
@Service
public class RestaurantService {

    private final List<RestaurantProvider> providers;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper();

    public RestaurantService(List<RestaurantProvider> providers) {
        this.providers = providers;
    }

    public RestaurantSearchResponse search(double lat, double lon, Integer radiusMeters, String query, String mealType,
            String cuisine, Integer limit) {
        int radius = radiusMeters == null ? 3000 : Math.max(200, Math.min(radiusMeters, 15000));
        int lim = limit == null ? 20 : Math.max(1, Math.min(limit, 50));
        List<RestaurantSuggestion> merged = new ArrayList<>();
        List<String> notices = new ArrayList<>();
        String usedSource = "NONE";

        for (RestaurantProvider provider : providers) {
            if (provider == null || !provider.enabled()) continue;
            try {
                List<RestaurantSuggestion> items = provider.search(lat, lon, radius, query, Math.max(lim, 20));
                if (items != null && !items.isEmpty()) {
                    merged.addAll(items);
                    usedSource = provider.source();
                } else if (items != null && items.isEmpty()) {
                    // empty result from a provider is not an error; keep trying others
                }
            } catch (Exception e) {
                notices.add(provider.source() + " indisponible (" + e.getClass().getSimpleName() + ")");
            }
        }

        // dedupe by externalId, then by normalized name + proximity
        Map<String, RestaurantSuggestion> byId = new LinkedHashMap<>();
        for (RestaurantSuggestion s : merged) {
            if (s == null || s.externalId() == null) continue;
            String key = (s.source() == null ? "" : s.source()) + "|" + s.externalId();
            byId.putIfAbsent(key, s);
        }
        List<RestaurantSuggestion> deduped = new ArrayList<>(byId.values());
        deduped = dedupeByNameAndDistance(deduped);

        // filters
        final String cuisineNeedle = (cuisine == null || cuisine.isBlank()) ? null : cuisine.trim().toLowerCase(Locale.ROOT);
        final String mealNeedle = mealTypeToCuisineHint(mealType);
        List<RestaurantSuggestion> filtered = new ArrayList<>();
        for (RestaurantSuggestion s : deduped) {
            String hay = ((s.cuisine() == null ? "" : s.cuisine()) + " " + (s.name() == null ? "" : s.name())).toLowerCase(Locale.ROOT);
            if (cuisineNeedle != null && !hay.contains(cuisineNeedle)) continue;
            if (mealNeedle != null && !hay.contains(mealNeedle)) {
                // don't hard-exclude; keep but prefer matches by not filtering out. keep all.
            }
            filtered.add(s);
        }

        filtered.sort(Comparator.comparingDouble(s -> s.distanceMeters() == null ? Double.MAX_VALUE : s.distanceMeters()));
        if (filtered.size() > lim) filtered = new ArrayList<>(filtered.subList(0, lim));

        String notice = null;
        if (filtered.isEmpty() && !notices.isEmpty()) {
            notice = "Service de restaurants indisponible pour le moment. Réessayez plus tard. (" + String.join("; ", notices) + ")";
        } else if (filtered.isEmpty()) {
            notice = "Aucun restaurant trouvé pour cette zone/ce filtre. Essayez un rayon plus large ou un autre lieu.";
        } else if (!notices.isEmpty()) {
            notice = "Certains fournisseurs indisponibles: " + String.join("; ", notices);
        }

        return new RestaurantSearchResponse(usedSource, lat, lon, filtered, notice);
    }

    private static List<RestaurantSuggestion> dedupeByNameAndDistance(List<RestaurantSuggestion> items) {
        List<RestaurantSuggestion> out = new ArrayList<>();
        for (RestaurantSuggestion s : items) {
            boolean dup = false;
            for (RestaurantSuggestion e : out) {
                if (sameRestaurant(s, e)) { dup = true; break; }
            }
            if (!dup) out.add(s);
        }
        return out;
    }

    private static boolean sameRestaurant(RestaurantSuggestion a, RestaurantSuggestion b) {
        if (a.externalId() != null && a.externalId().equals(b.externalId()) && safe(a.source()).equals(safe(b.source()))) return true;
        String na = norm(a.name());
        String nb = norm(b.name());
        if (na.isEmpty() || nb.isEmpty()) return false;
        if (!na.equals(nb)) return false;
        if (a.lat() == null || a.lon() == null || b.lat() == null || b.lon() == null) return true;
        return distanceMeters(a.lat(), a.lon(), b.lat(), b.lon()) < 80.0;
    }

    private static String safe(String s) { return s == null ? "" : s; }
    private static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\p{L}]+", " ").trim();
    }

    private static String mealTypeToCuisineHint(String mealType) {
        if (mealType == null) return null;
        return switch (mealType.toUpperCase(Locale.ROOT)) {
            case "BREAKFAST" -> null; // too restrictive for OSM tags
            case "LUNCH", "DINNER" -> null;
            default -> null;
        };
    }

    public List<Map<String, Object>> geocodeMorocco(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return List.of();
        try {
            String url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=6&countrycodes=ma&q="
                    + URLEncoder.encode(q, StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(12))
                    .header("User-Agent", "Kouzina/1.0 (meal planner)")
                    .header("Accept", "application/json")
                    .GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return List.of();
            JsonNode arr = json.readTree(resp.body());
            List<Map<String, Object>> out = new ArrayList<>();
            for (JsonNode n : arr) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("displayName", n.path("display_name").asText());
                m.put("lat", Double.parseDouble(n.path("lat").asText("0")));
                m.put("lon", Double.parseDouble(n.path("lon").asText("0")));
                m.put("type", n.path("type").asText(""));
                out.add(m);
            }
            return out;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
