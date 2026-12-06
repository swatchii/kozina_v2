package ma.kouzina.api.optimization;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import ma.kouzina.api.optimization.EngineModels.Substitution;

/**
 * Costs a set of meals as one consolidated basket (docs/BUDGET-ENGINE.md §4).
 *
 * <p>Quantities are aggregated per ingredient across all meals, pantry is deducted, then each ingredient is
 * pack-rounded on its cheapest purchase option. Pack rounding per ingredient (not per meal) is what makes
 * reusing an ingredient across meals cheaper.</p>
 *
 * <p>With {@code singleStore} the basket first picks the store that supplies every needed ingredient for the
 * lowest total (ties by store id), then every line comes from that store. If no store covers the basket the model
 * falls back to the cheapest product per ingredient and reports no selected store, so the engine can warn.</p>
 */
public final class CostModel {

    public static final int MAX_PRICE_AGE_DAYS = 45;

    public record Costing(
            List<ShoppingLine> lines,
            long totalCentimes,
            List<Long> mealCostsCentimes,
            Set<Long> unpricedIngredientIds,
            Set<Long> staleIngredientIds,
            long wasteCentimes,
            Long storeId) {
    }

    public record Totals(long totalCentimes, long wasteCentimes) {
    }

    private final Catalog catalog;
    private final Map<Long, BigDecimal> pantry;
    private final LocalDate asOf;
    private final boolean singleStore;
    private final Map<String, Map<Long, Long>> substitutionsByMeal;

    public CostModel(Catalog catalog, Map<Long, BigDecimal> pantry, LocalDate asOf) {
        this(catalog, pantry, asOf, false, List.of());
    }

    public CostModel(Catalog catalog, Map<Long, BigDecimal> pantry, LocalDate asOf, boolean singleStore) {
        this(catalog, pantry, asOf, singleStore, List.of());
    }

    public CostModel(Catalog catalog, Map<Long, BigDecimal> pantry, LocalDate asOf, boolean singleStore,
            List<Substitution> substitutions) {
        this.catalog = catalog;
        this.pantry = pantry == null ? Map.of() : pantry;
        this.asOf = asOf;
        this.singleStore = singleStore;
        Map<String, Map<Long, Long>> byMeal = new HashMap<>();
        for (Substitution substitution : substitutions == null ? List.<Substitution>of() : substitutions) {
            byMeal.computeIfAbsent(key(substitution.date(), substitution.slot()), k -> new HashMap<>())
                    .put(substitution.fromIngredientId(), substitution.toIngredientId());
        }
        this.substitutionsByMeal = byMeal;
    }

    /** Total and waste only; used inside the search loop. */
    public Totals totalsOf(Map<Long, BigDecimal> aggregate) {
        Long store = selectedStore(aggregate);
        long total = 0L;
        long waste = 0L;
        for (Map.Entry<Long, BigDecimal> e : aggregate.entrySet()) {
            ShoppingLine line = resolve(e.getKey(), e.getValue(), store);
            total += line.lineTotalCentimes();
            waste += wasteValue(line);
        }
        return new Totals(total, waste);
    }

    /** Total basket cost only; used by tests and callers that do not need waste. */
    public long totalOf(Map<Long, BigDecimal> aggregate) {
        return totalsOf(aggregate).totalCentimes();
    }

