package ma.kouzina.api.restaurant;

import java.util.List;

public interface RestaurantProvider {
    String source();
    boolean enabled();
    List<RestaurantSuggestion> search(double lat, double lon, int radiusMeters, String query, int limit) throws Exception;
}
