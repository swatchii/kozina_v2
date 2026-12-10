package ma.kouzina.api.optimization;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Value types of the optimization engine. Pure Java: no Spring, no JPA (docs/BUDGET-ENGINE.md).
 */
public final class EngineModels {

    private EngineModels() {
    }

    public enum Feasibility { FEASIBLE, FEASIBLE_WITH_WARNINGS, INFEASIBLE }

    /** Main protein source of a dish, used to vary and balance a plan. */
    public enum ProteinGroup { RED_MEAT, POULTRY, FISH, EGG, LEGUME, DAIRY, NONE }

    /**
     * A recipe as the engine sees it. {@code perServing} maps ingredientId to quantity in base unit.
     *
     * @param vegetableGrams grams of vegetables per serving
     * @param cuisine cuisine family (e.g. MOROCCAN, INTERNATIONAL); used only for diversity scoring
     * @param slug stable recipe slug; used only for diversity/similarity heuristics
     */
    public record RecipeCandidate(
            long id,
            String name,
            int totalMinutes,
            Set<String> slots,
            Set<String> dietaryTags,
            Map<Long, BigDecimal> perServing,
            ProteinGroup proteinGroup,
            int vegetableGrams,
            String cuisine,
            String slug) {

        /** Recipe without nutrition hints (protein group unknown, no vegetables): used by synthetic fixtures. */
        public RecipeCandidate(long id, String name, int totalMinutes, Set<String> slots, Set<String> dietaryTags,
                Map<Long, BigDecimal> perServing) {
            this(id, name, totalMinutes, slots, dietaryTags, perServing, ProteinGroup.NONE, 0, "UNKNOWN", "");
        }

        public RecipeCandidate(long id, String name, int totalMinutes, Set<String> slots, Set<String> dietaryTags,
                Map<Long, BigDecimal> perServing, ProteinGroup proteinGroup, int vegetableGrams) {
            this(id, name, totalMinutes, slots, dietaryTags, perServing, proteinGroup, vegetableGrams, "UNKNOWN", "");
        }
    }

    /** One purchasable pack with its latest approved price. */
    public record PriceOption(
            long productId,
            long ingredientId,
            Long storeId,
            BigDecimal packSize,
            long priceCentimes,
            LocalDate observedOn) {

        public PriceOption(long productId, long ingredientId, BigDecimal packSize, long priceCentimes,
                LocalDate observedOn) {
            this(productId, ingredientId, null, packSize, priceCentimes, observedOn);
        }
    }

    /** Catalog snapshot the engine works on. */
    public record Catalog(
            Map<Long, RecipeCandidate> recipes,
            Map<Long, List<PriceOption>> optionsByIngredient,
            Map<Long, String> ingredientCodes,
            Map<Long, Map<Integer, String>> seasonality) {

        public Catalog(Map<Long, RecipeCandidate> recipes, Map<Long, List<PriceOption>> optionsByIngredient,
                Map<Long, String> ingredientCodes) {
            this(recipes, optionsByIngredient, ingredientCodes, Map.of());
        }

        /** ABUNDANT / AVAILABLE / IMPORTED for an ingredient in a month, or null when unknown. */
        public String seasonalityLevel(long ingredientId, int month) {
            return seasonality.getOrDefault(ingredientId, Map.of()).get(month);
        }
    }

    public record PlanRequest(
            long budgetCentimes,
            BigDecimal reservePercent,
            LocalDate start,
            LocalDate end,
            List<String> slots,
            int servings,
            int maxCookMinutes,
            Set<String> requiredDietaryTags,
            Set<Long> excludedIngredientIds,
            Map<Long, BigDecimal> pantry,
            long seed,
            boolean singleStore,
            boolean studentMode) {

        public PlanRequest(long budgetCentimes, BigDecimal reservePercent, LocalDate start, LocalDate end,
                List<String> slots, int servings, int maxCookMinutes, Set<String> requiredDietaryTags,
                Set<Long> excludedIngredientIds, Map<Long, BigDecimal> pantry, long seed) {
            this(budgetCentimes, reservePercent, start, end, slots, servings, maxCookMinutes,
                    requiredDietaryTags, excludedIngredientIds, pantry, seed, false, false);
        }

        public PlanRequest(long budgetCentimes, BigDecimal reservePercent, LocalDate start, LocalDate end,
                List<String> slots, int servings, int maxCookMinutes, Set<String> requiredDietaryTags,
                Set<Long> excludedIngredientIds, Map<Long, BigDecimal> pantry, long seed, boolean singleStore) {
            this(budgetCentimes, reservePercent, start, end, slots, servings, maxCookMinutes,
                    requiredDietaryTags, excludedIngredientIds, pantry, seed, singleStore, false);
        }

        public int durationDays() {
            return (int) (end.toEpochDay() - start.toEpochDay()) + 1;
        }
    }

