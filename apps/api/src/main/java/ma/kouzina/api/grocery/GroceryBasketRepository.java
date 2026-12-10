package ma.kouzina.api.grocery;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface GroceryBasketRepository extends JpaRepository<GroceryBasket, Long> {
    List<GroceryBasket> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<GroceryBasket> findByIdAndUserId(Long id, Long userId);
}