    public Costing cost(List<MealAssignment> meals) {
        Map<Long, BigDecimal> aggregate = aggregate(meals);
        Long store = selectedStore(aggregate);
        List<ShoppingLine> lines = new ArrayList<>();
        Set<Long> unpriced = new TreeSet<>();
        Set<Long> stale = new TreeSet<>();
        long total = 0L;
        long waste = 0L;
        for (Map.Entry<Long, BigDecimal> e : aggregate.entrySet()) {
            ShoppingLine line = resolve(e.getKey(), e.getValue(), store);
            lines.add(line);
            total += line.lineTotalCentimes();
            waste += wasteValue(line);
            if (!line.priced() && line.requiredQty().compareTo(line.pantryQty()) > 0) {
                unpriced.add(line.ingredientId());
            }
            if (line.productId() != null && isStale(line.productId(), line.ingredientId())) {
                stale.add(line.ingredientId());
            }
        }
        List<Long> mealCosts = meals.stream().map(this::mealValue).toList();
        return new Costing(List.copyOf(lines), total, mealCosts, unpriced, stale, waste, store);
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
        Map<Long, Long> substitutions = substitutionsFor(meal);
        BigDecimal value = BigDecimal.ZERO;
        for (Map.Entry<Long, BigDecimal> e : recipe.perServing().entrySet()) {
            long ingredientId = substitutions.getOrDefault(e.getKey(), e.getKey());
            BigDecimal unitPrice = cheapestUnitPrice(ingredientId);
            if (unitPrice != null) {
                value = value.add(e.getValue().multiply(BigDecimal.valueOf(meal.servings())).multiply(unitPrice));
            }
        }
        return value.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    public Map<Long, BigDecimal> aggregate(List<MealAssignment> meals) {
        Map<Long, BigDecimal> required = new TreeMap<>();
        for (MealAssignment meal : meals) {
            RecipeCandidate recipe = catalog.recipes().get(meal.recipeId());
            if (recipe == null) {
                continue;
            }
            Map<Long, Long> substitutions = substitutionsFor(meal);
            BigDecimal servings = BigDecimal.valueOf(meal.servings());
            recipe.perServing().forEach((ingredientId, qty) -> {
                long target = substitutions.getOrDefault(ingredientId, ingredientId);
                required.merge(target, qty.multiply(servings), BigDecimal::add);
            });
        }
        return required;
    }

    /** Adds a recipe to an aggregate without touching the input map. */
    public Map<Long, BigDecimal> add(Map<Long, BigDecimal> aggregate, RecipeCandidate recipe, int servings) {
        Map<Long, BigDecimal> next = new TreeMap<>(aggregate);
        BigDecimal factor = BigDecimal.valueOf(servings);
        recipe.perServing().forEach((ingredientId, qty) ->
                next.merge(ingredientId, qty.multiply(factor), BigDecimal::add));
        return next;
    }

    /** Replaces one recipe by another in an aggregate without touching the input map. */
    public Map<Long, BigDecimal> replace(Map<Long, BigDecimal> aggregate, RecipeCandidate remove,
            RecipeCandidate add, int servings) {
        Map<Long, BigDecimal> next = new TreeMap<>(aggregate);
        BigDecimal factor = BigDecimal.valueOf(servings);
        remove.perServing().forEach((ingredientId, qty) ->
                subtract(next, ingredientId, qty.multiply(factor)));
        add.perServing().forEach((ingredientId, qty) ->
                next.merge(ingredientId, qty.multiply(factor), BigDecimal::add));
        return next;
    }

    /** The store that supplies the whole basket cheapest, or null when single-store mode is off/not covered. */
    public Long selectedStore(Map<Long, BigDecimal> aggregate) {
        if (!singleStore) {
            return null;
        }
        Set<Long> stores = new TreeSet<>();
        for (Map.Entry<Long, BigDecimal> e : aggregate.entrySet()) {
            if (net(e.getKey(), e.getValue()).signum() == 0) {
                continue;
            }
            for (PriceOption option : options(e.getKey())) {
                if (option.storeId() != null) {
                    stores.add(option.storeId());
                }
            }
        }
        Long best = null;
        long bestTotal = Long.MAX_VALUE;
        for (Long store : stores) {
            long total = 0L;
            boolean covers = true;
            for (Map.Entry<Long, BigDecimal> e : aggregate.entrySet()) {
                if (net(e.getKey(), e.getValue()).signum() == 0) {
                    continue;
                }
                ShoppingLine line = resolve(e.getKey(), e.getValue(), store);
                if (!line.priced()) {
                    covers = false;
                    break;
                }
                total += line.lineTotalCentimes();
            }
            if (covers && (best == null || total < bestTotal || (total == bestTotal && store < best))) {
                best = store;
                bestTotal = total;
            }
        }
        return best;
    }

    private ShoppingLine resolve(long ingredientId, BigDecimal required, Long storeFilter) {
        BigDecimal pantryQty = pantry.getOrDefault(ingredientId, BigDecimal.ZERO);
        BigDecimal net = net(ingredientId, required);

        if (net.signum() == 0) {
            return new ShoppingLine(ingredientId, required, pantryQty, BigDecimal.ZERO, 0L, null, null, 0L, 0L, true);
        }

        List<PriceOption> options = options(ingredientId).stream()
                .filter(option -> storeFilter == null || Objects.equals(option.storeId(), storeFilter))
                .toList();
        if (options.isEmpty()) {
            return new ShoppingLine(ingredientId, required, pantryQty, BigDecimal.ZERO, 0L, null, null, 0L, 0L, false);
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
                bestOption.productId(), bestOption.storeId(), bestOption.priceCentimes(), best.lineTotalCentimes(),
                true);
    }

    private BigDecimal net(long ingredientId, BigDecimal required) {
        return required.subtract(pantry.getOrDefault(ingredientId, BigDecimal.ZERO)).max(BigDecimal.ZERO);
    }

    private static long wasteValue(ShoppingLine line) {
        if (!line.priced() || line.purchaseQty().signum() == 0) {
            return 0L;
        }
        BigDecimal net = line.requiredQty().subtract(line.pantryQty()).max(BigDecimal.ZERO);
        BigDecimal unused = line.purchaseQty().subtract(net).max(BigDecimal.ZERO);
        return BigDecimal.valueOf(line.lineTotalCentimes())
                .multiply(unused)
                .divide(line.purchaseQty(), 0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    private BigDecimal cheapestUnitPrice(long ingredientId) {
        BigDecimal best = null;
        for (PriceOption option : options(ingredientId)) {
            BigDecimal unit = BigDecimal.valueOf(option.priceCentimes()).divide(option.packSize(), 6, RoundingMode.HALF_UP);
            if (best == null || unit.compareTo(best) < 0) {
                best = unit;
            }
        }
        return best;
    }

    private List<PriceOption> options(long ingredientId) {
        return catalog.optionsByIngredient().getOrDefault(ingredientId, List.of());
    }

    private Map<Long, Long> substitutionsFor(MealAssignment meal) {
        return substitutionsByMeal.getOrDefault(key(meal.date(), meal.slot()), Map.of());
    }

    private boolean isStale(long productId, long ingredientId) {
        if (asOf == null) {
            return false;
        }
        return options(ingredientId).stream()
                .filter(o -> o.productId() == productId)
                .anyMatch(o -> o.observedOn() != null && o.observedOn().isBefore(asOf.minusDays(MAX_PRICE_AGE_DAYS)));
    }

    private static void subtract(Map<Long, BigDecimal> quantities, long ingredientId, BigDecimal qty) {
        BigDecimal value = quantities.merge(ingredientId, qty.negate(), BigDecimal::add);
        if (value.signum() <= 0) {
            quantities.remove(ingredientId);
        }
    }

    private static String key(LocalDate date, String slot) {
        return date + "|" + slot;
    }
}
