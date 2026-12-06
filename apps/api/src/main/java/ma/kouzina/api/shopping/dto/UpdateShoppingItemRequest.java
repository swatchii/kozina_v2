package ma.kouzina.api.shopping.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateShoppingItemRequest(@NotNull Boolean purchased) {
}
