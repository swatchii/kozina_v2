package ma.kouzina.api.plan;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MealPlanRepository extends JpaRepository<MealPlan, Long> {

    List<MealPlan> findByHousehold_IdOrderByStartsOnDescIdDesc(Long householdId);

    Optional<MealPlan> findByHousehold_IdAndStatus(Long householdId, String status);
}
