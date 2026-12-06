package ma.kouzina.api.plan.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateMealRequest(@NotNull @Min(1) @Max(20) Integer servings) {
}
