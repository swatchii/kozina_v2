package ma.kouzina.api.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SeasonalAvailabilityRepository extends JpaRepository<SeasonalAvailability, SeasonalAvailabilityId> {

    List<SeasonalAvailability> findByIngredientId(Long ingredientId);
}
