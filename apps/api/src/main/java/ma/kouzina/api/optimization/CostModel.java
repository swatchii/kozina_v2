package ma.kouzina.api.optimization;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import ma.kouzina.api.budget.BasketCostCalculator;
import ma.kouzina.api.budget.BasketCostCalculator.BasketLine;
import ma.kouzina.api.optimization.EngineModels.Catalog;
import ma.kouzina.api.optimization.EngineModels.MealAssignment;
import ma.kouzina.api.optimization.EngineModels.PriceOption;
import ma.kouzina.api.optimization.EngineModels.RecipeCandidate;
import ma.kouzina.api.optimization.EngineModels.ShoppingLine;

/**
 * Costs a set of meals as one consolidated basket (docs/BUDGET-ENGINE.md §4).
 *
 * <p>Quantities are aggregated per ingredient across all meals, pantry is deducted, then each ingredient is
 * pack-rounded on its cheapest purchase option. Pack rounding per ingredient (not per meal) is what makes
 * reusing an ingredient across meals cheaper.</p>
 */
public final class CostModel {

    public static final int MAX_PRICE_AGE_DAYS = 45;

    public record Costing(
            List<ShoppingLine> lines,
            long totalCentimes,
            List<Long> mealCostsCentimes,
            Set<Long> unpricedIngredientIds,
            Set<Long> staleIngredientIds) {
    }

    private final Catalog catalog;
    private final Map<Long, BigDecimal> pantry;
    private final LocalDate asOf;

    public CostModel(Catalog catalog, Map<Long, BigDecimal> pantry, LocalDate asOf) {
        this.catalog = catalog;
        this.pantry = pantry == null ? Map.of() : pantry;
        this.asOf = asOf;
    }

    /** Total basket cost only; used inside the search loop. */
    public long total(List<MealAssignment> meals) {
        long total = 0L;
        for (Map.Entry<Long, BigDecimal> e : aggregate(meals).entrySet()) {
            ShoppingLine line = resolve(e.getKey(), e.getValue());
            total += line.lineTotalCentimes();
        }
        return total;
    }

    public Costing cost(List<MealAssignment> meals) {
        List<ShoppingLine> lines = new ArrayList<>();
        Set<Long> unpriced = new TreeSet<>();
        Set<Long> stale = new TreeSet<>();
        long total = 0L;
        for (Map.Entry<Long, BigDecimal> e : aggregate(meals).entrySet()) {
            ShoppingLine line = resolve(e.getKey(), e.getValue());
            lines.add(line);
            total += line.lineTotalCentimes();
            if (!line.priced() && line.requiredQty().compareTo(line.pantryQty()) > 0) {
                unpriced.add(line.ingredientId());
            }
            if (line.productId() != null && isStale(line.productId(), line.ingredientId())) {
                stale.add(line.ingredientId());
            }
        }
        List<Long> mealCosts = meals.stream().map(this::mealValue).toList();
        return new Costing(List.copyOf(lines), total, mealCosts, unpriced, stale);
    }

    /**
     * Value of the ingredients a meal consumes, at the cheapest per-unit price, before pantry and pack rounding.
     * Meal values therefore do not sum to the basket total; the basket total is the amount actually spent.
     */
    public long mealValue(MealAssignment meal) {
        RecipeCandidate recipe = catalog.recipes().get(meal.recipeId());
        if (recipe == null) {
            return 0L;
        }
        BigDecimal value = BigDecimal.ZERO;
        for (Map.Entry<Long, BigDecimal> e : recipe.perServing().entrySet()) {
            BigDecimal unitPrice = cheapestUnitPrice(e.getKey());
            if (unitPrice != null) {
                value = value.add(e.getValue().multiply(BigDecimal.valueOf(meal.servings())).multiply(unitPrice));
            }
        }
        return value.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private Map<Long, BigDecimal> aggregate(List<MealAssignment> meals) {
        Map<Long, BigDecimal> required = new TreeMap<>();
        for (MealAssignment meal : meals) {
            RecipeCandidate recipe = catalog.recipes().get(meal.recipeId());
            if (recipe == null) {
                continue;
            }
            BigDecimal servings = BigDecimal.valueOf(meal.servings());
            recipe.perServing().forEach((ingredientId, qty) ->
                    required.merge(ingredientId, qty.multiply(servings), BigDecimal::add));
        }
        return required;
    }

    private ShoppingLine resolve(long ingredientId, BigDecimal required) {
        BigDecimal pantryQty = pantry.getOrDefault(ingredientId, BigDecimal.ZERO);
        List<PriceOption> options = catalog.optionsByIngredient().getOrDefault(ingredientId, List.of());
        BigDecimal net = required.subtract(pantryQty).max(BigDecimal.ZERO);

        if (net.signum() == 0) {
            return new ShoppingLine(ingredientId, required, pantryQty, BigDecimal.ZERO, 0L, null, 0L, 0L, true);
        }
        if (options.isEmpty()) {
            return new ShoppingLine(ingredientId, required, pantryQty, BigDecimal.ZERO, 0L, null, 0L, 0L, false);
        }

        BasketLine best = null;
        PriceOption bestOption = null;
        for (PriceOption option : options.stream().sorted(Comparator.comparingLong(PriceOption::productId)).toList()) {
            BasketLine line = BasketCostCalculator.resolve(
                    String.valueOf(ingredientId), required, pantryQty, option.packSize(), option.priceCentimes());
            if (best == null || line.lineTotalCentimes() < best.lineTotalCentimes()) {
                best = line;
                bestOption = option;
            }
        }
        return new ShoppingLine(ingredientId, required, pantryQty, best.purchaseQty(), best.packCount(),
                bestOption.productId(), bestOption.priceCentimes(), best.lineTotalCentimes(), true);
    }

    private BigDecimal cheapestUnitPrice(long ingredientId) {
        BigDecimal best = null;
        for (PriceOption option : catalog.optionsByIngredient().getOrDefault(ingredientId, List.of())) {
            BigDecimal unit = BigDecimal.valueOf(option.priceCentimes()).divide(option.packSize(), 6, RoundingMode.HALF_UP);
            if (best == null || unit.compareTo(best) < 0) {
                best = unit;
            }
        }
        return best;
    }

    private boolean isStale(long productId, long ingredientId) {
        if (asOf == null) {
            return false;
        }
        return catalog.optionsByIngredient().getOrDefault(ingredientId, List.of()).stream()
                .filter(o -> o.productId() == productId)
                .anyMatch(o -> o.observedOn() != null && o.observedOn().isBefore(asOf.minusDays(MAX_PRICE_AGE_DAYS)));
    }
}
