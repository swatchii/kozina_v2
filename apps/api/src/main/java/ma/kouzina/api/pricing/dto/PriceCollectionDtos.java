package ma.kouzina.api.pricing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ma.kouzina.api.common.money.Money;

/** Request/response types for admin price collection. */
public final class PriceCollectionDtos {

    private PriceCollectionDtos() {
    }

    /** One wholesale bulletin. Prices are per kg, in centimes. Rejected as a whole if any row is invalid. */
    public record ImportReferenceRequest(
            @NotBlank @Size(max = 80) String market,
            @NotNull LocalDate weekOf,
            @NotBlank @Size(max = 120) String sourceName,
            @Size(max = 500) String sourceUrl,
            @NotEmpty @Size(max = 200) List<@Valid ReferenceRow> rows) {
    }

    public record ReferenceRow(
            @NotBlank String ingredientCode,
            @NotNull @Positive Long minCentimes,
            @NotNull @Positive Long maxCentimes) {
    }

    public record ReferencePriceResponse(
            Long ingredientId,
            String ingredientCode,
            String market,
            LocalDate weekOf,
            Money minPerKg,
            Money maxPerKg,
            String sourceName,
            String sourceUrl) {
    }

    /** Shelf prices seen in a store. The product (store + pack size) is created if it does not exist yet. */
    public record ShelfPricesRequest(@NotEmpty @Size(max = 200) List<@Valid ShelfPriceEntry> entries) {
    }

    public record ShelfPriceEntry(
            @NotNull Long storeId,
            @NotNull Long ingredientId,
            @NotNull @Positive BigDecimal packSize,
            @Size(max = 120) String productName,
            @NotNull @Positive Long priceCentimes,
            LocalDate observedOn,
            @Size(max = 255) String note) {
    }

    /** @param warning set when the price looks implausible next to the latest wholesale band; the price is saved */
    public record ShelfPriceResult(
            Long productId,
            String productName,
            String storeName,
            Money price,
            LocalDate observedOn,
            boolean productCreated,
            String warning) {
    }

    public record ChecklistItem(
            Long ingredientId,
            String code,
            String name,
            String baseUnit,
            int recipeCount,
            boolean priced,
            ReferencePriceResponse reference,
            List<ChecklistProduct> products) {
    }

    public record ChecklistProduct(
            Long productId,
            String name,
            BigDecimal packSize,
            Long storeId,
            String storeName,
            Money latestPrice,
            LocalDate observedOn,
            boolean stale) {
    }
}
