package ma.kouzina.api.catalog;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IngredientRepository extends JpaRepository<Ingredient, Long> {

    List<Ingredient> findByCategory(String category);

    java.util.Optional<Ingredient> findByCode(String code);

    @Query("""
            select distinct i from Ingredient i
            join i.translations t
            where lower(t.name) like lower(concat('%', :q, '%'))
              and (:category is null or i.category = :category)
            """)
    Page<Ingredient> search(@Param("q") String q, @Param("category") String category, Pageable pageable);
}
