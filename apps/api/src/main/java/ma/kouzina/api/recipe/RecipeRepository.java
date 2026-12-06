package ma.kouzina.api.recipe;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecipeRepository extends JpaRepository<Recipe, Long> {

    /**
     * String filters use '' for "no filter": a null string parameter is bound as bytea by the PostgreSQL driver,
     * which breaks lower()/like. {@code q} must already be lower-case.
     */
    @Query("""
            select r from Recipe r
            where r.isPublic = true
              and lower(r.name) like concat('%', :q, '%')
              and r.prepMinutes + r.cookMinutes <= :maxMinutes
              and (:tag = '' or :tag member of r.dietaryTags)
              and (:slot = '' or :slot member of r.slots)
            """)
    Page<Recipe> search(@Param("q") String q,
            @Param("maxMinutes") Integer maxMinutes,
            @Param("tag") String tag,
            @Param("slot") String slot,
            Pageable pageable);

    List<Recipe> findByIsPublicTrueOrderByIdAsc();

    /** Rows of [ingredientId, number of public recipes using it]. */
    @Query("""
            select ri.ingredient.id, count(distinct ri.recipe.id) from RecipeIngredient ri
            where ri.recipe.isPublic = true
            group by ri.ingredient.id
            """)
    List<Object[]> countPublicRecipesByIngredient();
}
