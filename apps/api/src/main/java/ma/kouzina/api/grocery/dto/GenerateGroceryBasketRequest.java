package ma.kouzina.api.grocery.dto;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
public record GenerateGroceryBasketRequest(@NotNull @Min(1) Long budgetCentimes, String name) {}
