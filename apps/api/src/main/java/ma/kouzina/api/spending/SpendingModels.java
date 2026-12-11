package ma.kouzina.api.spending;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import jakarta.validation.constraints.*;
import ma.kouzina.api.common.money.Money;

public final class SpendingModels {
    private SpendingModels() { }
    public record Purchase(@NotNull UUID idempotencyKey, @NotNull @Min(0) @Max(1000000000) Long totalCentimes,
            @NotNull @DecimalMin("0.001") @DecimalMax("999999999") @Digits(integer=9,fraction=3) BigDecimal quantity,
            @NotNull LocalDate occurredOn) { }
    public record Receipt(UUID id, String sourceKey, String kind, Money total, BigDecimal quantity,
            String unit, LocalDate occurredOn, String description) { }
    public record Totals(long centimes, BigDecimal quantity) {
        public static final Totals ZERO=new Totals(0,BigDecimal.ZERO);
    }
    public static String shoppingKey(long listId, Long ingredientId, long itemId) {
        return "shopping:"+listId+":"+(ingredientId==null?"custom:"+itemId:"ingredient:"+ingredientId);
    }
}
