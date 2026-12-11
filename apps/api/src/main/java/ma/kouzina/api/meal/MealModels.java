package ma.kouzina.api.meal;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import ma.kouzina.api.optimization.EngineModels.ProteinGroup;

public final class MealModels {
    private MealModels() { }
    public enum Priority { BALANCED, COST, TIME, NEAREST }
    public enum Mode { COOK, INGREDIENTS, PREPARED }
    public enum PaymentOutcome { APPROVE, DECLINE }
    public record Criteria(
            @Min(1) @Max(1000000) long budgetCentimes,
            @Min(1) @Max(12) int servings,
            @Min(0) @Max(240) int maxCookMinutes,
            @Min(1) @Max(360) int maxReadyMinutes,
            @DecimalMin("0.5") @DecimalMax("30") double maxDistanceKm,
            @DecimalMin("33.40") @DecimalMax("33.80") double latitude,
            @DecimalMin("-7.85") @DecimalMax("-7.35") double longitude,
            @NotNull Priority priority,
            @NotNull @Size(max=8) Set<@Pattern(regexp="[A-Z_]{2,30}") String> dietaryTags,
            @NotNull @Size(max=20) Set<@Pattern(regexp="[A-Z_]{2,30}") String> excludedAllergens,
            @NotNull @Size(max=30) Set<@Pattern(regexp="[a-z_]{2,60}") String> excludedIngredients,
            @Min(0) @Max(500) int minVegetableGrams,
            ProteinGroup proteinGroup,
            @Positive Long householdId, boolean usePantry,
            @Pattern(regexp="BREAKFAST|LUNCH|DINNER") String mealSlot) { }
    public record Ingredient(long id, String code, String unit, BigDecimal quantity) { }
    public record Meal(long id, String slug, String name, String cuisine, int cookMinutes,
            Set<String> dietaryTags, Set<String> allergens, ProteinGroup proteinGroup,
            int vegetableGrams, List<Ingredient> ingredients) { }
    public record Pack(String ingredientCode, BigDecimal size, long priceCentimes, int stock) { }
    public record Merchant(String id, String name, double latitude, double longitude,
            int deliveryMinutes, long deliveryCentimes, long serviceCentimes) { }
    public record Grocer(Merchant merchant, Map<String, Pack> packs) { }
    public record Menu(String id, Merchant merchant, Meal meal, long pricePerServingCentimes, int stock) { }
    public record Market(boolean sandbox, String source, List<Grocer> grocers, List<Menu> menus) { }
    public record BasketLine(String ingredient, String unit, BigDecimal requiredQuantity,
            BigDecimal pantryQuantity, BigDecimal packSize, long packs, long subtotalCentimes) { }
    public record Option(String key, Mode mode, String mealName, String merchantId, String merchantName,
            long subtotalCentimes, long deliveryCentimes, long serviceCentimes, long totalCentimes,
            int cookMinutes, int deliveryMinutes, int readyMinutes, double distanceKm,
            int similarityPercent, double objective, boolean paretoEfficient,
            Long differenceFromCookCentimes, boolean sandbox, List<BasketLine> basket) { }
    public record Recommendation(long recipeId, String name, int vegetableGrams,
            ProteinGroup proteinGroup, Set<String> dietaryTags, Set<String> allergens,
            List<Ingredient> requirementsPerServing, List<Option> options) { }
    public record Result(boolean sandbox, String source, String algorithm, int evaluatedOptions,
            Map<String,Integer> rejected, long minimumBudgetCentimes, List<Recommendation> recommendations) { }
    public record QuoteRequest(@NotNull @Valid Criteria criteria, @Positive long recipeId,
            @NotBlank @Size(max=100) String optionKey) { }
    public record Quote(UUID id, Instant expiresAt, Criteria criteria, String recipeName, Option option) { }
    public record PayRequest(@NotNull UUID quoteId, @NotNull UUID idempotencyKey,
            @NotNull PaymentOutcome outcome, @NotBlank @Pattern(regexp="CENTRE|MAARIF|ANFA") String deliveryArea) { }
    public record Order(UUID id, UUID quoteId, String status, long totalCentimes, String currency,
            String paymentReference, String deliveryArea, Instant createdAt, boolean sandbox,
            String recipeName, Option option) { }
}
