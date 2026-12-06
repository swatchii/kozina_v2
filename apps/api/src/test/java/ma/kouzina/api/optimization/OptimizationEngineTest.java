package ma.kouzina.api.optimization;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import ma.kouzina.api.optimization.EngineModels.Catalog;
import ma.kouzina.api.optimization.EngineModels.Feasibility;
import ma.kouzina.api.optimization.EngineModels.IneligibleRecipeException;
import ma.kouzina.api.optimization.EngineModels.MealAssignment;
import ma.kouzina.api.optimization.EngineModels.NoCandidatesException;
import ma.kouzina.api.optimization.EngineModels.PlanRequest;
import ma.kouzina.api.optimization.EngineModels.PlanResult;
import ma.kouzina.api.optimization.EngineModels.PriceOption;
import ma.kouzina.api.optimization.EngineModels.ProteinGroup;
import ma.kouzina.api.optimization.EngineModels.RecipeCandidate;
import ma.kouzina.api.optimization.EngineModels.ShoppingLine;
import ma.kouzina.api.optimization.EngineModels.Substitution;
import ma.kouzina.api.optimization.EngineModels.Warning;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OptimizationEngineTest {

    private static final LocalDate START = LocalDate.of(2026, 12, 7);
    private static final LocalDate END = LocalDate.of(2026, 12, 13);

    // ingredients
    private static final long LENTIL = 1, RICE = 2, CHICKEN = 3, EGGS = 4, TOMATO = 5, OIL = 6, BEEF = 7;

    // recipes
    private static final long LENTILS = 10, RICE_EGGS = 11, CHICKEN_TAJINE = 12, OMELETTE = 13, SLOW_STEW = 14,
            BEEF_RICE = 15;

    private static Catalog catalog() {
        Map<Long, RecipeCandidate> recipes = new TreeMap<>();
        recipes.put(LENTILS, recipe(LENTILS, 35, Set.of("LUNCH", "DINNER"), Set.of("VEGETARIAN", "VEGAN"),
                Map.of(LENTIL, "80", TOMATO, "60", OIL, "10")));
        recipes.put(RICE_EGGS, recipe(RICE_EGGS, 20, Set.of("LUNCH", "DINNER"), Set.of("VEGETARIAN"),
                Map.of(RICE, "80", EGGS, "2", OIL, "5")));
        recipes.put(CHICKEN_TAJINE, recipe(CHICKEN_TAJINE, 45, Set.of("LUNCH", "DINNER"), Set.of(),
                Map.of(CHICKEN, "150", TOMATO, "50", OIL, "10")));
        recipes.put(OMELETTE, recipe(OMELETTE, 15, Set.of("BREAKFAST"), Set.of("VEGETARIAN"),
                Map.of(EGGS, "2", TOMATO, "80")));
        recipes.put(SLOW_STEW, recipe(SLOW_STEW, 120, Set.of("LUNCH", "DINNER"), Set.of("VEGETARIAN", "VEGAN"),
                Map.of(LENTIL, "60", TOMATO, "100")));
        recipes.put(BEEF_RICE, recipe(BEEF_RICE, 30, Set.of("LUNCH", "DINNER"), Set.of(),
                Map.of(BEEF, "120", RICE, "80")));

        Map<Long, List<PriceOption>> options = new TreeMap<>();
        options.put(LENTIL, List.of(option(101, LENTIL, "500", 900), option(102, LENTIL, "250", 500)));
        options.put(RICE, List.of(option(201, RICE, "1000", 1400)));
        options.put(CHICKEN, List.of(option(301, CHICKEN, "1000", 6000)));
        options.put(EGGS, List.of(option(401, EGGS, "12", 1600), option(402, EGGS, "30", 3600)));
        options.put(TOMATO, List.of(option(501, TOMATO, "1000", 600)));
        options.put(OIL, List.of(option(601, OIL, "1000", 7000)));
        options.put(BEEF, List.of(option(701, BEEF, "1000", 11000)));

        Map<Long, String> codes = Map.of(LENTIL, "lentil", RICE, "rice", CHICKEN, "chicken_breast", EGGS, "eggs",
                TOMATO, "tomato", OIL, "olive_oil", BEEF, "beef");
        return new Catalog(recipes, options, codes);
    }

    private static PlanRequest request(long budget, Map<Long, BigDecimal> pantry, Set<String> diet, int maxMinutes) {
        return new PlanRequest(budget, new BigDecimal("8"), START, END, List.of("BREAKFAST", "LUNCH", "DINNER"),
                2, maxMinutes, diet, Set.of(), pantry, 0L);
    }

    private static PlanRequest request(long budget) {
        return request(budget, Map.of(), Set.of(), 45);
    }

    private static Catalog substitutionCatalog() {
        RecipeCandidate chicken = recipe(CHICKEN_TAJINE, 45, Set.of("DINNER"), Set.of(),
                Map.of(CHICKEN, "150"));
        Map<Long, List<PriceOption>> options = new TreeMap<>();
        options.put(CHICKEN, List.of(option(301, CHICKEN, "1000", 6_000)));
        options.put(8L, List.of(option(801, 8L, "1000", 1_500)));
        return new Catalog(Map.of(CHICKEN_TAJINE, chicken), options,
                Map.of(CHICKEN, "chicken_breast", 8L, "sardines"));
    }

    /** Store 1 is cheaper per item but misses oil; store 2 covers the whole basket at a higher total. */
    private static Catalog storeCatalog() {
        RecipeCandidate lentils = recipe(LENTILS, 35, Set.of("DINNER"), Set.of("VEGETARIAN", "VEGAN"),
                Map.of(LENTIL, "100", TOMATO, "50", OIL, "10"));
        Map<Long, List<PriceOption>> options = new TreeMap<>();
        options.put(LENTIL, List.of(
                option(101, LENTIL, "500", 500, 1L),
                option(103, LENTIL, "500", 900, 2L)));
        options.put(TOMATO, List.of(
                option(501, TOMATO, "1000", 400, 1L),
                option(502, TOMATO, "1000", 700, 2L)));
        options.put(OIL, List.of(option(601, OIL, "1000", 100, 2L)));
        return new Catalog(Map.of(LENTILS, lentils), options,
                Map.of(LENTIL, "lentil", TOMATO, "tomato", OIL, "olive_oil"));
    }

    @Test
    void sameInputsGiveIdenticalPlans() {
        PlanResult first = new OptimizationEngine(catalog(), request(100_000), List.of()).generate(List.of());
        PlanResult second = new OptimizationEngine(catalog(), request(100_000), List.of()).generate(List.of());
        assertThat(second).isEqualTo(first);
        assertThat(first.meals()).hasSize(21);
    }

    @Test
    void hardConstraintsAreNeverViolated() {
        Catalog catalog = catalog();
        PlanResult plan = new OptimizationEngine(catalog, request(100_000, Map.of(), Set.of("VEGETARIAN"), 45), List.of())
                .generate(List.of());
        for (MealAssignment meal : plan.meals()) {
            RecipeCandidate recipe = catalog.recipes().get(meal.recipeId());
            assertThat(recipe.totalMinutes()).isLessThanOrEqualTo(45);
            assertThat(recipe.dietaryTags()).contains("VEGETARIAN");
            assertThat(recipe.slots()).contains(meal.slot());
        }
        assertThat(plan.meals()).extracting(MealAssignment::recipeId).doesNotContain(SLOW_STEW, CHICKEN_TAJINE);
    }

    @Test
    void excludedIngredientsRemoveRecipes() {
        PlanRequest request = new PlanRequest(100_000, new BigDecimal("8"), START, END, List.of("LUNCH", "DINNER"),
                2, 45, Set.of(), Set.of(LENTIL, RICE), Map.of(), 0L);
        PlanResult plan = new OptimizationEngine(catalog(), request, List.of()).generate(List.of());
        assertThat(plan.meals()).extracting(MealAssignment::recipeId).containsOnly(CHICKEN_TAJINE);
        assertThat(plan.warnings()).extracting(EngineModels.Warning::code).contains("VARIETY_RELAXED");
    }

    @Test
    void basketIsPackRoundedPerIngredientAndTotalsAreExact() {
        PlanResult plan = new OptimizationEngine(catalog(), request(100_000), List.of()).generate(List.of());
        long sum = 0;
        for (ShoppingLine line : plan.shopping()) {
            sum += line.lineTotalCentimes();
            if (line.priced() && line.productId() != null) {
                BigDecimal net = line.requiredQty().subtract(line.pantryQty()).max(BigDecimal.ZERO);
                assertThat(line.purchaseQty()).isGreaterThanOrEqualTo(net);
                assertThat(line.lineTotalCentimes()).isEqualTo(line.packCount() * line.unitPriceCentimes());
            }
        }
        assertThat(sum).isEqualTo(plan.estimatedTotalCentimes());
        assertThat(plan.reserveCentimes()).isEqualTo(8_000);
        assertThat(plan.availableCentimes()).isEqualTo(92_000);
        // Only one breakfast recipe exists for 7 breakfasts, so repetition is allowed but reported.
        assertThat(plan.feasibility()).isEqualTo(Feasibility.FEASIBLE_WITH_WARNINGS);
        assertThat(plan.warnings()).extracting(EngineModels.Warning::code).containsExactly("VARIETY_RELAXED");
        assertThat(plan.estimatedTotalCentimes()).isLessThanOrEqualTo(plan.availableCentimes());
    }

    @Test
    void pantryIsDeductedBeforeBuying() {
        PlanResult without = new OptimizationEngine(catalog(), request(100_000), List.of()).generate(List.of());
        ShoppingLine eggsWithout = line(without, EGGS);

        PlanResult with = new OptimizationEngine(catalog(),
                request(100_000, Map.of(EGGS, new BigDecimal("1000")), Set.of(), 45), List.of()).generate(List.of());
        ShoppingLine eggsWith = line(with, EGGS);

        assertThat(eggsWithout.lineTotalCentimes()).isPositive();
        assertThat(eggsWith.purchaseQty()).isEqualByComparingTo("0");
        assertThat(eggsWith.lineTotalCentimes()).isZero();
        assertThat(with.estimatedTotalCentimes()).isLessThan(without.estimatedTotalCentimes());
    }

    @Test
    void cheapestPackIsChosen() {
        // 2 people x 2 eggs = 4 eggs per omelette. One 12-pack (16 MAD) beats a 30-pack (36 MAD) for small needs.
        Catalog catalog = catalog();
        List<MealAssignment> single = List.of(new MealAssignment(START, "BREAKFAST", OMELETTE, 2, false));
        PlanResult result = new OptimizationEngine(catalog, request(100_000), List.of()).evaluate(single);
        ShoppingLine eggs = line(result, EGGS);
        assertThat(eggs.productId()).isEqualTo(401L);
        assertThat(eggs.packCount()).isEqualTo(1);
        assertThat(eggs.lineTotalCentimes()).isEqualTo(1600);
    }

    @Test
    void tooSmallBudgetIsReportedAsShortfallNotHidden() {
        PlanResult plan = new OptimizationEngine(catalog(), request(5_000), List.of()).generate(List.of());
        assertThat(plan.feasibility()).isEqualTo(Feasibility.INFEASIBLE);
        assertThat(plan.warnings()).extracting(EngineModels.Warning::code).contains("BUDGET_SHORTFALL");
        assertThat(plan.meals()).hasSize(21); // no silent shrinking
        assertThat(plan.shortfall()).isNotNull();
        assertThat(plan.shortfall().gapCentimes()).isPositive();
        assertThat(plan.shortfall().options()).extracting(EngineModels.ShortfallOption::code)
                .contains("INCREASE_BUDGET", "REMOVE_MEALS");
        assertThat(plan.shortfall().options().get(0).savesCentimes())
                .isEqualTo(plan.shortfall().gapCentimes());
    }

    @Test
    void substitutionsOnlyApplyWhenOverBudgetAndAreSurfaced() {
        Catalog catalog = substitutionCatalog();
        PlanRequest tight = new PlanRequest(3_000, new BigDecimal("8"), START, START, List.of("DINNER"), 1, 60,
                Set.of(), Set.of(), Map.of(), 0L);
        PlanResult plan = new OptimizationEngine(catalog, tight, List.of()).generate(List.of());

        assertThat(plan.substitutions()).hasSize(1);
        Substitution swap = plan.substitutions().get(0);
        assertThat(swap.fromCode()).isEqualTo("chicken_breast");
        assertThat(swap.toCode()).isEqualTo("sardines");
        assertThat(swap.savedCentimes()).isPositive();
        assertThat(plan.estimatedTotalCentimes()).isEqualTo(1_500);
        assertThat(plan.estimatedTotalCentimes()).isLessThanOrEqualTo(plan.availableCentimes());
        assertThat(plan.warnings()).extracting(Warning::code).contains("SUBSTITUTION");

        PlanRequest ample = new PlanRequest(100_000, new BigDecimal("8"), START, START, List.of("DINNER"), 1, 60,
                Set.of(), Set.of(), Map.of(), 0L);
        PlanResult untouched = new OptimizationEngine(catalog, ample, List.of()).generate(List.of());
        assertThat(untouched.substitutions()).isEmpty();
        assertThat(untouched.warnings()).extracting(Warning::code).doesNotContain("SUBSTITUTION");
    }

    @Test
    void singleStoreUsesOneStoreForTheWholeBasket() {
        Catalog catalog = storeCatalog();
        PlanRequest mixed = new PlanRequest(100_000, BigDecimal.ZERO, START, START, List.of("DINNER"), 1, 60,
                Set.of(), Set.of(), Map.of(), 0L, false);
        PlanResult cheapestPerItem = new OptimizationEngine(catalog, mixed, List.of()).evaluate(
                List.of(new MealAssignment(START, "DINNER", LENTILS, 1, false)));
        assertThat(cheapestPerItem.estimatedTotalCentimes()).isEqualTo(1_000);
        assertThat(cheapestPerItem.storeId()).isNull();

        PlanRequest oneStore = new PlanRequest(100_000, BigDecimal.ZERO, START, START, List.of("DINNER"), 1, 60,
                Set.of(), Set.of(), Map.of(), 0L, true);
        PlanResult single = new OptimizationEngine(catalog, oneStore, List.of()).evaluate(
                List.of(new MealAssignment(START, "DINNER", LENTILS, 1, false)));
        assertThat(single.storeId()).isEqualTo(2L);
        assertThat(single.estimatedTotalCentimes()).isEqualTo(1_700);
        assertThat(single.shopping()).allSatisfy(line -> assertThat(line.storeId()).isEqualTo(2L));
    }

    @Test
    void wasteIsTheValueOfPurchasedButUnusedQuantity() {
        PlanResult plan = new OptimizationEngine(catalog(), request(100_000), List.of()).evaluate(
                List.of(new MealAssignment(START, "BREAKFAST", OMELETTE, 2, false)));
        // 4 eggs of a 12-pack (1600) = 1067; 160 g of a 1000 g tomato pack (600) = 504.
        assertThat(plan.wasteCentimes()).isEqualTo(1_571);
        assertThat(plan.wastePercent()).isEqualTo(71);
        assertThat(plan.estimatedTotalCentimes()).isEqualTo(2_200);
    }

    @Test
    void lockedMealsAreKept() {
        MealAssignment locked = new MealAssignment(START, "DINNER", BEEF_RICE, 2, true);
        PlanResult plan = new OptimizationEngine(catalog(), request(100_000), List.of()).generate(List.of(locked));
        assertThat(plan.meals()).contains(locked);
    }

    @Test
    void replaceBestSwapsTheMealAndKeepsTotalsConsistent() {
        OptimizationEngine engine = new OptimizationEngine(catalog(), request(100_000), List.of());
        PlanResult plan = engine.generate(List.of());
        int index = 1; // day 1 lunch
        long before = plan.meals().get(index).recipeId();

        PlanResult replaced = new OptimizationEngine(catalog(), request(100_000), List.of())
                .replaceBest(plan.meals(), index);

        assertThat(replaced.meals().get(index).recipeId()).isNotEqualTo(before);
        assertThat(replaced.shopping().stream().mapToLong(ShoppingLine::lineTotalCentimes).sum())
                .isEqualTo(replaced.estimatedTotalCentimes());
        for (int i = 0; i < plan.meals().size(); i++) {
            if (i != index) {
                assertThat(replaced.meals().get(i)).isEqualTo(plan.meals().get(i));
            }
        }
    }

    @Test
    void replaceWithRejectsIneligibleRecipe() {
        OptimizationEngine engine = new OptimizationEngine(catalog(), request(100_000), List.of());
        PlanResult plan = engine.generate(List.of());
        assertThatThrownBy(() -> engine.replaceWith(plan.meals(), 1, SLOW_STEW)) // 120 min > 45
                .isInstanceOf(IneligibleRecipeException.class);
        assertThatThrownBy(() -> engine.replaceWith(plan.meals(), 0, LENTILS)) // not a breakfast
                .isInstanceOf(IneligibleRecipeException.class);
    }

    @Test
    void noPricesMeansNoCandidatesWithTheMissingIngredientsNamed() {
        Catalog full = catalog();
        Catalog unpriced = new Catalog(full.recipes(), Map.of(), full.ingredientCodes());
        assertThatThrownBy(() -> new OptimizationEngine(unpriced, request(100_000), List.of()).generate(List.of()))
                .isInstanceOf(NoCandidatesException.class)
                .satisfies(ex -> {
                    NoCandidatesException e = (NoCandidatesException) ex;
                    assertThat(e.slot()).isEqualTo("BREAKFAST");
                    // Only the breakfast recipe's ingredients, not every recipe's.
                    assertThat(e.missingPriceIngredients()).containsExactly("eggs", "tomato");
                    assertThat(e.closestRecipe()).isEqualTo("r" + OMELETTE);
                    assertThat(e.closestRecipeMissing()).containsExactly("eggs", "tomato");
                });
    }

    private static ShoppingLine line(PlanResult result, long ingredientId) {
        return result.shopping().stream().filter(l -> l.ingredientId() == ingredientId).findFirst().orElseThrow();
    }

    private static RecipeCandidate recipe(long id, int minutes, Set<String> slots, Set<String> tags,
            Map<Long, String> qty) {
        Map<Long, BigDecimal> perServing = new TreeMap<>();
        qty.forEach((k, v) -> perServing.put(k, new BigDecimal(v)));
        ProteinGroup group = qty.containsKey(BEEF) ? ProteinGroup.RED_MEAT
                : qty.containsKey(CHICKEN) ? ProteinGroup.POULTRY
                : qty.containsKey(EGGS) ? ProteinGroup.EGG
                : qty.containsKey(LENTIL) ? ProteinGroup.LEGUME
                : ProteinGroup.NONE;
        int vegetables = qty.containsKey(TOMATO) ? Integer.parseInt(qty.get(TOMATO)) : 0;
        return new RecipeCandidate(id, "r" + id, minutes, slots, tags, perServing, group, vegetables);
    }

    private static PriceOption option(long productId, long ingredientId, String packSize, long price) {
        return new PriceOption(productId, ingredientId, new BigDecimal(packSize), price, LocalDate.of(2026, 12, 1));
    }

    private static PriceOption option(long productId, long ingredientId, String packSize, long price, long storeId) {
        return new PriceOption(productId, ingredientId, storeId, new BigDecimal(packSize), price,
                LocalDate.of(2026, 12, 1));
    }
}
