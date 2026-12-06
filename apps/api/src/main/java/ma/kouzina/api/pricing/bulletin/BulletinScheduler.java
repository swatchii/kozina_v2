package ma.kouzina.api.pricing.bulletin;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Daily check (default 09:00 Casablanca). Bulletins are irregular, so checking daily costs one small request and
 * catches each new article the morning after it is published. Off unless {@code app.bulletin.enabled=true}.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.bulletin", name = "enabled", havingValue = "true")
public class BulletinScheduler {

    private final BulletinImportService importer;

    public BulletinScheduler(BulletinImportService importer) {
        this.importer = importer;
    }

    @Scheduled(cron = "${app.bulletin.cron}", zone = "${app.bulletin.zone}")
    public void importNewBulletins() {
        importer.run("SCHEDULED");
    }
}
