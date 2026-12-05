package ma.kouzina.api.catalog.dto;

public record IngredientSummaryResponse(
        Long id,
        String code,
        String category,
        String baseUnit,
        Short shelfLifeDays,
        String storage,
        boolean isStaple,
        String name) {
}
