package ma.kouzina.api.household.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.kouzina.api.household.AgeGroup;

public record AddMemberRequest(
        @NotBlank @Size(max = 80) String displayName,
        AgeGroup ageGroup,
        @Pattern(regexp = "F|M|OTHER") String sex,
        @Size(max = 20) String activityLevel,
        @Size(max = 255) String notes) {
}
