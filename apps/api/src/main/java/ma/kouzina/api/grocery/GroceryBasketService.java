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

    public GroceryBasketService(GroceryBasketRepository baskets, ProductPriceRepository prices, ProductRepository products) {
        this.baskets = baskets; this.prices = prices; this.products = products;
    }

    @Transactional
    public GroceryBasketResponse generate(Long userId, long budgetCentimes, String name) {
        if (budgetCentimes < 1000) throw new ApiException(ma.kouzina.api.common.error.ErrorCode.VALIDATION_FAILED, org.springframework.http.HttpStatus.BAD_REQUEST, "Budget minimum: 10 MAD.");
        GroceryBasket basket = new GroceryBasket();
        basket.setUserId(userId);
        basket.setBudgetCentimes(budgetCentimes);
        basket.setCurrency("MAD");
        basket.setName((name == null || name.isBlank()) ? "Panier courses " + (budgetCentimes / 100) + " MAD" : name.trim());
        List<Candidate> candidates = candidates();
        List<Candidate> picked = pick(candidates, budgetCentimes);
        long total = 0;
        int order = 0;
        for (Candidate c : picked) {
            GroceryBasketItem item = new GroceryBasketItem();
            item.setBasket(basket);
            item.setProductId(c.product.getId());
            item.setIngredientId(c.ingredient.getId());
            item.setName(c.product.getName());
            item.setCategory(normalizeCategory(c.ingredient.getCategory()));
            item.setUnit(c.product.getPackUnit());
            item.setPackSize(c.product.getPackSize() == null ? BigDecimal.ONE : c.product.getPackSize());
            item.setPacks(1);
            item.setPurchaseQty(item.getPackSize());
            item.setUnitPriceCentimes(c.priceCentimes);
            item.setLineTotalCentimes(c.priceCentimes);
            item.setPriced(true);
            item.setEstimatedPrice(c.estimated);
            item.setImageSlug(slugify(c.ingredient.getCode() != null ? c.ingredient.getCode() : c.product.getName()));
            item.setPurchased(false);
            item.setSortOrder(order++);
            basket.getItems().add(item);
            total += c.priceCentimes;
        }
        basket.setEstimatedTotalCentimes(total);
        return toResponse(baskets.save(basket));
    }

    @Transactional(readOnly = true)
    public List<GroceryBasketResponse> list(Long userId) {
        return baskets.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public GroceryBasketResponse get(Long userId, Long id) {
        return toResponse(require(userId, id));
    }

    @Transactional
    public GroceryBasketResponse updateItem(Long userId, Long basketId, Long itemId, Integer packs, Boolean purchased) {
        GroceryBasket basket = require(userId, basketId);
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
        GroceryBasketItem item = basket.getItems().stream().filter(i -> i.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Article introuvable."));
        basket.getItems().remove(item);
        recalc(basket);
        return toResponse(baskets.save(basket));
    }

    @Transactional
    public GroceryBasketResponse addProduct(Long userId, Long basketId, Long productId, Integer packs) {
        GroceryBasket basket = require(userId, basketId);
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

    private List<Candidate> pick(List<Candidate> candidates, long budgetCentimes) {
        List<String> priority = List.of("VEGETABLE", "FRUIT", "PROTEIN", "DAIRY", "GRAIN", "LEGUME", "SPICE", "OTHER");
        Map<String, List<Candidate>> byCat = new LinkedHashMap<>();
        for (Candidate c : candidates) {
            byCat.computeIfAbsent(normalizeCategory(c.ingredient.getCategory()), k -> new ArrayList<>()).add(c);
        }
        List<Candidate> picked = new ArrayList<>();
        Set<Long> usedProducts = new HashSet<>();
        Set<Long> usedIngredients = new HashSet<>();
        long total = 0;
        // pass 1: one affordable item per key category
        for (String cat : priority) {
            for (Candidate c : byCat.getOrDefault(cat, List.of())) {
                if (usedProducts.contains(c.product.getId()) || usedIngredients.contains(c.ingredient.getId())) continue;
                if (total + c.priceCentimes > budgetCentimes) continue;
                picked.add(c); usedProducts.add(c.product.getId()); usedIngredients.add(c.ingredient.getId()); total += c.priceCentimes; break;
            }
        }
        // pass 2: fill remaining budget, favor underrepresented categories
        boolean progressed = true;
        while (progressed) {
            progressed = false;
            String targetCat = priority.stream().filter(cat -> byCat.containsKey(cat))
                    .min(Comparator.comparingInt(cat -> (int) picked.stream().filter(p -> normalizeCategory(p.ingredient.getCategory()).equals(cat)).count()))
                    .orElse("OTHER");
            List<String> order = new ArrayList<>();
            order.add(targetCat);
            for (String c : priority) if (!c.equals(targetCat)) order.add(c);
            Candidate chosen = null;
            for (String cat : order) {
                for (Candidate c : byCat.getOrDefault(cat, List.of())) {
                    if (usedProducts.contains(c.product.getId()) || usedIngredients.contains(c.ingredient.getId())) continue;
                    if (total + c.priceCentimes > budgetCentimes) continue;
                    chosen = c; break;
                }
                if (chosen != null) break;
            }
            if (chosen != null) { picked.add(chosen); usedProducts.add(chosen.product.getId()); usedIngredients.add(chosen.ingredient.getId()); total += chosen.priceCentimes; progressed = true; }
        }
        return picked;
    }

    private GroceryBasketResponse toResponse(GroceryBasket basket) {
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
