package ma.kouzina.api.grocery.dto;
import java.math.BigDecimal;
import java.util.List;
import ma.kouzina.api.common.money.Money;

public record GroceryBasketResponse(
        Long id, String name, Money budget, Money estimatedTotal, Money remaining,
        int itemCount, int categoryCount, boolean overBudget, List<Item> items,
        Long planId,Long shoppingListId,int days,int mealCount,int totalPortions,int unpricedCount,Money actualTotal) {
    public GroceryBasketResponse(Long id,String name,Money budget,Money estimatedTotal,Money remaining,int itemCount,int categoryCount,boolean overBudget,List<Item> items) {
        this(id,name,budget,estimatedTotal,remaining,itemCount,categoryCount,overBudget,items,null,null,0,0,0,0,Money.of(0));
    }
    public record Item(Long id, Long productId, Long ingredientId, String name, String category,
            String unit, BigDecimal packSize, int packs, BigDecimal purchaseQty,
            Money unitPrice, Money lineTotal, boolean priced, boolean estimatedPrice,
            String imageSlug, boolean purchased, BigDecimal requiredQty,BigDecimal pantryQty,
            List<ma.kouzina.api.shopping.dto.ShoppingListResponse.MealRef> usedByMeals,Money actualTotal,BigDecimal outstandingQty) {
        public Item(Long id,Long productId,Long ingredientId,String name,String category,String unit,BigDecimal packSize,int packs,BigDecimal purchaseQty,
                Money unitPrice,Money lineTotal,boolean priced,boolean estimatedPrice,String imageSlug,boolean purchased) {
            this(id,productId,ingredientId,name,category,unit,packSize,packs,purchaseQty,unitPrice,lineTotal,priced,estimatedPrice,imageSlug,purchased,
                    purchaseQty,BigDecimal.ZERO,List.of(),Money.of(0),purchaseQty);
        }
    }
}
