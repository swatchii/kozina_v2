package ma.kouzina.api.household.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateHouseholdRequest(
        @NotBlank @Size(max = 80) String name,
        @Pattern(regexp = "[A-Z]{2}") String countryCode,
        @Pattern(regexp = "[A-Z]{3}") String currency,
        @Pattern(regexp = "fr|ar|en") String locale) {
}
