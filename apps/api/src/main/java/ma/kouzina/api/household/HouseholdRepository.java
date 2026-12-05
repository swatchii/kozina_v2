package ma.kouzina.api.household;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HouseholdRepository extends JpaRepository<Household, Long> {

    @Query("""
            select h from Household h
            where exists (
                select 1 from HouseholdMember m
                where m.household = h and m.user.id = :userId
            )
            order by h.createdAt asc
            """)
    List<Household> findAllForUser(@Param("userId") Long userId);

    Optional<Household> findByIdAndOwner_Id(Long id, Long ownerId);
}
