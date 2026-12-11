package ma.kouzina.api.pantry;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PantryItemRepository extends JpaRepository<PantryItem, Long> {

    List<PantryItem> findByHousehold_IdOrderByAddedAtAsc(Long householdId);

    @Query("select p from PantryItem p join fetch p.ingredient where p.household.id = :householdId order by p.addedAt asc")
    List<PantryItem> findWithIngredients(@Param("householdId") Long householdId);

    Optional<PantryItem> findByIdAndHousehold_Id(Long id, Long householdId);

    List<PantryItem> findByHousehold_IdAndExpiresOnBetweenOrderByExpiresOnAsc(
            Long householdId, LocalDate from, LocalDate to);
}
