package ma.kouzina.api.restaurant;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RestaurantFavoriteRepository extends JpaRepository<RestaurantFavorite, Long> {
    List<RestaurantFavorite> findByUser_IdOrderByCreatedAtDesc(Long userId);
    Optional<RestaurantFavorite> findByUser_IdAndSourceAndExternalId(Long userId, String source, String externalId);
    void deleteByUser_IdAndSourceAndExternalId(Long userId, String source, String externalId);
}
