package ma.kouzina.api.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.security")
public record SecurityProperties(int bcryptStrength, List<String> corsAllowedOrigins) {

    public SecurityProperties {
        if (bcryptStrength < 10 || bcryptStrength > 16) {
            throw new IllegalArgumentException("bcrypt-strength must be between 10 and 16");
        }
    }
}
