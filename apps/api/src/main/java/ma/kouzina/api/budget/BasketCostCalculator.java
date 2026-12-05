package ma.kouzina.api.budget;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Deterministic basket cost calculator (pure Java, no Spring/JPA).
 *
 * <p>Implements the cost model from docs/BUDGET-ENGINE.md: pantry deduction, pack rounding and integer centime totals.</p>
 */
public final class BasketCostCalculator {

    public record BasketLine(
            String ingredientCode,
            BigDecimal requiredQty,
            BigDecimal pantryQty,
            BigDecimal purchaseQty,
            long packCount,
            long unitPriceCentimes,
            boolean priceable,
            long lineTotalCentimes) {

        public boolean isCoveredByPantry() {
            return purchaseQty.compareTo(BigDecimal.ZERO) == 0;
        }
    }

    private BasketCostCalculator() {
    }

    public static BasketLine resolve(String ingredientCode, BigDecimal requiredQty, BigDecimal pantryQty,
            BigDecimal packSize, Long unitPriceCentimes) {
        BigDecimal required = requiredQty == null ? BigDecimal.ZERO : requiredQty;
        BigDecimal pantry = pantryQty == null ? BigDecimal.ZERO : pantryQty;
        BigDecimal net = required.subtract(pantry).max(BigDecimal.ZERO);

        boolean priceable = packSize != null && packSize.signum() > 0 && unitPriceCentimes != null && unitPriceCentimes > 0;
        BigDecimal purchaseQty = BigDecimal.ZERO;
        long packCount = 0L;
        long lineTotal = 0L;

        if (priceable) {
            BigDecimal packs = net.divide(packSize, 0, RoundingMode.CEILING);
            packCount = packs.longValueExact();
            purchaseQty = packSize.multiply(BigDecimal.valueOf(packCount));
            lineTotal = packCount * unitPriceCentimes;
        }

        return new BasketLine(
                ingredientCode,
                required,
                pantry,
                purchaseQty,
                packCount,
                priceable ? unitPriceCentimes : 0L,
                priceable,
                lineTotal);
    }

    public static long totalCentimes(List<BasketLine> lines) {
        return lines.stream().mapToLong(BasketLine::lineTotalCentimes).sum();
    }
}
