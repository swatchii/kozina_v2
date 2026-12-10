package ma.kouzina.api.grocery.dto;
import java.math.BigDecimal;
import java.util.List;
import ma.kouzina.api.common.money.Money;

public record GroceryBasketResponse(
        Long id, String name, Money budget, Money estimatedTotal, Money remaining,
        int itemCount, int categoryCount, boolean overBudget, List<Item> items) {
    public record Item(Long id, Long productId, Long ingredientId, String name, String category,
            String unit, BigDecimal packSize, int packs, BigDecimal purchaseQty,
            Money unitPrice, Money lineTotal, boolean priced, boolean estimatedPrice,
            String imageSlug, boolean purchased) {}
}
