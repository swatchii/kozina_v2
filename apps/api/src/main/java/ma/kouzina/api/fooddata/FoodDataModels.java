package ma.kouzina.api.fooddata;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class FoodDataModels {
    private FoodDataModels() { }
    public enum Status { AVAILABLE, NOT_FOUND, UNAVAILABLE, RATE_LIMITED, DISABLED }
    public enum Provider { OPEN_FOOD_FACTS, OPEN_PRICES }
    public record Source(String name, String url, String license, String licenseUrl, String environment) { }
    public record Lookup<T>(Status status, T data, Source source, Instant fetchedAt, boolean cached) {
        Lookup<T> asCached() { return new Lookup<>(status, data, source, fetchedAt, true); }
    }
    public record Nutrient(String code, BigDecimal value, String unit, String modifier) { }
    public record Nutrition(String basis, String preparation, List<Nutrient> nutrients) { }
    public record Product(String barcode, String name, String brands, String quantity, String ingredients,
                          List<String> allergens, List<String> traces, Nutrition nutrition, Instant modifiedAt) { }
    public record Price(long id, long amountCentimes, String currency, String pricePer, LocalDate observedOn,
                        boolean olderThan30Days, boolean discounted, String discountType, String store, String city,
                        String countryCode, String sourceUrl) { }
    public record Prices(String barcode, String countryCode, String currency, List<Price> observations) { }
}
