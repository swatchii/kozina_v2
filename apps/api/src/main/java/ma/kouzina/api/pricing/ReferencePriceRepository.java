package ma.kouzina.api.pricing;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReferencePriceRepository extends JpaRepository<ReferencePrice, Long> {

    Optional<ReferencePrice> findByIngredient_IdAndMarketAndWeekOf(Long ingredientId, String market, LocalDate weekOf);

    /** Latest band for an ingredient in a market strictly before a week, e.g. to complete a partial bulletin line. */
    Optional<ReferencePrice> findTopByIngredient_CodeAndMarketAndWeekOfBeforeOrderByWeekOfDesc(
            String ingredientCode, String market, LocalDate weekOf);

    /** Newest first; callers keep the first row per ingredient. */
    List<ReferencePrice> findAllByOrderByWeekOfDescIdDesc();
}
