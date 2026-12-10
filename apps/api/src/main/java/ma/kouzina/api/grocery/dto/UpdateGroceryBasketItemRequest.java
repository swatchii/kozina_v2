package ma.kouzina.api.grocery.dto;
import jakarta.validation.constraints.Min;
public record UpdateGroceryBasketItemRequest(Integer packs, Boolean purchased) {
    public UpdateGroceryBasketItemRequest {
        if (packs != null && packs < 1) throw new IllegalArgumentException("packs must be >= 1");
    }
}
