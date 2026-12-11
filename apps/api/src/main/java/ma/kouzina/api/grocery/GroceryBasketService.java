package ma.kouzina.api.grocery;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.kouzina.api.catalog.Ingredient;
import ma.kouzina.api.catalog.Product;
import ma.kouzina.api.catalog.ProductRepository;
import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.grocery.dto.GroceryBasketResponse;
import ma.kouzina.api.pricing.ProductPrice;
import ma.kouzina.api.pricing.ProductPriceRepository;

@Service
public class GroceryBasketService {
    private final GroceryBasketRepository baskets;
    private final ProductPriceRepository prices;
    private final ProductRepository products;
    private final ma.kouzina.api.plan.MealPlanRepository plans;
    private final ma.kouzina.api.household.HouseholdService households;
    private final ma.kouzina.api.shopping.ShoppingListService shopping;

    public GroceryBasketService(GroceryBasketRepository baskets, ProductPriceRepository prices, ProductRepository products, ma.kouzina.api.plan.MealPlanRepository plans, ma.kouzina.api.household.HouseholdService households, ma.kouzina.api.shopping.ShoppingListService shopping) {
        this.baskets = baskets; this.prices = prices; this.products = products; this.plans=plans;this.households=households;this.shopping=shopping;
    }

    /** A basket is a live view of one authorized meal plan, not a budget-filling assortment. */
    @Transactional
    public GroceryBasketResponse generate(Long userId, Long planId, String name) {
        var plan=plans.findById(planId).orElseThrow(()->ApiException.notFound("Plan not found."));
        households.requireMembership(plan.getHousehold().getId(),userId);
        plans.lockForBasket(planId); // serialize create-or-reuse for this plan
        GroceryBasket basket=baskets.findByUserIdAndMealPlanId(userId,planId).orElseGet(()->{
            GroceryBasket value=new GroceryBasket();value.setUserId(userId);value.setMealPlanId(planId);
            value.setName(name==null||name.isBlank()?plan.getName():name.trim());
            value.setBudgetCentimes(plan.getBudgetCentimes());value.setCurrency(plan.getCurrency());
            return baskets.saveAndFlush(value);
        });
        return toResponse(basket);
    }

    @Transactional(readOnly = true)
    public List<GroceryBasketResponse> list(Long userId) {
        return baskets.findByUserIdOrderByCreatedAtDesc(userId,org.springframework.data.domain.PageRequest.of(0,20)).stream()
                .map(b -> new GroceryBasketResponse(b.getId(),b.getName(),Money.of(b.getBudgetCentimes(),b.getCurrency()),
                    Money.of(b.getEstimatedTotalCentimes(),b.getCurrency()),Money.of(b.getBudgetCentimes()-b.getEstimatedTotalCentimes(),b.getCurrency()),
                    0,0,false,List.of(),b.getMealPlanId(),null,0,0,0,0,Money.of(0,b.getCurrency()))).toList();
    }

    @Transactional(readOnly = true)
    public GroceryBasketResponse get(Long userId, Long id) {
        return toResponse(require(userId, id));
    }

