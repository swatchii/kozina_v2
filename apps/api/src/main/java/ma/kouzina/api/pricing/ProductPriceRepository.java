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

    Optional<ProductPrice> findByProduct_IdAndStore_IdAndObservedOnAndSourceAndSubmittedBy(
            Long productId, Long storeId, LocalDate observedOn, String source, Long submittedBy);

    /** Approved observations up to a date, newest first; callers keep the first row per product. */
    @org.springframework.data.jpa.repository.Query("""
            select pp from ProductPrice pp
            join fetch pp.product p
            where pp.status = 'APPROVED'
              and p.active = true
              and pp.observedOn <= :asOf
            order by pp.observedOn desc, pp.id desc
            """)
    List<ProductPrice> findApprovedAsOf(@org.springframework.data.repository.query.Param("asOf") LocalDate asOf);
}
