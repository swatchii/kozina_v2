package ma.kouzina.api.recipe.dto;

import java.util.List;

import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.recipe.Recipe;

/**
 * @param costPerServing value of one serving at the cheapest approved prices, or null when an ingredient has no price
 */
public record RecipeSummaryResponse(
        Long id,
        String slug,
        String name,
        String cuisine,
        String description,
        int totalMinutes,
        String difficulty,
        List<String> slots,
        List<String> dietaryTags,
        List<String> allergens,
        RecipeImageResponse image,
        Money costPerServing) {

    public static RecipeSummaryResponse from(Recipe recipe, Money costPerServing) {
        return new RecipeSummaryResponse(
                recipe.getId(),
                recipe.getSlug(),
                recipe.getName(),
                recipe.getCuisine(),
                recipe.getDescription(),
                recipe.getTotalMinutes(),
                recipe.getDifficulty(),
                recipe.getSlots().stream().sorted().toList(),
                recipe.getDietaryTags().stream().sorted().toList(),
                recipe.getAllergens().stream().sorted().toList(),
                RecipeImageResponse.from(recipe),
                costPerServing);
    }
}
