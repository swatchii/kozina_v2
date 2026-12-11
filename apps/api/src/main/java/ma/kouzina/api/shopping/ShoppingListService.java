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
import ma.kouzina.api.plan.Meal;
import ma.kouzina.api.plan.MealPlan;
import ma.kouzina.api.plan.MealPlanRepository;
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
    private final MealPlanRepository plans;
    private final ma.kouzina.api.spending.SpendingRepository spending;

    public ShoppingListService(ShoppingListRepository lists, ShoppingListItemRepository items,
            IngredientRepository ingredients, ProductRepository products, HouseholdService householdService,
            MealPlanRepository plans, ma.kouzina.api.spending.SpendingRepository spending) {
        this.lists = lists;
        this.items = items;
        this.ingredients = ingredients;
        this.products = products;
        this.householdService = householdService;
        this.plans = plans;
        this.spending = spending;
    }

    /**
     * Empties the list when a plan has no home-cooked meals left (all slots are dining out).
     */
    @Transactional
    public void clearForPlan(Long planId, Long householdId) {
        ShoppingList list = lists.findByMealPlanId(planId).orElseGet(() -> {
            ShoppingList created = new ShoppingList();
            created.setMealPlanId(planId);
            created.setHouseholdId(householdId);
            return lists.save(created);
        });
        lists.deleteGeneratedItems(list.getId());
        long customTotal = lists.findItems(list.getId()).stream()
                .filter(i -> i.isCustom() && !i.isRemoved())
                .mapToLong(ShoppingListItem::getEstimatedTotalCentimes).sum();
        list.setEstimatedTotalCentimes(customTotal);
        lists.save(list);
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
        Map<Long, Boolean> removed = new HashMap<>();
        List<ShoppingListItem> existing = lists.findItems(list.getId());
        List<ShoppingListItem> custom = new java.util.ArrayList<>();
        for (ShoppingListItem item : existing) {
            if (item.isCustom()) {
                custom.add(item);
                continue;
            }
            if (item.getIngredient() != null) {
                purchased.put(item.getIngredient().getId(), item.isPurchased());
                removed.put(item.getIngredient().getId(), item.isRemoved());
            }
        }
        lists.deleteGeneratedItems(list.getId());

        Map<Long, Ingredient> byId = ingredients.findAllById(
                        result.shopping().stream().map(ShoppingLine::ingredientId).toList())
                .stream().collect(Collectors.toMap(Ingredient::getId, Function.identity()));

        List<ShoppingLine> ordered = result.shopping().stream()
                .sorted(Comparator
                        .comparing((ShoppingLine l) -> byId.get(l.ingredientId()).getCategory())
                        .thenComparing(l -> byId.get(l.ingredientId()).getCode()))
                .toList();

        int order = 100; // leave room before/after customs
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
            item.setRemoved(false); // if still required by plan, keep it visible
            item.setSortOrder(order++);
            items.save(item);
        }
        // Recompute total including custom items.
        long total = result.estimatedTotalCentimes();
        for (ShoppingListItem c : custom) {
            if (!c.isRemoved()) total += c.getEstimatedTotalCentimes();
        }
        list.setEstimatedTotalCentimes(total);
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

    @Transactional
    public ShoppingListResponse addCustomItem(Long listId, Long userId, String name, java.math.BigDecimal qty, String unit, Long priceCentimes, String locale) {
        ShoppingList list = lists.findById(listId)
                .orElseThrow(() -> ApiException.notFound("Liste de courses introuvable."));
        householdService.requireMembership(list.getHouseholdId(), userId);
        if (name == null || name.isBlank()) throw new ApiException(ma.kouzina.api.common.error.ErrorCode.VALIDATION_FAILED, org.springframework.http.HttpStatus.BAD_REQUEST, "Nom requis.");
        ShoppingListItem item = new ShoppingListItem();
        item.setShoppingList(list);
        item.setCustom(true);
        item.setCustomName(name.trim());
        item.setRequiredQty(qty == null ? java.math.BigDecimal.ONE : qty);
        item.setPantryQty(java.math.BigDecimal.ZERO);
        item.setPurchaseQty(qty == null ? java.math.BigDecimal.ONE : qty);
        item.setPackCount(1);
        item.setUnit((unit == null || unit.isBlank()) ? "PIECE" : unit.trim().toUpperCase());
        item.setEstimatedUnitPriceCentimes(priceCentimes);
        item.setEstimatedTotalCentimes(priceCentimes == null ? 0 : Math.max(0, priceCentimes));
        item.setPriced(priceCentimes != null);
        item.setPurchased(false);
        item.setRemoved(false);
        item.setSortOrder(999);
        items.save(item);
        recalcListTotal(list);
        return toResponse(list, locale);
    }

    @Transactional
    public ShoppingListResponse updateItem(Long listId, Long itemId, Long userId, java.math.BigDecimal purchaseQty, Boolean purchased, Boolean removed, String locale) {
        ShoppingList list = lists.findById(listId)
                .orElseThrow(() -> ApiException.notFound("Liste de courses introuvable."));
        householdService.requireMembership(list.getHouseholdId(), userId);
        ShoppingListItem item = lists.findItem(listId, itemId)
                .orElseThrow(() -> ApiException.notFound("Article introuvable."));
        if (removed != null) {
            if (removed && !item.isCustom()) {
                // Never remove an ingredient still required by another meal.
                throw new ApiException(ma.kouzina.api.common.error.ErrorCode.VALIDATION_FAILED, org.springframework.http.HttpStatus.CONFLICT,
                        "Impossible de supprimer un ingrédient encore requis par le plan. Modifiez le plan à la place.");
            }
            item.setRemoved(removed);
        }
        if (purchased != null) item.setPurchased(purchased);
        if (purchaseQty != null) {
            if(!item.isCustom()) throw ApiException.conflict("Change meal portions in the plan to change required ingredient quantities.");
            if (purchaseQty.signum() <= 0) throw new ApiException(ma.kouzina.api.common.error.ErrorCode.VALIDATION_FAILED, org.springframework.http.HttpStatus.BAD_REQUEST, "Quantité invalide.");
            item.setPurchaseQty(purchaseQty);
            // if priced and has unit price, keep total as pack-based; for custom items/unit-priced adjust
            if (item.isCustom() && item.getEstimatedUnitPriceCentimes() != null) {
                item.setEstimatedTotalCentimes(item.getEstimatedUnitPriceCentimes() * purchaseQty.longValue());
            }
        }
        recalcListTotal(list);
        return toResponse(list, locale);
    }

    @Transactional
    public ShoppingListResponse deleteCustomItem(Long listId, Long itemId, Long userId, String locale) {
        ShoppingList list = lists.findById(listId)
                .orElseThrow(() -> ApiException.notFound("Liste de courses introuvable."));
        householdService.requireMembership(list.getHouseholdId(), userId);
        ShoppingListItem item = lists.findItem(listId, itemId)
                .orElseThrow(() -> ApiException.notFound("Article introuvable."));
        if (!item.isCustom()) {
            throw new ApiException(ma.kouzina.api.common.error.ErrorCode.VALIDATION_FAILED, org.springframework.http.HttpStatus.CONFLICT,
                    "Impossible de supprimer un ingrédient du plan. Modifiez le plan à la place.");
        }
        items.delete(item);
        recalcListTotal(list);
        return toResponse(list, locale);
    }

    private void recalcListTotal(ShoppingList list) {
        long total = 0;
        for (ShoppingListItem item : lists.findItems(list.getId())) {
            if (!item.isRemoved()) total += item.getEstimatedTotalCentimes();
        }
        list.setEstimatedTotalCentimes(total);
        lists.save(list);
    }

    private ShoppingListResponse toResponse(ShoppingList list, String locale) {
        List<ShoppingListItem> items = lists.findItems(list.getId());
        var receipts=spending.forPrefix(list.getHouseholdId(),"shopping:"+list.getId()+":");
        var actuals=spending.totals(receipts);
        Map<Long, List<ShoppingListResponse.MealRef>> usedBy = usedByMeals(list.getMealPlanId());
        long purchasedTotal = receipts.stream().mapToLong(r->r.total().amount()).sum();
        int unpriced = 0;
        List<ShoppingListResponse.Item> out = new java.util.ArrayList<>();
        for (ShoppingListItem item : items) {
            String key=ma.kouzina.api.spending.SpendingModels.shoppingKey(list.getId(),item.getIngredient()==null?null:item.getIngredient().getId(),item.getId());
            var actual=actuals.getOrDefault(key,ma.kouzina.api.spending.SpendingModels.Totals.ZERO);
            var purchaseQty=item.isPriced()?item.getPurchaseQty():item.getRequiredQty().subtract(item.getPantryQty()).max(java.math.BigDecimal.ZERO);
            var netRequired=item.getRequiredQty().subtract(item.getPantryQty()).max(java.math.BigDecimal.ZERO);
            if (!item.isPriced() && !item.isRemoved()) {
                unpriced++;
            }
            Product product = item.getProduct();
            String code = item.isCustom() ? "custom" : item.getIngredient().getCode();
            String name = item.isCustom() ? item.getCustomName() : IngredientNames.of(item.getIngredient(), locale);
            String category = item.isCustom() ? "OTHER" : item.getIngredient().getCategory();
            java.math.BigDecimal leftover = item.getPurchaseQty() == null || item.getRequiredQty() == null
                    ? java.math.BigDecimal.ZERO
                    : item.getPantryQty().add(purchaseQty).subtract(item.getRequiredQty()).max(java.math.BigDecimal.ZERO);
            out.add(new ShoppingListResponse.Item(
                    item.getId(),
                    item.getIngredient() == null ? null : item.getIngredient().getId(),
                    code,
                    name,
                    category,
                    item.getRequiredQty(),
                    item.getPantryQty(),
                    purchaseQty,
                    leftover,
                    item.getPackCount(),
                    item.getUnit(),
                    product == null ? null : product.getId(),
                    product == null ? null : product.getName(),
                    product == null || product.getStore() == null ? null : product.getStore().getName(),
                    item.getEstimatedUnitPriceCentimes() == null ? null : Money.of(item.getEstimatedUnitPriceCentimes()),
                    Money.of(item.getEstimatedTotalCentimes()),
                    item.isPriced(),
                    item.isPurchased() || actual.quantity().compareTo(netRequired)>=0,
                    item.isCustom(),
                    item.isRemoved(),
                    item.getIngredient() == null ? List.of() : usedBy.getOrDefault(item.getIngredient().getId(), List.of()),
                    Money.of(actual.centimes()),actual.quantity(),netRequired.subtract(actual.quantity()).max(java.math.BigDecimal.ZERO)));
        }
        return new ShoppingListResponse(list.getId(), list.getMealPlanId(), list.getStatus(),
                Money.of(list.getEstimatedTotalCentimes()), Money.of(purchasedTotal), unpriced, out,receipts);
    }

    private Map<Long, List<ShoppingListResponse.MealRef>> usedByMeals(Long planId) {
        MealPlan plan = plans.findById(planId).orElse(null);
        if (plan == null) return Map.of();
        Map<Long, List<ShoppingListResponse.MealRef>> map = new HashMap<>();
        for (Meal meal : plan.getMeals()) {
            if (meal.isDiningOut() || meal.getRecipe() == null) continue;
            String recipeName = meal.getRecipe().getName();
            for (var ri : meal.getRecipe().getIngredients()) {
                if (ri.isOptional() || ri.getIngredient() == null) continue;
                Long ingId = ri.getIngredient().getId();
                map.computeIfAbsent(ingId, k -> new java.util.ArrayList<>());
                List<ShoppingListResponse.MealRef> refs = map.get(ingId);
                boolean exists = refs.stream().anyMatch(r -> r.mealId().equals(meal.getId()));
                if (!exists) {
                    refs.add(new ShoppingListResponse.MealRef(meal.getId(), meal.getSlot(), recipeName,meal.getServings(),meal.getMealDate()));
                }
            }
        }
        return map;
    }
}
