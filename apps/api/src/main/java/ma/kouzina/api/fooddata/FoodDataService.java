package ma.kouzina.api.fooddata;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.error.ErrorCode;
import static ma.kouzina.api.fooddata.FoodDataModels.*;

@Service
public final class FoodDataService {
    private static final String LICENSE = "https://opendatacommons.org/licenses/odbl/1-0/";
    private static final ZoneId MOROCCO = ZoneId.of("Africa/Casablanca");
    private final FoodDataGateway gateway;
    private final Clock clock;
    private final FoodDataCache<Product> products;
    private final FoodDataCache<Prices> prices;
    public FoodDataService(FoodDataGateway gateway, Clock clock) {
        this.gateway = gateway; this.clock = clock;
        products = new FoodDataCache<>(clock, Duration.ofHours(24));
        prices = new FoodDataCache<>(clock, Duration.ofHours(1));
    }

    public Lookup<Product> product(String barcode, String locale) {
        validateBarcode(barcode); validateLocale(locale);
        Source source = new Source("Open Food Facts", "https://world.openfoodfacts.org/product/" + barcode,
                "ODbL-1.0", LICENSE, gateway.environment());
        return products.get(barcode + ":" + locale, source, () -> {
            String fields = "code,product_name,product_name_" + locale + ",brands,quantity,ingredients_text,ingredients_text_"
                    + locale + ",allergens_tags,traces_tags,nutrition,last_modified_t";
            JsonNode root = gateway.get(Provider.OPEN_FOOD_FACTS, "/api/v3.6/product/" + barcode + ".json?lc=" + locale + "&fields=" + fields);
            JsonNode p = root.path("product");
            if (root.path("result").path("id").asText().equals("product_not_found") || root.path("status").asText().equals("not_found")) return null;
            if (!p.isObject() || !sameBarcode(barcode, text(p, "code", 14))) throw malformed();
            return new Product(barcode, first(text(p, "product_name_" + locale, 250), text(p, "product_name", 250), barcode),
                    text(p, "brands", 250), text(p, "quantity", 100),
                    first(text(p, "ingredients_text_" + locale, 6000), text(p, "ingredients_text", 6000)),
                    tags(p.path("allergens_tags")), tags(p.path("traces_tags")), nutrition(p.path("nutrition")),
                    modified(p.path("last_modified_t")));
        });
    }

    public Lookup<Prices> prices(String barcode) {
        validateBarcode(barcode);
        Source source = new Source("Open Prices · Open Food Facts", "https://prices.openfoodfacts.org/products/" + barcode,
                "ODbL-1.0", LICENSE, gateway.environment());
        return prices.get(barcode, source, () -> {
            LocalDate today = LocalDate.ofInstant(clock.instant(), MOROCCO);
            JsonNode root = gateway.get(Provider.OPEN_PRICES, "/api/v1/prices?product_code=" + barcode
                    + "&currency=MAD&location__osm_address_country_code=ma&date__gte=" + today.minusDays(90)
                    + "&date__lte=" + today + "&kind=COMMUNITY&duplicate_of__isnull=true&size=10&order_by=-date");
            if (!root.path("items").isArray()) throw malformed();
            List<Price> out = new ArrayList<>();
            for (JsonNode row : root.path("items")) {
                if (out.size() >= 10) break;
                try {
                    if (!sameBarcode(barcode, text(row, "product_code", 14)) || !"MAD".equals(text(row, "currency", 3))
                            || !"PRODUCT".equals(text(row, "type", 20))
                            || !"ma".equalsIgnoreCase(text(row.path("location"), "osm_address_country_code", 2))
                            || !row.path("duplicate_of").isMissingNode() && !row.path("duplicate_of").isNull()) continue;
                    LocalDate date = LocalDate.parse(row.path("date").asText());
                    if (date.isAfter(today) || date.isBefore(today.minusDays(90))) continue;
                    BigDecimal amount = decimal(row.path("price"));
                    if (amount == null || amount.signum() <= 0 || amount.compareTo(new BigDecimal("1000000")) > 0) continue;
                    long centimes = amount.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
                    long id = row.path("id").asLong(0);
                    if (id <= 0) continue;
                    String per = text(row, "price_per", 20);
                    if (!Set.of("UNIT", "KILOGRAM", "LITER").contains(per == null ? "" : per)) per = "UNKNOWN";
                    out.add(new Price(id, centimes, "MAD", per, date, date.isBefore(today.minusDays(30)),
                            row.path("price_is_discounted").asBoolean(false), text(row, "discount_type", 40),
                            text(row.path("location"), "osm_name", 250), text(row.path("location"), "osm_address_city", 150),
                            "MA", "https://prices.openfoodfacts.org/api/v1/prices/" + id));
                } catch (RuntimeException invalidRow) { /* Skip malformed observations; never guess an amount or unit. */ }
            }
            out.sort(Comparator.comparing(Price::observedOn).reversed().thenComparingLong(Price::id));
            return new Prices(barcode, "MA", "MAD", List.copyOf(out));
        });
    }

