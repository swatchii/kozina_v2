package ma.kouzina.api.pantry;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PantryItemRepository extends JpaRepository<PantryItem, Long> {

    List<PantryItem> findByHousehold_IdOrderByAddedAtAsc(Long householdId);

    Optional<PantryItem> findByIdAndHousehold_Id(Long id, Long householdId);

    List<PantryItem> findByHousehold_IdAndExpiresOnBetweenOrderByExpiresOnAsc(
            Long householdId, LocalDate from, LocalDate to);
}
