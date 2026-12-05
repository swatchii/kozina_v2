package ma.kouzina.api.user;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserExcludedIngredientRepository extends JpaRepository<UserExcludedIngredient, UserExcludedIngredientId> {

    List<UserExcludedIngredient> findByUserId(Long userId);

    @Modifying
    @Query("delete from UserExcludedIngredient u where u.userId = :userId")
    void deleteAllByUserId(@Param("userId") Long userId);
}
