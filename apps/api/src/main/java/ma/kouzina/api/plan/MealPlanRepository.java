package ma.kouzina.api.plan;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MealPlanRepository extends JpaRepository<MealPlan, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from MealPlan p where p.id = :id")
    java.util.Optional<MealPlan> lockForBasket(@org.springframework.data.repository.query.Param("id") Long id);

    List<MealPlan> findByHousehold_IdOrderByStartsOnDescIdDesc(Long householdId);

    Optional<MealPlan> findByHousehold_IdAndStatus(Long householdId, String status);
}