    /** One slot of a plan. */
    public record MealAssignment(LocalDate date, String slot, long recipeId, int servings, boolean locked) {

        public MealAssignment withRecipe(long newRecipeId) {
            return new MealAssignment(date, slot, newRecipeId, servings, locked);
        }
    }

    public record ShoppingLine(
            long ingredientId,
            BigDecimal requiredQty,
            BigDecimal pantryQty,
            BigDecimal purchaseQty,
            long packCount,
            Long productId,
            Long storeId,
            long unitPriceCentimes,
            long lineTotalCentimes,
            boolean priced) {
    }

    public record Warning(String code, String message) {
    }

    /** A cheaper ingredient swap surfaced to the user; the recipe itself is unchanged. */
    public record Substitution(
            LocalDate date,
            String slot,
            long fromIngredientId,
            long toIngredientId,
            String fromCode,
            String toCode,
            long savedCentimes) {
    }

    public record ShortfallOption(
            String code,
            long savesCentimes,
            String slot,
            Integer mealCount,
            Long fromIngredientId,
            Long toIngredientId,
            String fromCode,
            String toCode,
            String message) {
    }

    /** Why the plan is over budget, with concrete deterministic options (docs/BUDGET-ENGINE.md step 5). */
    public record Shortfall(
            long gapCentimes,
            long planCentimes,
            long availableCentimes,
            List<ShortfallOption> options) {
    }

    public record PlanResult(
            List<MealAssignment> meals,
            List<Long> mealCostsCentimes,
            List<ShoppingLine> shopping,
            long estimatedTotalCentimes,
            long reserveCentimes,
            long availableCentimes,
            Feasibility feasibility,
            List<Warning> warnings,
            long seed,
            long wasteCentimes,
            int wastePercent,
            int seasonalScore,
            Long storeId,
            List<Substitution> substitutions,
            Shortfall shortfall) {

        public long remainingCentimes() {
            return availableCentimes - estimatedTotalCentimes;
        }
    }

    /** Thrown when a requested slot has no eligible recipe at all. */
    public static final class NoCandidatesException extends RuntimeException {

        private final String slot;
        private final List<String> missingPriceIngredients;
        private final String closestRecipe;
        private final List<String> closestRecipeMissing;

        /**
         * @param missingPriceIngredients unpriced ingredients of this slot's otherwise-eligible recipes
         * @param closestRecipe the eligible recipe with the fewest unpriced ingredients, or null
         */
        public NoCandidatesException(String slot, List<String> missingPriceIngredients, String closestRecipe,
                List<String> closestRecipeMissing) {
            super("No eligible recipe for slot " + slot);
            this.slot = slot;
            this.missingPriceIngredients = List.copyOf(missingPriceIngredients);
            this.closestRecipe = closestRecipe;
            this.closestRecipeMissing = List.copyOf(closestRecipeMissing);
        }

        public String closestRecipe() {
            return closestRecipe;
        }

        public List<String> closestRecipeMissing() {
            return closestRecipeMissing;
        }

        public String slot() {
            return slot;
        }

        public List<String> missingPriceIngredients() {
            return missingPriceIngredients;
        }
    }

    /** Thrown when a specific recipe cannot be used for a meal. */
    public static final class IneligibleRecipeException extends RuntimeException {

        public IneligibleRecipeException(String message) {
            super(message);
        }
    }
}
