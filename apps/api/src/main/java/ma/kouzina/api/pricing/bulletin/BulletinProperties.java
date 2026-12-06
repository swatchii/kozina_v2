package ma.kouzina.api.pricing.bulletin;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.bulletin")
public record BulletinProperties(boolean enabled, String cron, String zone, String apiUrl, String userAgent) {
}
