package ma.kouzina.api.optimization;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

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

    // --- diversity (weekly variety) -------------------------------------------------------------

    private static Catalog diverseCatalog() {
        Map<Long, RecipeCandidate> recipes = new LinkedHashMap<>();
        // 8 breakfasts, 8 lunches, 8 dinners (all unique, varied proteins/cuisines)
        addDiv(recipes, 200, "b-msemen", "BREAKFAST", "MOROCCAN", "b-msemen", EngineModels.ProteinGroup.NONE, 0, 10, Map.of(10L, 80));
        addDiv(recipes, 201, "b-omelette", "BREAKFAST", "MOROCCAN", "b-omelette", EngineModels.ProteinGroup.EGG, 60, 10, Map.of(4L, 120, 5L, 50));
        addDiv(recipes, 202, "b-harcha", "BREAKFAST", "MOROCCAN", "b-harcha", EngineModels.ProteinGroup.NONE, 0, 15, Map.of(10L, 90));
        addDiv(recipes, 203, "b-yaourt-fruit", "BREAKFAST", "INTERNATIONAL", "b-yaourt-fruit", EngineModels.ProteinGroup.DAIRY, 0, 5, Map.of(11L, 150));
        addDiv(recipes, 204, "b-baghrir", "BREAKFAST", "MOROCCAN", "b-baghrir", EngineModels.ProteinGroup.NONE, 0, 20, Map.of(10L, 100));
        addDiv(recipes, 205, "b-shakshuka", "BREAKFAST", "MEDITERRANEAN", "b-shakshuka", EngineModels.ProteinGroup.EGG, 120, 15, Map.of(4L, 100, 5L, 120));
        addDiv(recipes, 206, "b-porridge", "BREAKFAST", "INTERNATIONAL", "b-porridge", EngineModels.ProteinGroup.NONE, 0, 10, Map.of(10L, 70));
        addDiv(recipes, 207, "b-salade-fruit", "BREAKFAST", "INTERNATIONAL", "b-salade-fruit", EngineModels.ProteinGroup.NONE, 80, 5, Map.of(11L, 120));

        addDiv(recipes, 300, "l-tajine-poulet", "LUNCH", "MOROCCAN", "l-tajine-poulet", EngineModels.ProteinGroup.POULTRY, 180, 40, Map.of(2L, 120, 5L, 120, 6L, 10));
        addDiv(recipes, 301, "l-couscous-legumes", "LUNCH", "MOROCCAN", "l-couscous-legumes", EngineModels.ProteinGroup.LEGUME, 200, 45, Map.of(1L, 100, 5L, 150));
        addDiv(recipes, 302, "l-poisson-grille", "LUNCH", "MEDITERRANEAN", "l-poisson-grille", EngineModels.ProteinGroup.FISH, 120, 30, Map.of(3L, 150, 5L, 100));
        addDiv(recipes, 303, "l-kefta-boeuf", "LUNCH", "MOROCCAN", "l-kefta-boeuf", EngineModels.ProteinGroup.RED_MEAT, 100, 35, Map.of(12L, 130, 5L, 100));
        addDiv(recipes, 304, "l-lentilles", "LUNCH", "MOROCCAN", "l-lentilles", EngineModels.ProteinGroup.LEGUME, 160, 30, Map.of(1L, 120, 5L, 80));
        addDiv(recipes, 305, "l-pates-legumes", "LUNCH", "ITALIAN", "l-pates-legumes", EngineModels.ProteinGroup.NONE, 180, 25, Map.of(13L, 120, 5L, 120));
        addDiv(recipes, 306, "l-riz-poulet", "LUNCH", "INTERNATIONAL", "l-riz-poulet", EngineModels.ProteinGroup.POULTRY, 120, 35, Map.of(2L, 120, 10L, 100));
        addDiv(recipes, 307, "l-tajine-poisson", "LUNCH", "MOROCCAN", "l-tajine-poisson", EngineModels.ProteinGroup.FISH, 160, 40, Map.of(3L, 140, 5L, 120));

        addDiv(recipes, 400, "d-soupe-legumes", "DINNER", "MOROCCAN", "d-soupe-legumes", EngineModels.ProteinGroup.LEGUME, 200, 25, Map.of(1L, 80, 5L, 150));
        addDiv(recipes, 401, "d-salade-marocaine", "DINNER", "MOROCCAN", "d-salade-marocaine", EngineModels.ProteinGroup.NONE, 180, 10, Map.of(5L, 180));
        addDiv(recipes, 402, "d-omelette-legumes", "DINNER", "MOROCCAN", "d-omelette-legumes", EngineModels.ProteinGroup.EGG, 150, 15, Map.of(4L, 100, 5L, 120));
        addDiv(recipes, 403, "d-poulet-grille", "DINNER", "INTERNATIONAL", "d-poulet-grille", EngineModels.ProteinGroup.POULTRY, 120, 30, Map.of(2L, 150, 5L, 100));
        addDiv(recipes, 404, "d-harira", "DINNER", "MOROCCAN", "d-harira", EngineModels.ProteinGroup.LEGUME, 160, 35, Map.of(1L, 100, 5L, 100));
        addDiv(recipes, 405, "d-poisson-legumes", "DINNER", "MEDITERRANEAN", "d-poisson-legumes", EngineModels.ProteinGroup.FISH, 160, 30, Map.of(3L, 140, 5L, 120));
        addDiv(recipes, 406, "d-riz-legumes", "DINNER", "INTERNATIONAL", "d-riz-legumes", EngineModels.ProteinGroup.NONE, 170, 20, Map.of(10L, 100, 5L, 120));
        addDiv(recipes, 407, "d-tajine-legumes", "DINNER", "MOROCCAN", "d-tajine-legumes", EngineModels.ProteinGroup.LEGUME, 200, 35, Map.of(1L, 80, 5L, 180));

        Map<Long, List<PriceOption>> options = new TreeMap<>();
        options.put(1L, List.of(option(101, 1L, "1000", 1200L)));
        options.put(2L, List.of(option(102, 2L, "1000", 3500L)));
        options.put(3L, List.of(option(103, 3L, "1000", 4000L)));
        options.put(4L, List.of(option(104, 4L, "1000", 1500L)));
        options.put(5L, List.of(option(105, 5L, "1000", 800L)));
        options.put(6L, List.of(option(106, 6L, "1000", 2000L)));
        options.put(10L, List.of(option(110, 10L, "1000", 700L)));
        options.put(11L, List.of(option(111, 11L, "1000", 1000L)));
        options.put(12L, List.of(option(112, 12L, "1000", 5000L)));
        options.put(13L, List.of(option(113, 13L, "1000", 900L)));
        Map<Long, String> codes = new HashMap<>();
        for (long i : List.of(1L,2L,3L,4L,5L,6L,10L,11L,12L,13L)) codes.put(i, "ing"+i);
        return new Catalog(recipes, options, codes, Map.of());
    }

    private static void addDiv(Map<Long, RecipeCandidate> recipes, long id, String name, String slot, String cuisine,
            String slug, EngineModels.ProteinGroup protein, int veg, int minutes, Map<Long, Integer> ings) {
        Map<Long, BigDecimal> perServing = new TreeMap<>();
        ings.forEach((k, v) -> perServing.put(k, BigDecimal.valueOf(v)));
        recipes.put(id, new RecipeCandidate(id, name, minutes, Set.of(slot), Set.of(), perServing, protein, veg, cuisine, slug));
    }

    private static PlanRequest diverseRequest(long budgetCentimes, long seed) {
        return new PlanRequest(budgetCentimes, new BigDecimal("10"), LocalDate.of(2026, 12, 7),
                LocalDate.of(2026, 12, 13), List.of("BREAKFAST", "LUNCH", "DINNER"), 2, 60, Set.of(), Set.of(),
                Map.of(), seed, false);
    }

    @Test
    void weekPlan_usesUniqueRecipesWhenInventoryAllows() {
        PlanResult plan = new OptimizationEngine(diverseCatalog(), diverseRequest(200_000, 1L), List.of()).generate(List.of());
        assertThat(plan.meals()).hasSize(21);
        assertThat(plan.meals().stream().map(MealAssignment::recipeId).distinct().count()).isEqualTo(21);
    }

    @Test
    void weekPlan_avoidsConsecutiveSameRecipePerSlot() {
        PlanResult plan = new OptimizationEngine(diverseCatalog(), diverseRequest(200_000, 2L), List.of()).generate(List.of());
        Map<String, Long> prev = new HashMap<>();
        for (MealAssignment m : plan.meals()) {
            Long last = prev.put(m.slot(), m.recipeId());
            if (last != null) {
                assertThat(m.recipeId()).as("slot %s on %s", m.slot(), m.date()).isNotEqualTo(last);
            }
            // reset per-slot streak by checking previous day only
        }
        // stricter: no same recipe on consecutive day for same slot
        Map<String, Long> byDaySlot = new HashMap<>();
        for (MealAssignment m : plan.meals()) byDaySlot.put(m.date() + "|" + m.slot(), m.recipeId());
        for (MealAssignment m : plan.meals()) {
            Long y = byDaySlot.get(m.date().minusDays(1) + "|" + m.slot());
            if (y != null) assertThat(m.recipeId()).isNotEqualTo(y);
        }
    }

    @Test
    void weekPlan_respectsBudget() {
        PlanRequest req = diverseRequest(15_000, 3L); // tight but feasible
        PlanResult plan = new OptimizationEngine(diverseCatalog(), req, List.of()).generate(List.of());
        assertThat(plan.estimatedTotalCentimes()).isLessThanOrEqualTo(plan.availableCentimes());
    }

    @Test
    void differentSeedsProduceDifferentPlans() {
        Catalog catalog = diverseCatalog();
        List<List<Long>> plans = new ArrayList<>();
        for (long seed : List.of(1L, 2L, 3L, 4L, 5L, 99L)) {
            PlanResult p = new OptimizationEngine(catalog, diverseRequest(200_000, seed), List.of()).generate(List.of());
            plans.add(p.meals().stream().map(MealAssignment::recipeId).toList());
        }
        // At least some variation across seeds (tie-breaker is seed-dependent)
        long distinct = plans.stream().distinct().count();
        assertThat(distinct).isGreaterThan(1);
    }

    @Test
    void replacementPrefersDifferentRecipeAndNoDuplicate() {
        Catalog catalog = diverseCatalog();
        OptimizationEngine engine = new OptimizationEngine(catalog, diverseRequest(200_000, 5L), List.of());
        PlanResult plan = engine.generate(List.of());
        int idx = 1; // lunch day 1
        long before = plan.meals().get(idx).recipeId();
        PlanResult replaced = engine.replaceBest(plan.meals(), idx);
        long after = replaced.meals().get(idx).recipeId();
        assertThat(after).isNotEqualTo(before);
        // no duplicates in whole plan
        assertThat(replaced.meals().stream().map(MealAssignment::recipeId).distinct().count())
                .isEqualTo(replaced.meals().size());
    }

    @Test
    void insufficientInventoryEmitsVarietyWarning() {
        // only 1 breakfast recipe for 7 days => repeats unavoidable
        Map<Long, RecipeCandidate> recipes = new LinkedHashMap<>();
        addDiv(recipes, 200, "b-only", "BREAKFAST", "MOROCCAN", "b-only", EngineModels.ProteinGroup.NONE, 0, 10, Map.of(10L, 80));
        for (int i=0;i<7;i++) addDiv(recipes, 300+i, "l-"+i, "LUNCH", "MOROCCAN", "l-"+i, EngineModels.ProteinGroup.LEGUME, 150, 20, Map.of(1L, 100));
        for (int i=0;i<7;i++) addDiv(recipes, 400+i, "d-"+i, "DINNER", "MOROCCAN", "d-"+i, EngineModels.ProteinGroup.EGG, 100, 15, Map.of(4L, 100));
        Map<Long, List<PriceOption>> options = new TreeMap<>();
        options.put(1L, List.of(option(101, 1L, "1000", 1200L)));
        options.put(4L, List.of(option(104, 4L, "1000", 1500L)));
        options.put(10L, List.of(option(110, 10L, "1000", 700L)));
        Catalog catalog = new Catalog(recipes, options, Map.of(1L,"l",4L,"e",10L,"f"), Map.of());
        PlanResult plan = new OptimizationEngine(catalog, diverseRequest(200_000, 1L), List.of()).generate(List.of());
        assertThat(plan.warnings().stream().anyMatch(w -> "VARIETY_RELAXED".equals(w.code()))).isTrue();
        assertThat(plan.meals()).hasSize(21);
    }
}
