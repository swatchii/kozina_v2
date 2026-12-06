package ma.kouzina.api.plan.dto;

import java.time.LocalDate;
import java.util.List;

import ma.kouzina.api.common.money.Money;

/**
 * A plan with server-computed money. {@code estimatedTotal} is what the shopping list costs (pack-rounded, after
 * pantry); each meal's {@code estimatedCost} is the value of what it consumes, so meal costs do not add up to it.
 */
public record PlanResponse(
        Long id,
        Long householdId,
        String name,
        LocalDate startsOn,
        LocalDate endsOn,
        String status,
        String source,
        String feasibility,
        long seed,
        List<String> slots,
        int maxCookMinutes,
        Money budget,
        Money reserve,
        Money available,
        Money estimatedTotal,
        Money remaining,
        List<PlanWarning> warnings,
        List<MealResponse> meals) {

    public record PlanWarning(String code, String message) {
    }

    public record MealResponse(
            Long id,
            LocalDate date,
            String slot,
            RecipeRef recipe,
            int servings,
            Money estimatedCost,
            boolean locked) {
    }

    public record RecipeRef(Long id, String name, int totalMinutes) {
    }
}
