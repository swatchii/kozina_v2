package ma.kouzina.api.recipe.dto;

import ma.kouzina.api.recipe.Recipe;

/**
 * A vendored recipe photo with the attribution required by its licence.
 *
 * <p>Null on a recipe that has no photo. The database enforces that a photo never exists without its credit,
 * source and licence, so clients can always show attribution next to the image.
 */
public record RecipeImageResponse(
        String url,
        String credit,
        String sourceUrl,
        String license,
        String licenseUrl) {

    public static RecipeImageResponse from(Recipe recipe) {
        if (recipe.getImageUrl() == null) {
            return null;
        }
        return new RecipeImageResponse(
                recipe.getImageUrl(),
                recipe.getImageCredit(),
                recipe.getImageSourceUrl(),
                recipe.getImageLicense(),
                recipe.getImageLicenseUrl());
    }
}
