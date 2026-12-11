package ma.kouzina.api.shopping.dto;

import java.math.BigDecimal;
import java.util.List;

import ma.kouzina.api.common.money.Money;

/**
 * Consolidated shopping list. {@code estimatedTotal} always equals the plan's estimated total and the sum of item totals.
 */
public record ShoppingListResponse(
        Long id,
        Long planId,
        String status,
        Money estimatedTotal,
        Money purchasedTotal,
        int unpricedCount,
        List<Item> items, List<ma.kouzina.api.spending.SpendingModels.Receipt> purchases) {

    /**
     * @param unitPrice price of one pack, null when no approved price exists
     */
    public record Item(
            Long id,
            Long ingredientId,
            String code,
            String name,
            String category,
            BigDecimal requiredQty,
            BigDecimal pantryQty,
            BigDecimal purchaseQty,
            BigDecimal leftoverQty,
            int packCount,
            String unit,
            Long productId,
            String productName,
            String storeName,
            Money unitPrice,
            Money total,
            boolean priced,
            boolean purchased,
            boolean custom,
            boolean removed,
            List<MealRef> usedByMeals, Money actualTotal, BigDecimal purchasedQty, BigDecimal outstandingQty) {
    }

    public record MealRef(Long mealId, String slot, String recipeName, int servings, java.time.LocalDate date) {
    }
}
