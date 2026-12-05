package ma.kouzina.api.pricing;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductPriceRepository extends JpaRepository<ProductPrice, Long> {

    Optional<ProductPrice> findTopByProduct_IdAndStore_IdAndStatusOrderByObservedOnDesc(
            Long productId, Long storeId, String status);

    List<ProductPrice> findByProduct_IdAndStatusOrderByObservedOnDesc(Long productId, String status);

    List<ProductPrice> findByProduct_IdAndStatusAndObservedOnLessThanEqualOrderByObservedOnDesc(
            Long productId, String status, LocalDate observedOn);

    List<ProductPrice> findByStatusOrderByCreatedAtDesc(String status);

    List<ProductPrice> findBySubmittedByOrderByCreatedAtDesc(Long userId);
}
