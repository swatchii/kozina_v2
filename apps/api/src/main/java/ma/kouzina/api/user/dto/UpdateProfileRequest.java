package ma.kouzina.api.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(min = 1, max = 80) String displayName,
        @Pattern(regexp = "fr|ar|en", message = "locale must be fr, ar or en") String locale) {
}
