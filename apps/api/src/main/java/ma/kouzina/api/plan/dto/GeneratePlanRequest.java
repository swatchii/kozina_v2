package ma.kouzina.api.plan.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Every field is optional. Defaults: today + 6 days, BREAKFAST/LUNCH/DINNER, the user's max cook time,
 * one serving per household member, and the household's active budget.
 */
public record GeneratePlanRequest(
        String name,
        LocalDate startsOn,
        LocalDate endsOn,
        @Size(min = 1, max = 4) List<String> slots,
        @Min(10) @Max(180) Integer maxCookMinutes,
        @Min(1) @Max(20) Integer servings,
        @Positive Long budgetCentimes,
        @DecimalMin("0") @DecimalMax("30") BigDecimal reservePercent,
        Boolean singleStore,
        @Min(0) @Max(21) Integer restaurantMealsPerWeek,
        @Size(max = 7) List<String> restaurantPreferredDays,
        @Size(max = 4) List<String> restaurantPreferredSlots,
        String planningMode) {
}
