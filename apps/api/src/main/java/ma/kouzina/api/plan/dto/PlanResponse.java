package ma.kouzina.api.plan.dto;

import java.time.LocalDate;
import java.util.List;

import ma.kouzina.api.common.money.Money;

/**
 * A plan with server-computed money. {@code estimatedTotal} is what the shopping list costs (pack-rounded, after
 * pantry); each meal's {@code estimatedCost} is the value of what it consumes, so meal costs do not add up to it.
 * Waste is the value of purchased-but-unused quantity; substitutions and the shortfall report are deterministic engine
 * output, never client-side guesses.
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
        boolean singleStore,
        String planningMode,
        Money budget,
        Money reserve,
        Money available,
        Money estimatedTotal,
        Money remaining,
        Money waste,
        int wastePercent,
        int seasonalScore,
        Long storeId,
        String storeName,
        List<PlanWarning> warnings,
        List<SubstitutionResponse> substitutions,
        ShortfallResponse shortfall,
        List<MealResponse> meals) {

    public record PlanWarning(String code, String message) {
    }

    public record SubstitutionResponse(
            LocalDate date,
            String slot,
            Long fromIngredientId,
            String fromCode,
            Long toIngredientId,
            String toCode,
            Money saved) {
    }

    public record ShortfallResponse(
            Money gap,
            Money plan,
            Money available,
            List<ShortfallOptionResponse> options) {
    }

    public record ShortfallOptionResponse(
            String code,
            Money saves,
            String slot,
            Integer mealCount,
            Long fromIngredientId,
            String fromCode,
            Long toIngredientId,
            String toCode,
            String message) {
    }

    public record MealResponse(
            Long id,
            LocalDate date,
            String slot,
            RecipeRef recipe,
            int servings,
            Money estimatedCost,
            boolean locked,
            String mealType,
            DiningOutRef diningOut) {
    }

    public record RecipeRef(Long id, String name, int totalMinutes, String imageUrl) {
    }

    public record DiningOutRef(
            String externalId,
            String name,
            String cuisine,
            String address,
            Double lat,
            Double lon,
            String url,
            String source,
            Money estimatedCost) {
    }
}
