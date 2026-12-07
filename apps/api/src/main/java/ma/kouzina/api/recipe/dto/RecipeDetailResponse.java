package ma.kouzina.api.recipe.dto;

import java.math.BigDecimal;
import java.util.List;

import ma.kouzina.api.common.money.Money;

/**
 * Full recipe. Ingredient quantities are per serving, in the ingredient's base unit.
 *
 * @param costPerServing null when at least one ingredient has no approved price (see {@code missingPrices})
 */
public record RecipeDetailResponse(
        Long id,
        String slug,
        String name,
        String cuisine,
        String description,
        int prepMinutes,
        int cookMinutes,
        int totalMinutes,
        String difficulty,
        List<String> slots,
        List<String> dietaryTags,
        List<String> allergens,
        RecipeImageResponse image,
        List<Ingredient> ingredients,
        List<Step> steps,
        Money costPerServing,
        List<String> missingPrices) {

    public record Ingredient(Long ingredientId, String code, String name, BigDecimal quantity, String unit,
            boolean optional, boolean priced) {
    }

    public record Step(int position, String instruction) {
    }
}
