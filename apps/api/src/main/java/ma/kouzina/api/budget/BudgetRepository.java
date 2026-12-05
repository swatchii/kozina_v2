package ma.kouzina.api.budget;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByHousehold_IdOrderByStartsOnDesc(Long householdId);

    java.util.Optional<Budget> findByHousehold_IdAndActiveTrue(Long householdId);
}
