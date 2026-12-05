package ma.kouzina.api.user.dto;

import java.util.List;
import java.util.Set;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PreferencesRequest(
        @Pattern(regexp = "fr|ar|en", message = "defaultLocale must be fr, ar or en") String defaultLocale,
        @Min(10) @Max(180) Integer maxCookMinutes,
        @Min(1) @Max(5) Integer mealsPerDay,
        @Size(max = 16) List<@Size(max = 30) String> equipment,
        @Size(max = 16) List<@Size(max = 40) String> preferredCuisines,
        @Size(max = 16) Set<@Size(max = 30) String> dietaryPreferences) {
}
