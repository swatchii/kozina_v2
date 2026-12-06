package ma.kouzina.api.shopping;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.kouzina.api.catalog.Ingredient;
import ma.kouzina.api.catalog.IngredientNames;
import ma.kouzina.api.catalog.IngredientRepository;
import ma.kouzina.api.catalog.Product;
import ma.kouzina.api.catalog.ProductRepository;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.household.HouseholdService;
import ma.kouzina.api.optimization.EngineModels.PlanResult;
import ma.kouzina.api.optimization.EngineModels.ShoppingLine;
import ma.kouzina.api.shopping.dto.ShoppingListResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ShoppingListService {

    private final ShoppingListRepository lists;
    private final ShoppingListItemRepository items;
    private final IngredientRepository ingredients;
    private final ProductRepository products;
    private final HouseholdService householdService;

    public ShoppingListService(ShoppingListRepository lists, ShoppingListItemRepository items,
            IngredientRepository ingredients, ProductRepository products, HouseholdService householdService) {
        this.lists = lists;
        this.items = items;
        this.ingredients = ingredients;
        this.products = products;
        this.householdService = householdService;
    }

    /**
     * Rewrites the list from the engine's basket so list and plan totals can never drift apart.
     * "Purchased" ticks survive for ingredients that are still on the list.
     */
    @Transactional
    public void syncFromPlan(Long planId, Long householdId, PlanResult result) {
        ShoppingList list = lists.findByMealPlanId(planId).orElseGet(() -> {
            ShoppingList created = new ShoppingList();
            created.setMealPlanId(planId);
            created.setHouseholdId(householdId);
            return lists.save(created);
        });

        Map<Long, Boolean> purchased = new HashMap<>();
        for (ShoppingListItem item : lists.findItems(list.getId())) {
            purchased.put(item.getIngredient().getId(), item.isPurchased());
        }
        lists.deleteItems(list.getId());

        Map<Long, Ingredient> byId = ingredients.findAllById(
                        result.shopping().stream().map(ShoppingLine::ingredientId).toList())
                .stream().collect(Collectors.toMap(Ingredient::getId, Function.identity()));

        List<ShoppingLine> ordered = result.shopping().stream()
                .sorted(Comparator
                        .comparing((ShoppingLine l) -> byId.get(l.ingredientId()).getCategory())
                        .thenComparing(l -> byId.get(l.ingredientId()).getCode()))
                .toList();

        int order = 0;
        for (ShoppingLine line : ordered) {
            Ingredient ingredient = byId.get(line.ingredientId());
            ShoppingListItem item = new ShoppingListItem();
            item.setShoppingList(list);
            item.setIngredient(ingredient);
            item.setProduct(line.productId() == null ? null : products.getReferenceById(line.productId()));
            item.setRequiredQty(line.requiredQty());
            item.setPantryQty(line.pantryQty());
            item.setPurchaseQty(line.purchaseQty());
            item.setPackCount(Math.toIntExact(line.packCount()));
            item.setUnit(ingredient.getBaseUnit());
            item.setEstimatedUnitPriceCentimes(line.productId() == null ? null : line.unitPriceCentimes());
            item.setEstimatedTotalCentimes(line.lineTotalCentimes());
            item.setPriced(line.priced());
            item.setPurchased(purchased.getOrDefault(line.ingredientId(), false));
            item.setSortOrder(order++);
            items.save(item);
        }
        list.setEstimatedTotalCentimes(result.estimatedTotalCentimes());
        lists.save(list);
    }

    public ShoppingListResponse forPlan(Long planId, Long householdId, Long userId, String locale) {
        householdService.requireMembership(householdId, userId);
        ShoppingList list = lists.findByMealPlanId(planId)
                .orElseThrow(() -> ApiException.notFound("Liste de courses introuvable."));
        return toResponse(list, locale);
    }

    @Transactional
    public ShoppingListResponse setPurchased(Long listId, Long itemId, Long userId, boolean purchased, String locale) {
        ShoppingList list = lists.findById(listId)
                .orElseThrow(() -> ApiException.notFound("Liste de courses introuvable."));
        householdService.requireMembership(list.getHouseholdId(), userId);
        ShoppingListItem item = lists.findItem(listId, itemId)
                .orElseThrow(() -> ApiException.notFound("Article introuvable."));
        item.setPurchased(purchased);
        return toResponse(list, locale);
    }

    private ShoppingListResponse toResponse(ShoppingList list, String locale) {
        List<ShoppingListItem> items = lists.findItems(list.getId());
        long purchasedTotal = 0L;
        int unpriced = 0;
        List<ShoppingListResponse.Item> out = new java.util.ArrayList<>();
        for (ShoppingListItem item : items) {
            if (item.isPurchased()) {
                purchasedTotal += item.getEstimatedTotalCentimes();
            }
            if (!item.isPriced()) {
                unpriced++;
            }
            Product product = item.getProduct();
            out.add(new ShoppingListResponse.Item(
                    item.getId(),
                    item.getIngredient().getId(),
                    item.getIngredient().getCode(),
                    IngredientNames.of(item.getIngredient(), locale),
                    item.getIngredient().getCategory(),
                    item.getRequiredQty(),
                    item.getPantryQty(),
                    item.getPurchaseQty(),
                    item.getPackCount(),
                    item.getUnit(),
                    product == null ? null : product.getId(),
                    product == null ? null : product.getName(),
                    product == null || product.getStore() == null ? null : product.getStore().getName(),
                    item.getEstimatedUnitPriceCentimes() == null ? null : Money.of(item.getEstimatedUnitPriceCentimes()),
                    Money.of(item.getEstimatedTotalCentimes()),
                    item.isPriced(),
                    item.isPurchased()));
        }
        return new ShoppingListResponse(list.getId(), list.getMealPlanId(), list.getStatus(),
                Money.of(list.getEstimatedTotalCentimes()), Money.of(purchasedTotal), unpriced, out);
    }
}
