package ma.kouzina.api.restaurant;

import java.util.List;

public record RestaurantSearchResponse(
        String source,
        double centerLat,
        double centerLon,
        List<RestaurantSuggestion> items,
        String notice
) {}
