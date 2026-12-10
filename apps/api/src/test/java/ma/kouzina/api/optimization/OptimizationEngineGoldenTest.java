package ma.kouzina.api.optimization;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import ma.kouzina.api.optimization.EngineModels.Catalog;
import ma.kouzina.api.optimization.EngineModels.MealAssignment;
import ma.kouzina.api.optimization.EngineModels.PlanRequest;
import ma.kouzina.api.optimization.EngineModels.PlanResult;
import ma.kouzina.api.optimization.EngineModels.PriceOption;
import ma.kouzina.api.optimization.EngineModels.RecipeCandidate;
import ma.kouzina.api.optimization.EngineModels.ShoppingLine;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Golden-file determinism (docs/BUDGET-ENGINE.md Â§6): the planner output for a fixed catalog is snapshotted line by
 * line. Any change to the objective, tie-breaks or serialization must be intentional and update this file.
 *
 * <p>Regenerate with {@code ./mvnw -Dtest=OptimizationEngineGoldenTest -DwriteGolden=true test}, then review the diff.</p>
 */
class OptimizationEngineGoldenTest {

    private static final Path GOLDEN = Path.of("src/test/resources/golden/plan-7x3.snapshot");

    @Test
    void planSnapshotMatchesTheGoldenFile() throws IOException {
        String snapshot = snapshot(plan());

        if (Boolean.getBoolean("writeGolden")) {
            Files.createDirectories(GOLDEN.getParent());
            Files.writeString(GOLDEN, snapshot);
        }

        assertThat(Files.readString(GOLDEN)).isEqualTo(snapshot);
    }

    private static PlanResult plan() {
        Map<Long, RecipeCandidate> recipes = new LinkedHashMap<>();
        String[] codes = {"lentil", "rice", "chicken_breast", "eggs", "tomato", "olive_oil", "sardines", "pasta",
                "zucchini", "carrot", "onion", "flour"};
        List<String> slots = List.of("BREAKFAST", "LUNCH", "DINNER");
        long id = 100;
        for (int i = 0; i < 12; i++) {
            Map<Long, BigDecimal> perServing = new TreeMap<>();
            perServing.put((long) (i % 6) + 1L, BigDecimal.valueOf(60 + i * 5L));
            perServing.put((long) ((i + 2) % 6) + 1L, BigDecimal.valueOf(30 + i * 3L));
            perServing.put((long) ((i + 4) % 6) + 1L, BigDecimal.valueOf(10 + i));
            recipes.put(id + i, new RecipeCandidate(id + i, "golden-" + (i + 1),
                    10 + i * 5, Set.of(slots.get(i % 3)), Set.of(), perServing));
        }

        Map<Long, List<PriceOption>> options = new TreeMap<>();
        for (long ingredientId = 1; ingredientId <= 6; ingredientId++) {
            options.put(ingredientId, List.of(
                    new PriceOption(ingredientId * 100, ingredientId, 1L, BigDecimal.valueOf(250),
                            200L + ingredientId * 150L, LocalDate.of(2026, 12, 1)),
                    new PriceOption(ingredientId * 100 + 1, ingredientId, 2L, BigDecimal.valueOf(1_000),
                            700L + ingredientId * 400L, LocalDate.of(2026, 12, 1))));
        }
        Map<Long, String> ingredientCodes = new TreeMap<>();
        for (int i = 0; i < codes.length; i++) {
            ingredientCodes.put((long) i + 1, codes[i]);
        }
        Map<Long, Map<Integer, String>> seasonality = Map.of(
                5L, Map.of(12, "ABUNDANT"),
                1L, Map.of(12, "AVAILABLE"));

        Catalog catalog = new Catalog(recipes, options, ingredientCodes, seasonality);
        PlanRequest request = new PlanRequest(90_000, new BigDecimal("10"), LocalDate.of(2026, 12, 7),
                LocalDate.of(2026, 12, 13), slots, 2, 90, Set.of(), Set.of(), Map.of(1L, BigDecimal.valueOf(100)),
                0L, false);
        return new OptimizationEngine(catalog, request, List.of()).generate(List.of());
    }

    private static String snapshot(PlanResult result) {
        StringBuilder out = new StringBuilder();
        out.append("total=").append(result.estimatedTotalCentimes())
                .append(" reserve=").append(result.reserveCentimes())
                .append(" available=").append(result.availableCentimes())
                .append(" feasibility=").append(result.feasibility())
                .append(" waste=").append(result.wasteCentimes())
                .append(" wastePercent=").append(result.wastePercent())
                .append(" seasonal=").append(result.seasonalScore())
                .append(" store=").append(result.storeId())
                .append(" substitutions=").append(result.substitutions().size())
                .append('\n');
        for (MealAssignment meal : result.meals()) {
            out.append("meal ").append(meal.date()).append(' ').append(meal.slot())
                    .append(" recipe=").append(meal.recipeId())
                    .append(" servings=").append(meal.servings())
                    .append(" locked=").append(meal.locked())
                    .append('\n');
        }
        for (int i = 0; i < result.mealCostsCentimes().size(); i++) {
            out.append("cost ").append(i).append('=').append(result.mealCostsCentimes().get(i)).append('\n');
        }
        for (ShoppingLine line : result.shopping()) {
            out.append("line ").append(line.ingredientId())
                    .append(" required=").append(line.requiredQty().toPlainString())
                    .append(" pantry=").append(line.pantryQty().toPlainString())
                    .append(" purchase=").append(line.purchaseQty().toPlainString())
                    .append(" packs=").append(line.packCount())
                    .append(" product=").append(line.productId())
                    .append(" store=").append(line.storeId())
                    .append(" unit=").append(line.unitPriceCentimes())
                    .append(" total=").append(line.lineTotalCentimes())
                    .append(" priced=").append(line.priced())
                    .append('\n');
        }
        result.warnings().forEach(warning -> out.append("warning ").append(warning.code()).append('\n'));
        result.substitutions().forEach(swap -> out.append("substitution ").append(swap.date()).append(' ')
                .append(swap.slot()).append(' ').append(swap.fromCode()).append("->").append(swap.toCode())
                .append(" saved=").append(swap.savedCentimes()).append('\n'));
        return out.toString();
    }
}