    private static Nutrition nutrition(JsonNode nutrition) {
        JsonNode set = nutrition.path("aggregated_set");
        String basis = text(set, "per", 20), preparation = text(set, "preparation", 20);
        if (!Set.of("100g", "100ml").contains(basis == null ? "" : basis)
                || !Set.of("as_sold", "prepared").contains(preparation == null ? "" : preparation)) return null;
        List<Nutrient> out = new ArrayList<>();
        for (String code : List.of("energy-kcal", "proteins", "carbohydrates", "fat", "sugars", "fiber", "salt")) {
            JsonNode n = set.path("nutrients").path(code);
            BigDecimal value = decimal(n.path("value"));
            String unit = text(n, "unit", 10);
            if (value == null || value.signum() < 0 || value.compareTo(new BigDecimal("1000000")) > 0
                    || !(code.equals("energy-kcal") ? "kcal".equals(unit) : Set.of("g", "mg", "µg").contains(unit == null ? "" : unit))) continue;
            String modifier = text(n, "modifier", 2);
            if (!Set.of("<", ">", "~", "≤", "≥").contains(modifier == null ? "" : modifier)) modifier = "";
            out.add(new Nutrient(code, value, unit, modifier));
        }
        return out.isEmpty() ? null : new Nutrition(basis, preparation, List.copyOf(out));
    }
    private static Instant modified(JsonNode n) {
        long value = n.asLong(0);
        return value > 0 && value < 4102444800L ? Instant.ofEpochSecond(value) : null;
    }
    private static BigDecimal decimal(JsonNode n) {
        if (!n.isNumber() && !n.isTextual()) return null;
        try { return new BigDecimal(n.asText()); } catch (RuntimeException invalid) { return null; }
    }
    private static List<String> tags(JsonNode n) {
        List<String> out = new ArrayList<>();
        if (n.isArray()) for (JsonNode tag : n) {
            if (out.size() >= 30) break;
            if (tag.isTextual() && tag.asText().length() <= 100) out.add(tag.asText());
        }
        return List.copyOf(out);
    }
    private static String text(JsonNode n, String field, int max) {
        JsonNode v = n.path(field);
        if (!v.isTextual() || v.asText().isBlank()) return null;
        String value = v.asText().strip();
        return value.substring(0, Math.min(max, value.length()));
    }
    private static String first(String... values) { for (String v : values) if (v != null) return v; return null; }
    private static boolean sameBarcode(String a, String b) {
        return b != null && b.matches("[0-9]{8,14}") && a.replaceFirst("^0+(?!$)", "").equals(b.replaceFirst("^0+(?!$)", ""));
    }
    private static FoodDataGateway.Failure malformed() { return new FoodDataGateway.Failure(Status.UNAVAILABLE, Duration.ofMinutes(1)); }
    private static void validateBarcode(String barcode) {
        if (barcode == null || !barcode.matches("(?:[0-9]{8}|[0-9]{12,14})"))
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, "Enter a barcode of 8, 12, 13 or 14 digits.");
    }
    private static void validateLocale(String locale) {
        if (!Set.of("fr", "ar", "en").contains(locale == null ? "" : locale))
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, "Supported languages: fr, ar, en.");
    }
}
