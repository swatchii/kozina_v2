package ma.kouzina.api.catalog.dto;

import java.util.List;

public record IngredientDetailResponse(
        Long id,
        String code,
        String category,
        String baseUnit,
        Short shelfLifeDays,
        String storage,
        boolean isStaple,
        String name,
        List<String> allergens,
        List<SeasonalAvailabilityResponse> seasonality,
        java.util.Map<String, String> translations) {
}
