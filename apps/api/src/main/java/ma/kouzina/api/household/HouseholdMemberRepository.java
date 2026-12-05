package ma.kouzina.api.household;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HouseholdMemberRepository extends JpaRepository<HouseholdMember, Long> {

    List<HouseholdMember> findByHousehold_IdOrderByCreatedAtAsc(Long householdId);

    Optional<HouseholdMember> findByHousehold_IdAndUser_Id(Long householdId, Long userId);

    Optional<HouseholdMember> findByIdAndHousehold_Id(Long id, Long householdId);

    boolean existsByHousehold_IdAndUser_Id(Long householdId, Long userId);
}
