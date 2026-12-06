package ma.kouzina.api.plan.dto;

/** Without {@code recipeId} the cheapest eligible alternative is chosen. */
public record ReplaceMealRequest(Long recipeId) {
}
