package ma.kouzina.api.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByIngredient_IdAndActiveTrue(Long ingredientId);

    List<Product> findByIngredient_IdAndStore_IdAndActiveTrue(Long ingredientId, Long storeId);

    List<Product> findByStore_IdAndActiveTrue(Long storeId);
}
