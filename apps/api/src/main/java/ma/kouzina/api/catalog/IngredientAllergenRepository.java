package ma.kouzina.api.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface IngredientAllergenRepository extends JpaRepository<IngredientAllergen, IngredientAllergenId> {

    List<IngredientAllergen> findByIngredientId(Long ingredientId);
}
