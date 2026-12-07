package ma.kouzina.api.recipe;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import ma.kouzina.api.catalog.IngredientNames;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.common.web.PageResponse;
import ma.kouzina.api.optimization.CostModel;
import ma.kouzina.api.optimization.EngineModels.Catalog;
import ma.kouzina.api.optimization.EngineModels.MealAssignment;
import ma.kouzina.api.optimization.EngineModels.PriceOption;
import ma.kouzina.api.recipe.dto.RecipeDetailResponse;
import ma.kouzina.api.recipe.dto.RecipeImageResponse;
import ma.kouzina.api.recipe.dto.RecipeSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RecipeService {

    private final RecipeRepository recipes;
    private final PlanningCatalogService catalogService;
    private final Clock clock;

    public RecipeService(RecipeRepository recipes, PlanningCatalogService catalogService, Clock clock) {
        this.recipes = recipes;
        this.catalogService = catalogService;
        this.clock = clock;
    }

    public PageResponse<RecipeSummaryResponse> search(String q, Integer maxMinutes, String tag, String slot,
            int page, int size) {
        String query = q == null ? "" : q.trim().toLowerCase(java.util.Locale.ROOT);
        int minutes = maxMinutes == null ? Integer.MAX_VALUE : maxMinutes;
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("name").ascending());
        Page<Recipe> result = recipes.search(query, minutes, normalize(tag), normalize(slot), pageable);
        Map<Long, List<PriceOption>> options = catalogService.priceOptions(LocalDate.now(clock));
        return PageResponse.from(result.map(r -> RecipeSummaryResponse.from(r, costPerServing(r, options))));
    }

    public RecipeDetailResponse detail(Long id, String locale) {
        Recipe recipe = recipes.findById(id)
                .filter(Recipe::isPublic)
                .orElseThrow(() -> ApiException.notFound("Recette introuvable."));
        Map<Long, List<PriceOption>> options = catalogService.priceOptions(LocalDate.now(clock));

        List<RecipeDetailResponse.Ingredient> lines = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (RecipeIngredient ri : recipe.getIngredients()) {
            boolean priced = !options.getOrDefault(ri.getIngredient().getId(), List.of()).isEmpty();
            if (!priced && !ri.isOptional()) {
                missing.add(ri.getIngredient().getCode());
            }
            lines.add(new RecipeDetailResponse.Ingredient(
                    ri.getIngredient().getId(),
                    ri.getIngredient().getCode(),
                    IngredientNames.of(ri.getIngredient(), locale),
                    ri.getQuantity(),
                    ri.getIngredient().getBaseUnit(),
                    ri.isOptional(),
                    priced));
        }
        List<RecipeDetailResponse.Step> steps = recipe.getSteps().stream()
                .map(s -> new RecipeDetailResponse.Step(s.getPosition(), s.getInstruction()))
                .toList();

        return new RecipeDetailResponse(
                recipe.getId(), recipe.getSlug(), recipe.getName(), recipe.getCuisine(), recipe.getDescription(),
                recipe.getPrepMinutes(), recipe.getCookMinutes(), recipe.getTotalMinutes(), recipe.getDifficulty(),
                recipe.getSlots().stream().sorted().toList(),
                recipe.getDietaryTags().stream().sorted().toList(),
                recipe.getAllergens().stream().sorted().toList(),
                RecipeImageResponse.from(recipe),
                lines, steps, costPerServing(recipe, options), missing);
    }

    /** Null unless every required ingredient has an approved price: an unknown price is never shown as zero. */
    private Money costPerServing(Recipe recipe, Map<Long, List<PriceOption>> options) {
        var candidate = PlanningCatalogService.toCandidate(recipe);
        boolean allPriced = candidate.perServing().keySet().stream()
                .allMatch(id -> !options.getOrDefault(id, List.of()).isEmpty());
        if (!allPriced) {
            return null;
        }
        Catalog catalog = new Catalog(Map.of(recipe.getId(), candidate), options, Map.of());
        long value = new CostModel(catalog, Map.of(), null)
                .mealValue(new MealAssignment(null, null, recipe.getId(), 1, false));
        return Money.of(value);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(java.util.Locale.ROOT);
    }
}
