package ma.kouzina.api.restaurant;

public record RestaurantSuggestion(
        String externalId,
        String source,
        String name,
        String cuisine,
        String address,
        Double lat,
        Double lon,
        Double distanceMeters,
        String priceRange,
        String rating,
        String photoUrl,
        String mapsUrl,
        String openingHours,
        String phone,
        String website
) {}
