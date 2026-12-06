package ma.kouzina.api.pricing.bulletin;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BulletinImportRunRepository extends JpaRepository<BulletinImportRun, Long> {

    boolean existsBySourceAndArticleIdAndStatusIn(String source, String articleId, Collection<String> statuses);

    List<BulletinImportRun> findTop20ByOrderByCreatedAtDescIdDesc();
}
