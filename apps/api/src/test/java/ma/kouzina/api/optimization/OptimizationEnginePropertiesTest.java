package ma.kouzina.api.optimization;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import ma.kouzina.api.optimization.EngineModels.Catalog;
import ma.kouzina.api.optimization.EngineModels.Feasibility;
import ma.kouzina.api.optimization.EngineModels.MealAssignment;
import ma.kouzina.api.optimization.EngineModels.PlanRequest;
import ma.kouzina.api.optimization.EngineModels.PlanResult;
import ma.kouzina.api.optimization.EngineModels.PriceOption;
import ma.kouzina.api.optimization.EngineModels.RecipeCandidate;
import ma.kouzina.api.optimization.EngineModels.ShoppingLine;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property-based checks for invariants I1–I7 (docs/BUDGET-ENGINE.md §9).
 *
 * <p>Catalogs are generated from a fixed seed, so the suite is still deterministic and reproducible while covering
 * many shapes of recipe sets, pack sizes, stores and budgets.</p>
 */
class OptimizationEnginePropertiesTest {

    private static final LocalDate START = LocalDate.of(2026, 12, 7);
    private static final LocalDate END = LocalDate.of(2026, 12, 13);
    private static final List<String> SLOTS = List.of("BREAKFAST", "LUNCH", "DINNER");
    private static final List<String> CODES = List.of("lentil", "rice", "chicken_breast", "eggs", "tomato",
            "olive_oil", "sardines");

    @Test
    void invariantsHoldAcrossGeneratedCatalogs() {
        Random random = new Random(20261207L);
        for (int round = 0; round < 40; round++) {
            Catalog catalog = catalog(random);
            PlanRequest request = request(random, round);
            PlanResult plan = new OptimizationEngine(catalog, request, List.of()).generate(List.of());

            // I1 — hard constraints: slot and cook time (diet/exclusions have their own deterministic tests).
            for (MealAssignment meal : plan.meals()) {
                RecipeCandidate recipe = catalog.recipes().get(meal.recipeId());
                assertThat(recipe).as("round %d", round).isNotNull();
                assertThat(recipe.slots()).contains(meal.slot());
                assertThat(recipe.totalMinutes()).isLessThanOrEqualTo(request.maxCookMinutes());
            }

            // I2 — every purchased quantity is priceable.
            for (ShoppingLine line : plan.shopping()) {
                assertThat(line.priced()).as("round %d ingredient %d", round, line.ingredientId()).isTrue();
            }

            // I3 — a non-infeasible plan never exceeds the budget minus reserve.
            if (plan.feasibility() != Feasibility.INFEASIBLE) {
                assertThat(plan.estimatedTotalCentimes()).isLessThanOrEqualTo(plan.availableCentimes());
            }

            // I4 — pack rounding and I5 — exact integer centimes that add up.
            long sum = 0L;
            for (ShoppingLine line : plan.shopping()) {
                sum += line.lineTotalCentimes();
                BigDecimal net = line.requiredQty().subtract(line.pantryQty()).max(BigDecimal.ZERO);
                if (line.priced()) {
                    assertThat(line.purchaseQty()).isGreaterThanOrEqualTo(net);
                }
                if (line.packCount() > 0) {
                    assertThat(line.lineTotalCentimes()).isEqualTo(line.packCount() * line.unitPriceCentimes());
                }
            }
            assertThat(sum).isEqualTo(plan.estimatedTotalCentimes());
            long reserve = BigDecimal.valueOf(request.budgetCentimes())
                    .multiply(request.reservePercent())
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.CEILING)
                    .longValueExact();
            assertThat(plan.reserveCentimes()).isEqualTo(reserve);
            assertThat(plan.availableCentimes()).isEqualTo(request.budgetCentimes() - reserve);

            // I6 — same inputs and seed give an identical result.
            PlanResult again = new OptimizationEngine(catalog, request, List.of()).generate(List.of());
            assertThat(again).as("round %d", round).isEqualTo(plan);

            // I7 — locked meals are never replaced.
            MealAssignment locked = plan.meals().get(random.nextInt(plan.meals().size()));
            PlanResult lockedPlan = new OptimizationEngine(catalog, request, List.of())
                    .generate(List.of(new MealAssignment(locked.date(), locked.slot(), locked.recipeId(),
                            locked.servings(), true)));
            assertThat(lockedPlan.meals()).anySatisfy(meal -> {
                assertThat(meal.date()).isEqualTo(locked.date());
                assertThat(meal.slot()).isEqualTo(locked.slot());
                assertThat(meal.recipeId()).isEqualTo(locked.recipeId());
            });
        }
    }

    private static PlanRequest request(Random random, int round) {
        long budget = 40_000L + random.nextInt(260_000);
        BigDecimal reserve = BigDecimal.valueOf(random.nextInt(16));
        int servings = 1 + random.nextInt(4);
        boolean singleStore = random.nextBoolean();
        return new PlanRequest(budget, reserve, START, END, SLOTS, servings, 120, Set.of(), Set.of(), Map.of(),
                round, singleStore);
    }

    private static Catalog catalog(Random random) {
        Map<Long, RecipeCandidate> recipes = new LinkedHashMap<>();
        for (int i = 0; i < 9; i++) {
            long id = 10 + i;
            String slot = SLOTS.get(i % SLOTS.size());
            Map<Long, BigDecimal> perServing = new TreeMap<>();
            int ingredientCount = 2 + random.nextInt(3);
            while (perServing.size() < ingredientCount) {
                long ingredientId = 1 + random.nextInt(CODES.size());
                perServing.put(ingredientId, BigDecimal.valueOf(20 + random.nextInt(180)));
            }
            recipes.put(id, new RecipeCandidate(id, "r" + id, 10 + random.nextInt(100), Set.of(slot), Set.of(),
                    perServing));
        }

        Map<Long, List<PriceOption>> options = new TreeMap<>();
        for (int i = 0; i < CODES.size(); i++) {
            long ingredientId = i + 1;
            List<PriceOption> ingredientOptions = new ArrayList<>();
            int optionCount = 1 + random.nextInt(2);
            for (int j = 0; j < optionCount; j++) {
                long productId = ingredientId * 100 + j;
                long packSize = new long[] {250, 500, 1_000}[random.nextInt(3)];
                long price = 100 + random.nextInt(9_900);
                long storeId = 1 + random.nextInt(3);
                ingredientOptions.add(new PriceOption(productId, ingredientId, storeId, BigDecimal.valueOf(packSize),
                        price, LocalDate.of(2026, 12, 1)));
            }
            options.put(ingredientId, ingredientOptions);
        }

        Map<Long, String> codes = new TreeMap<>();
        for (int i = 0; i < CODES.size(); i++) {
            codes.put((long) i + 1, CODES.get(i));
        }
        return new Catalog(recipes, options, codes);
    }
}
