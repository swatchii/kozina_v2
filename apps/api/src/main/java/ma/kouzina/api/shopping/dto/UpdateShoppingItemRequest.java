package ma.kouzina.api.shopping.dto;

import java.math.BigDecimal;

public record UpdateShoppingItemRequest(Boolean purchased, BigDecimal purchaseQty, Boolean removed) {
}
