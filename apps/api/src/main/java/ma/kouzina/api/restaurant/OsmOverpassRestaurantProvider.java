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
import java.util.List;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class OsmOverpassRestaurantProvider implements RestaurantProvider {
    private static final String[] ENDPOINTS = {
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter"
    };
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper();

    @Override public String source() { return "OSM_OVERPASS"; }
    @Override public boolean enabled() { return true; }

    @Override
    public List<RestaurantSuggestion> search(double lat, double lon, int radiusMeters, String query, int limit) throws Exception {
        String qFilter = (query == null || query.isBlank()) ? "" : "[~\"name|cuisine\"~\"" + escapeRegex(query.trim()) + "\",i]";
        String overpassQl = "[out:json][timeout:20];(" 
                + "node[\"amenity\"~\"restaurant|cafe|fast_food\"](around:" + radiusMeters + "," + lat + "," + lon + ")" + qFilter + ";"
                + "way[\"amenity\"~\"restaurant|cafe|fast_food\"](around:" + radiusMeters + "," + lat + "," + lon + ")" + qFilter + ";"
                + "relation[\"amenity\"~\"restaurant|cafe|fast_food\"](around:" + radiusMeters + "," + lat + "," + lon + ")" + qFilter + ";"
                + ");out center tags " + Math.max(limit, 20) + ";";

        String body = "data=" + URLEncoder.encode(overpassQl, StandardCharsets.UTF_8);
        Exception lastError = null;
        JsonNode root = null;
        for (String endpoint : ENDPOINTS) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(endpoint))
                        .timeout(Duration.ofSeconds(20))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .header("User-Agent", "Kouzina/1.0 (meal planner)")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
                HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() != 200) { lastError = new RuntimeException("HTTP " + resp.statusCode()); continue; }
                try {
                    root = json.readTree(resp.body());
                    if (root != null && root.has("elements")) break;
                    lastError = new RuntimeException("Invalid Overpass response");
                    root = null;
                } catch (Exception ex) { lastError = ex; root = null; }
            } catch (Exception ex) { lastError = ex; root = null; }
        }
        if (root == null) throw lastError != null ? lastError : new RuntimeException("No provider response");

        List<RestaurantSuggestion> items = new ArrayList<>();
        for (JsonNode el : root.path("elements")) {
            JsonNode tags = el.path("tags");
            String name = text(tags, "name");
            if (name == null || name.isBlank()) continue;
            double rLat = el.has("lat") ? el.path("lat").asDouble() : el.path("center").path("lat").asDouble(Double.NaN);
            double rLon = el.has("lon") ? el.path("lon").asDouble() : el.path("center").path("lon").asDouble(Double.NaN);
            if (Double.isNaN(rLat) || Double.isNaN(rLon)) continue;
            String cuisine = text(tags, "cuisine");
            String address = buildAddress(tags);
            String phone = firstNonBlank(text(tags, "phone"), text(tags, "contact:phone"));
            String website = firstNonBlank(text(tags, "website"), text(tags, "contact:website"));
            String opening = text(tags, "opening_hours");
            String osmType = el.path("type").asText("node");
            long osmId = el.path("id").asLong();
            String externalId = osmType + "/" + osmId;
            double dist = distanceMeters(lat, lon, rLat, rLon);
            items.add(new RestaurantSuggestion(externalId, source(), name, cuisine, address, rLat, rLon, dist,
                    null, null, null,
                    "https://www.openstreetmap.org/" + osmType + "/" + osmId,
                    opening, phone, website));
        }
        items.sort(Comparator.comparingDouble(s -> s.distanceMeters() == null ? Double.MAX_VALUE : s.distanceMeters()));
        if (items.size() > limit) return new ArrayList<>(items.subList(0, limit));
        return items;
    }

    private static String text(JsonNode tags, String key) {
        JsonNode n = tags.get(key);
        if (n == null || n.isNull()) return null;
        String v = n.asText();
        return (v == null || v.isBlank()) ? null : v.trim();
    }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return null;
    }
    private static String buildAddress(JsonNode tags) {
        String street = text(tags, "addr:street");
        String housenumber = text(tags, "addr:housenumber");
        String city = text(tags, "addr:city");
        String suburb = text(tags, "addr:suburb");
        List<String> parts = new ArrayList<>();
        if (street != null) parts.add(housenumber != null ? (housenumber + " " + street) : street);
        if (suburb != null) parts.add(suburb);
        if (city != null) parts.add(city);
        if (parts.isEmpty()) return null;
        return String.join(", ", parts);
    }
    private static String escapeRegex(String q) { return q.replace("\\", "\\\\").replace("\"", "\\\""); }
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
