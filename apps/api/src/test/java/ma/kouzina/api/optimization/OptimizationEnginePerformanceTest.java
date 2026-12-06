package ma.kouzina.api.optimization;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import ma.kouzina.api.optimization.EngineModels.Catalog;
import ma.kouzina.api.optimization.EngineModels.PlanRequest;
import ma.kouzina.api.optimization.EngineModels.PlanResult;
import ma.kouzina.api.optimization.EngineModels.PriceOption;
import ma.kouzina.api.optimization.EngineModels.RecipeCandidate;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 4 performance gate: a 7-day × 3-meal plan over 200 recipes must generate in under 300 ms, on top of a warm JVM.
 */
class OptimizationEnginePerformanceTest {

    private static final int WARMUP_RUNS = 3;
    private static final long MAX_MILLIS = 300L;

    @Test
    void sevenByThreeOverTwoHundredRecipesStaysUnderThreeHundredMilliseconds() {
        Catalog catalog = catalog();
        PlanRequest request = new PlanRequest(500_000, new BigDecimal("8"), LocalDate.of(2026, 12, 7),
                LocalDate.of(2026, 12, 13), List.of("BREAKFAST", "LUNCH", "DINNER"), 2, 90, Set.of(), Set.of(),
                Map.of(), 0L);

        for (int i = 0; i < WARMUP_RUNS; i++) {
            new OptimizationEngine(catalog, request, List.of()).generate(List.of());
        }

        long started = System.nanoTime();
        PlanResult plan = new OptimizationEngine(catalog, request, List.of()).generate(List.of());
        long elapsedMillis = (System.nanoTime() - started) / 1_000_000L;

        assertThat(plan.meals()).hasSize(21);
        assertThat(elapsedMillis).as("generation took %d ms", elapsedMillis).isLessThan(MAX_MILLIS);
    }

    private static Catalog catalog() {
        Random random = new Random(7L);
        Map<Long, RecipeCandidate> recipes = new LinkedHashMap<>();
        for (int i = 0; i < 200; i++) {
            long id = 1_000 + i;
            Map<Long, BigDecimal> perServing = new TreeMap<>();
            int ingredientCount = 3 + random.nextInt(5);
            while (perServing.size() < ingredientCount) {
                long ingredientId = 1 + random.nextInt(40);
                perServing.put(ingredientId, BigDecimal.valueOf(20 + random.nextInt(180)));
            }
            Set<String> slots = switch (i % 3) {
                case 0 -> Set.of("BREAKFAST", "SNACK");
                case 1 -> Set.of("LUNCH");
                default -> Set.of("DINNER");
            };
            recipes.put(id, new RecipeCandidate(id, "recipe-" + id, 10 + random.nextInt(80), slots, Set.of(),
                    perServing));
        }

        Map<Long, List<PriceOption>> options = new TreeMap<>();
        for (long ingredientId = 1; ingredientId <= 40; ingredientId++) {
            options.put(ingredientId, List.of(
                    new PriceOption(ingredientId * 10, ingredientId, 1L, BigDecimal.valueOf(500),
                            300L + random.nextInt(4_700), LocalDate.of(2026, 12, 1)),
                    new PriceOption(ingredientId * 10 + 1, ingredientId, 2L, BigDecimal.valueOf(1_000),
                            500L + random.nextInt(7_500), LocalDate.of(2026, 12, 1))));
        }

        Map<Long, String> codes = new TreeMap<>();
        for (long ingredientId = 1; ingredientId <= 40; ingredientId++) {
            codes.put(ingredientId, "ingredient_" + ingredientId);
        }
        return new Catalog(recipes, options, codes);
    }
}
