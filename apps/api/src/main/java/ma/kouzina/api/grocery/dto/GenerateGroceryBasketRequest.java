package ma.kouzina.api.grocery.dto;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
public record GenerateGroceryBasketRequest(@Min(1) Long budgetCentimes, @jakarta.validation.constraints.Size(max=120) String name,
        @NotNull @Min(1) Long mealPlanId) {}
