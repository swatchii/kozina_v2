package ma.kouzina.api.shopping.dto;

import java.math.BigDecimal;

public record AddShoppingItemRequest(String name, BigDecimal quantity, String unit, Long estimatedPriceCentimes) {
}
