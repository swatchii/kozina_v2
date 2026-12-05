package ma.kouzina.api.budget;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BasketCostCalculatorTest {

    @Test
    void packRoundingAppliesAfterPantryDeduction() {
        // Required 200g, pantry 50g → net 150g, one 250g pack → purchase 250g at 800 centimes.
        BasketCostCalculator.BasketLine line = BasketCostCalculator.resolve(
                "lentil", new BigDecimal("200"), new BigDecimal("50"), new BigDecimal("250"), 800L);

        assertThat(line.purchaseQty()).isEqualByComparingTo(new BigDecimal("250"));
        assertThat(line.packCount()).isEqualTo(1L);
        assertThat(line.lineTotalCentimes()).isEqualTo(800L);
    }

    @Test
    void fullyCoveredByPantryBuysNothing() {
        BasketCostCalculator.BasketLine line = BasketCostCalculator.resolve(
                "olive_oil", new BigDecimal("50"), new BigDecimal("100"), new BigDecimal("1000"), 1200L);

        assertThat(line.isCoveredByPantry()).isTrue();
        assertThat(line.purchaseQty()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(line.lineTotalCentimes()).isZero();
    }

    @Test
    void goldenFixtureBasketTotalsAreExactIntegerCentimes() {
        // Fixture basket: rice 400g from a 1kg pack (2500), lentils net of pantry (800).
        List<BasketCostCalculator.BasketLine> lines = List.of(
                BasketCostCalculator.resolve("rice", new BigDecimal("400"), BigDecimal.ZERO, new BigDecimal("1000"), 2500L),
                BasketCostCalculator.resolve("lentils", new BigDecimal("200"), new BigDecimal("50"), new BigDecimal("250"), 800L));

        long total = BasketCostCalculator.totalCentimes(lines);

        assertThat(total).isEqualTo(3300L);
    }

    @Test
    void unpriceableIngredientsProduceNoCostAndAreExcludedFromTotals() {
        BasketCostCalculator.BasketLine line = BasketCostCalculator.resolve(
                "unknown_ingredient", new BigDecimal("100"), BigDecimal.ZERO, new BigDecimal("250"), null);

        assertThat(line.priceable()).isFalse();
        assertThat(line.lineTotalCentimes()).isZero();
    }
}