    @Transactional
    public GroceryBasketResponse updateItem(Long userId, Long basketId, Long itemId, Integer packs, Boolean purchased) {
        GroceryBasket basket = require(userId, basketId);
        if(basket.getMealPlanId()!=null) throw ApiException.conflict("Change meals/portions in the plan, and record purchases in its shopping list.");
        GroceryBasketItem item = basket.getItems().stream().filter(i -> i.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Article introuvable."));
        if (purchased != null) item.setPurchased(purchased);
        if (packs != null) {
            if (packs < 1) throw new ApiException(ma.kouzina.api.common.error.ErrorCode.VALIDATION_FAILED, org.springframework.http.HttpStatus.BAD_REQUEST, "Quantité invalide.");
            long newLine = (item.getUnitPriceCentimes() == null ? 0L : item.getUnitPriceCentimes()) * packs;
            long newTotal = basket.getItems().stream().mapToLong(i -> i.getId().equals(itemId) ? newLine : i.getLineTotalCentimes()).sum();
            if (newTotal > basket.getBudgetCentimes()) {
                throw ApiException.conflict("BUDGET_EXCEEDED: Le panier dépasserait le budget (" + fmt(newTotal) + " / " + fmt(basket.getBudgetCentimes()) + " MAD).");
            }
            item.setPacks(packs);
            item.setPurchaseQty(item.getPackSize().multiply(BigDecimal.valueOf(packs)));
            item.setLineTotalCentimes(newLine);
        }
        recalc(basket);
        return toResponse(baskets.save(basket));
    }

    @Transactional
    public GroceryBasketResponse deleteItem(Long userId, Long basketId, Long itemId) {
        GroceryBasket basket = require(userId, basketId);
        if(basket.getMealPlanId()!=null) throw ApiException.conflict("Change meals/portions in the plan, and record purchases in its shopping list.");
        GroceryBasketItem item = basket.getItems().stream().filter(i -> i.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Article introuvable."));
        basket.getItems().remove(item);
        recalc(basket);
        return toResponse(baskets.save(basket));
    }

    @Transactional
    public GroceryBasketResponse addProduct(Long userId, Long basketId, Long productId, Integer packs) {
        GroceryBasket basket = require(userId, basketId);
        if(basket.getMealPlanId()!=null) throw ApiException.conflict("Change meals/portions in the plan, and record purchases in its shopping list.");
        int pks = packs == null ? 1 : Math.max(1, packs);
        Candidate c = candidates().stream().filter(x -> x.product.getId().equals(productId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Produit introuvable ou sans prix approuvé."));
        long line = c.priceCentimes * pks;
        long newTotal = basket.getItems().stream().mapToLong(GroceryBasketItem::getLineTotalCentimes).sum() + line;
        if (newTotal > basket.getBudgetCentimes()) {
            throw ApiException.conflict("BUDGET_EXCEEDED: Le panier dépasserait le budget (" + fmt(newTotal) + " / " + fmt(basket.getBudgetCentimes()) + " MAD).");
        }
        GroceryBasketItem item = new GroceryBasketItem();
        item.setBasket(basket); item.setProductId(c.product.getId()); item.setIngredientId(c.ingredient.getId());
        item.setName(c.product.getName()); item.setCategory(normalizeCategory(c.ingredient.getCategory()));
        item.setUnit(c.product.getPackUnit()); item.setPackSize(c.product.getPackSize() == null ? BigDecimal.ONE : c.product.getPackSize());
        item.setPacks(pks); item.setPurchaseQty(item.getPackSize().multiply(BigDecimal.valueOf(pks)));
        item.setUnitPriceCentimes(c.priceCentimes); item.setLineTotalCentimes(line); item.setPriced(true);
        item.setEstimatedPrice(c.estimated); item.setImageSlug(slugify(c.ingredient.getCode() != null ? c.ingredient.getCode() : c.product.getName()));
        item.setSortOrder(basket.getItems().size());
        basket.getItems().add(item);
        recalc(basket);
        return toResponse(baskets.save(basket));
    }

    @Transactional
    public GroceryBasketResponse replaceItem(Long userId, Long basketId, Long itemId) {
        GroceryBasket basket = require(userId, basketId);
        if(basket.getMealPlanId()!=null) throw ApiException.conflict("Change meals/portions in the plan, and record purchases in its shopping list.");
        GroceryBasketItem item = basket.getItems().stream().filter(i -> i.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Article introuvable."));
        Set<Long> existing = basket.getItems().stream().map(GroceryBasketItem::getProductId).filter(Objects::nonNull).collect(Collectors.toSet());
        long budgetLeft = basket.getBudgetCentimes() - basket.getItems().stream().mapToLong(i -> i.getId().equals(itemId) ? 0 : i.getLineTotalCentimes()).sum();
        Candidate replacement = candidates().stream()
                .filter(c -> !existing.contains(c.product.getId()))
                .filter(c -> normalizeCategory(c.ingredient.getCategory()).equals(item.getCategory()))
                .filter(c -> c.priceCentimes <= budgetLeft)
                .sorted(Comparator.comparingLong(c -> c.priceCentimes))
                .findFirst()
                .orElseThrow(() -> ApiException.conflict("Aucune alternative moins chère trouvée dans cette catégorie pour le budget restant."));
        item.setProductId(replacement.product.getId());
        item.setIngredientId(replacement.ingredient.getId());
        item.setName(replacement.product.getName());
        item.setCategory(normalizeCategory(replacement.ingredient.getCategory()));
        item.setUnit(replacement.product.getPackUnit());
        item.setPackSize(replacement.product.getPackSize() == null ? BigDecimal.ONE : replacement.product.getPackSize());
        item.setPacks(1);
        item.setPurchaseQty(item.getPackSize());
        item.setUnitPriceCentimes(replacement.priceCentimes);
        item.setLineTotalCentimes(replacement.priceCentimes);
        item.setPriced(true);
        item.setEstimatedPrice(replacement.estimated);
        item.setImageSlug(slugify(replacement.ingredient.getCode() != null ? replacement.ingredient.getCode() : replacement.product.getName()));
        recalc(basket);
        return toResponse(baskets.save(basket));
    }

    @Transactional
    public void delete(Long userId, Long basketId) {
        GroceryBasket basket = require(userId, basketId);
        baskets.delete(basket);
    }

    @Transactional(readOnly = true)
    public List<GroceryBasketResponse.Item> catalog(String category) {
        return candidates().stream()
                .filter(c -> category == null || category.isBlank() || normalizeCategory(c.ingredient.getCategory()).equalsIgnoreCase(category))
                .limit(200)
                .map(c -> new GroceryBasketResponse.Item(null, c.product.getId(), c.ingredient.getId(), c.product.getName(),
                        normalizeCategory(c.ingredient.getCategory()), c.product.getPackUnit(),
                        c.product.getPackSize() == null ? BigDecimal.ONE : c.product.getPackSize(), 1,
                        c.product.getPackSize() == null ? BigDecimal.ONE : c.product.getPackSize(),
                        Money.of(c.priceCentimes), Money.of(c.priceCentimes), true, c.estimated,
                        slugify(c.ingredient.getCode() != null ? c.ingredient.getCode() : c.product.getName()), false))
                .toList();
    }

    private GroceryBasket require(Long userId, Long id) {
        return baskets.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Panier introuvable."));
    }

    private void recalc(GroceryBasket basket) {
        basket.setEstimatedTotalCentimes(basket.getItems().stream().mapToLong(GroceryBasketItem::getLineTotalCentimes).sum());
    }

    private List<Candidate> candidates() {
        List<ProductPrice> approved = prices.findApprovedAsOf(LocalDate.now());
        Map<Long, ProductPrice> latestByProduct = new LinkedHashMap<>();
        for (ProductPrice pp : approved) {
            if (pp.getProduct() == null || pp.getProduct().getId() == null) continue;
            latestByProduct.putIfAbsent(pp.getProduct().getId(), pp); // newest first
        }
        List<Candidate> out = new ArrayList<>();
        for (ProductPrice pp : latestByProduct.values()) {
            Product p = pp.getProduct();
            if (p == null || !p.isActive()) continue;
            Ingredient ing = p.getIngredient();
            if (ing == null) continue;
            long price = pp.getPriceCentimes() == null ? 0 : pp.getPriceCentimes();
            if (price <= 0) continue;
            boolean estimated = "IMPORT".equalsIgnoreCase(pp.getSource()) || "ESTIMATED".equalsIgnoreCase(pp.getSource());
            out.add(new Candidate(p, ing, price, estimated));
        }
        out.sort(Comparator.comparingLong((Candidate c) -> c.priceCentimes).thenComparing(c -> c.product.getName()));
        return out;
    }

    private GroceryBasketResponse toResponse(GroceryBasket basket) {
        if(basket.getMealPlanId()!=null) {
            var plan=plans.findById(basket.getMealPlanId()).orElseThrow(()->ApiException.notFound("Plan not found."));
            households.requireMembership(plan.getHousehold().getId(),basket.getUserId());
            var list=shopping.forPlan(plan.getId(),plan.getHousehold().getId(),basket.getUserId(),"fr");
            var lines=list.items().stream().filter(i->!i.removed()).map(i->new GroceryBasketResponse.Item(
                    i.id(),i.productId(),i.ingredientId(),i.name(),i.category(),i.unit(),
                    i.packCount()>0?i.purchaseQty().divide(BigDecimal.valueOf(i.packCount()),3,java.math.RoundingMode.HALF_UP):BigDecimal.ZERO,
                    i.packCount(),i.purchaseQty(),i.unitPrice(),i.total(),i.priced(),true,slugify(i.code()),i.purchased(),
                    i.requiredQty(),i.pantryQty(),i.usedByMeals(),i.actualTotal(),i.outstandingQty())).toList();
            long dining=plan.getMeals().stream().filter(ma.kouzina.api.plan.Meal::isDiningOut)
                    .mapToLong(m->m.getDiningOutCostCentimes()==null?0:m.getDiningOutCostCentimes()).sum();
            long available=Math.max(0,plan.getBudgetCentimes()-plan.getReserveCentimes()-dining);
            var meals=plan.getMeals().stream().filter(m->!m.isDiningOut()).toList();
            return new GroceryBasketResponse(basket.getId(),basket.getName(),Money.of(available,plan.getCurrency()),list.estimatedTotal(),
                    Money.of(available-list.estimatedTotal().amount(),plan.getCurrency()),lines.size(),(int)lines.stream().map(GroceryBasketResponse.Item::category).distinct().count(),
                    list.estimatedTotal().amount()>available,lines,plan.getId(),list.id(),(int)java.time.temporal.ChronoUnit.DAYS.between(plan.getStartsOn(),plan.getEndsOn())+1,
                    meals.size(),meals.stream().mapToInt(ma.kouzina.api.plan.Meal::getServings).sum(),list.unpricedCount(),list.purchasedTotal());
        }

        List<GroceryBasketResponse.Item> items = basket.getItems().stream().map(i -> new GroceryBasketResponse.Item(
                i.getId(), i.getProductId(), i.getIngredientId(), i.getName(), i.getCategory(), i.getUnit(),
                i.getPackSize(), i.getPacks(), i.getPurchaseQty(),
                i.getUnitPriceCentimes() == null ? null : Money.of(i.getUnitPriceCentimes()),
                Money.of(i.getLineTotalCentimes()), i.isPriced(), i.isEstimatedPrice(), i.getImageSlug(), i.isPurchased())).toList();
        long total = basket.getEstimatedTotalCentimes();
        long remaining = basket.getBudgetCentimes() - total;
        int cats = (int) items.stream().map(GroceryBasketResponse.Item::category).distinct().count();
        return new GroceryBasketResponse(basket.getId(), basket.getName(), Money.of(basket.getBudgetCentimes(), basket.getCurrency()),
                Money.of(total, basket.getCurrency()), Money.of(remaining, basket.getCurrency()), items.size(), cats, total > basket.getBudgetCentimes(), items);
    }

    private static String normalizeCategory(String cat) {
        if (cat == null || cat.isBlank()) return "OTHER";
        return switch (cat.toUpperCase()) {
            case "VEGETABLE", "VEGETABLES" -> "VEGETABLE";
            case "FRUIT", "FRUITS" -> "FRUIT";
            case "PROTEIN", "MEAT", "FISH", "POULTRY" -> "PROTEIN";
            case "DAIRY" -> "DAIRY";
            case "GRAIN", "GRAINS", "CEREAL" -> "GRAIN";
            case "LEGUME", "LEGUMES" -> "LEGUME";
            case "SPICE", "SPICES", "CONDIMENT" -> "SPICE";
            case "BREAD", "BAKERY" -> "BREAD";
            default -> cat.toUpperCase();
        };
    }

    private static String slugify(String s) {
        String n = java.text.Normalizer.normalize(s == null ? "item" : s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "").toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return n.isBlank() ? "item" : n;
    }
    private static String fmt(long centimes) { return String.format(java.util.Locale.US, "%.2f", centimes / 100.0); }

    private record Candidate(Product product, Ingredient ingredient, long priceCentimes, boolean estimated) {}
}
