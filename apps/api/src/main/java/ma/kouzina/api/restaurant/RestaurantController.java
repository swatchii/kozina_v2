package ma.kouzina.api.restaurant;

import java.util.List;
import java.util.Map;

import ma.kouzina.api.security.AuthenticatedUser;
import ma.kouzina.api.user.User;
import ma.kouzina.api.user.UserRepository;
import ma.kouzina.api.common.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/restaurants")
public class RestaurantController {

    private final RestaurantService service;
    private final RestaurantFavoriteRepository favorites;
    private final UserRepository users;

    public RestaurantController(RestaurantService service, RestaurantFavoriteRepository favorites, UserRepository users) {
        this.service = service;
        this.favorites = favorites;
        this.users = users;
    }

    @GetMapping("/geocode")
    public List<java.util.Map<String, Object>> geocode(@AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam String q) {
        if (principal == null) throw new ApiException(ma.kouzina.api.common.error.ErrorCode.UNAUTHORIZED, org.springframework.http.HttpStatus.UNAUTHORIZED, "Authentication required");
        return service.geocodeMorocco(q);
    }

    @GetMapping("/search")
    public RestaurantSearchResponse search(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam double lat,
            @RequestParam double lon,
            @RequestParam(defaultValue = "1500") int radiusMeters,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String mealType,
            @RequestParam(required = false) String cuisine,
            @RequestParam(required = false) Integer limit) {
        if (principal == null) throw new ApiException(ma.kouzina.api.common.error.ErrorCode.UNAUTHORIZED, org.springframework.http.HttpStatus.UNAUTHORIZED, "Authentication required");
        return service.search(lat, lon, radiusMeters, q, mealType, cuisine, limit);
    }

    @GetMapping("/favorites")
    public List<RestaurantSuggestion> favorites(@AuthenticationPrincipal AuthenticatedUser principal) {
        if (principal == null) throw new ApiException(ma.kouzina.api.common.error.ErrorCode.UNAUTHORIZED, org.springframework.http.HttpStatus.UNAUTHORIZED, "Authentication required");
        return favorites.findByUser_IdOrderByCreatedAtDesc(principal.id()).stream()
                .map(f -> new RestaurantSuggestion(f.getSource() + ":" + f.getExternalId(), f.getSource(), f.getName(),
                        f.getCuisine(), f.getAddress(), f.getLat(), f.getLon(), null, null, null, null,
                        f.getUrl(), null, null, f.getUrl()))
                .toList();
    }

    @PostMapping("/favorites")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> addFavorite(@AuthenticationPrincipal AuthenticatedUser principal,
            @RequestBody Map<String, Object> body) {
        if (principal == null) throw new ApiException(ma.kouzina.api.common.error.ErrorCode.UNAUTHORIZED, org.springframework.http.HttpStatus.UNAUTHORIZED, "Authentication required");
        String externalId = String.valueOf(body.getOrDefault("externalId", "")).trim();
        String source = String.valueOf(body.getOrDefault("source", "OSM")).trim();
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (externalId.isEmpty() || name.isEmpty()) throw new ApiException(ma.kouzina.api.common.error.ErrorCode.VALIDATION_FAILED, org.springframework.http.HttpStatus.BAD_REQUEST, "externalId and name are required");
        RestaurantFavorite existing = favorites.findByUser_IdAndSourceAndExternalId(principal.id(), source, externalId).orElse(null);
        if (existing != null) return Map.of("id", existing.getId(), "status", "exists");
        User user = users.findById(principal.id()).orElseThrow(() -> new ApiException(ma.kouzina.api.common.error.ErrorCode.UNAUTHORIZED, org.springframework.http.HttpStatus.UNAUTHORIZED, "Authentication required"));
        RestaurantFavorite f = new RestaurantFavorite();
        f.setUser(user);
        f.setExternalId(externalId);
        f.setSource(source);
        f.setName(name);
        f.setCuisine(str(body.get("cuisine")));
        f.setAddress(str(body.get("address")));
        f.setLat(num(body.get("lat")));
        f.setLon(num(body.get("lon")));
        f.setUrl(str(body.get("url")));
        favorites.save(f);
        return Map.of("id", f.getId(), "status", "created");
    }

    @DeleteMapping("/favorites")
    @Transactional
    public Map<String, Object> removeFavorite(@AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam String source, @RequestParam String externalId) {
        if (principal == null) throw new ApiException(ma.kouzina.api.common.error.ErrorCode.UNAUTHORIZED, org.springframework.http.HttpStatus.UNAUTHORIZED, "Authentication required");
        favorites.deleteByUser_IdAndSourceAndExternalId(principal.id(), source, externalId);
        return Map.of("status", "deleted");
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static Double num(Object o) {
        if (o == null) return null;
        try { return Double.parseDouble(String.valueOf(o)); } catch (Exception e) { return null; }
    }
}

