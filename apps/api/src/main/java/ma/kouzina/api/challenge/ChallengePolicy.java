package ma.kouzina.api.challenge;

import java.net.URI;
import java.util.Set;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.error.ErrorCode;
import org.springframework.http.HttpStatus;

/** Pure domain policy. Links are never fetched or embedded by the server (no SSRF / third-party tracking). */
public final class ChallengePolicy {
    private static final Set<String> VIDEO_HOSTS = Set.of("youtube.com", "www.youtube.com", "m.youtube.com",
            "youtu.be", "vimeo.com", "www.vimeo.com");
    private ChallengePolicy() { }

    public static String text(String value) {
        String clean = value.strip();
        if (clean.isBlank() || clean.indexOf('<') >= 0 || clean.indexOf('>') >= 0
                || clean.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t')) {
            throw invalid("Use plain text without HTML or control characters.");
        }
        return clean;
    }

    public static String video(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            URI uri = URI.create(value.strip());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || !VIDEO_HOSTS.contains(uri.getHost().toLowerCase(java.util.Locale.ROOT))
                    || uri.getRawUserInfo() != null || uri.getPort() != -1 || uri.getRawFragment() != null) {
                throw invalid("Use an HTTPS YouTube or Vimeo link without credentials or a custom port.");
            }
            return uri.toASCIIString();
        } catch (IllegalArgumentException ex) {
            throw invalid("Invalid video link.");
        }
    }

    public static ApiException invalid(String message) {
        return new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, message);
    }
}
