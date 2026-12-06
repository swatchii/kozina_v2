package ma.kouzina.api.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.kouzina.api.catalog.Ingredient;
import ma.kouzina.api.catalog.IngredientNames;
import ma.kouzina.api.catalog.IngredientRepository;
import ma.kouzina.api.catalog.Product;
import ma.kouzina.api.catalog.ProductRepository;
import ma.kouzina.api.catalog.Store;
import ma.kouzina.api.catalog.StoreRepository;
import ma.kouzina.api.common.error.ApiErrorDetail;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.error.ErrorCode;
import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.optimization.CostModel;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ChecklistItem;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ChecklistProduct;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ImportReferenceRequest;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ReferencePriceResponse;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ReferenceRow;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ShelfPriceEntry;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ShelfPriceResult;
import ma.kouzina.api.recipe.RecipeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin price collection: a checklist of what still needs a price, verified shelf-price entry, and import of
 * published wholesale bulletins as reference bands.
 *
 * <p>Wholesale bands live in {@code reference_prices} and are never written to {@code product_prices}: they cannot
 * be used to cost a plan. A shelf price below the wholesale floor, or above 3x the wholesale ceiling, is saved but
 * returned with a warning so the admin can double-check it.</p>
 */
@Service
@Transactional(readOnly = true)
public class PriceCollectionService {

    static final String SOURCE_ADMIN = "ADMIN";
    private static final BigDecimal KG = BigDecimal.valueOf(1000);

    private final ReferencePriceRepository references;
    private final ProductPriceRepository prices;
    private final ProductRepository products;
    private final StoreRepository stores;
    private final IngredientRepository ingredients;
    private final RecipeRepository recipes;
    private final Clock clock;

    public PriceCollectionService(ReferencePriceRepository references, ProductPriceRepository prices,
            ProductRepository products, StoreRepository stores, IngredientRepository ingredients,
            RecipeRepository recipes, Clock clock) {
        this.references = references;
        this.prices = prices;
        this.products = products;
        this.stores = stores;
        this.ingredients = ingredients;
        this.recipes = recipes;
        this.clock = clock;
    }

    // --- wholesale bulletin --------------------------------------------------------------------------------------

    @Transactional
    public List<ReferencePriceResponse> importReference(Long adminId, ImportReferenceRequest request) {
        List<ApiErrorDetail> errors = new ArrayList<>();
        Map<String, Ingredient> resolved = new LinkedHashMap<>();
        for (int i = 0; i < request.rows().size(); i++) {
            ReferenceRow row = request.rows().get(i);
            String field = "rows[" + i + "]";
            Ingredient ingredient = ingredients.findByCode(row.ingredientCode().trim()).orElse(null);
            if (ingredient == null) {
                errors.add(new ApiErrorDetail(field, "Ingredient inconnu : " + row.ingredientCode()));
            } else if (!"G".equals(ingredient.getBaseUnit())) {
                errors.add(new ApiErrorDetail(field, row.ingredientCode() + " ne se vend pas au poids (prix au kg impossible)."));
            } else if (resolved.containsKey(ingredient.getCode())) {
                errors.add(new ApiErrorDetail(field, "Ligne en double : " + row.ingredientCode()));
            } else {
                resolved.put(ingredient.getCode(), ingredient);
            }
            if (row.maxCentimes() < row.minCentimes()) {
                errors.add(new ApiErrorDetail(field, "Le maximum est inferieur au minimum."));
            }
        }
        if (!errors.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST,
                    "Bulletin rejete : aucune ligne n'a ete importee.", errors);
        }

        String market = request.market().trim();
        List<ReferencePriceResponse> out = new ArrayList<>();
        for (ReferenceRow row : request.rows()) {
            Ingredient ingredient = resolved.get(row.ingredientCode().trim());
            ReferencePrice ref = references
                    .findByIngredient_IdAndMarketAndWeekOf(ingredient.getId(), market, request.weekOf())
                    .orElseGet(ReferencePrice::new);
            ref.setIngredient(ingredient);
            ref.setMarket(market);
            ref.setWeekOf(request.weekOf());
            ref.setMinCentimes(row.minCentimes());
            ref.setMaxCentimes(row.maxCentimes());
            ref.setSourceName(request.sourceName().trim());
            ref.setSourceUrl(request.sourceUrl() == null || request.sourceUrl().isBlank() ? null : request.sourceUrl().trim());
            ref.setCreatedBy(adminId);
            out.add(toResponse(references.save(ref)));
        }
        return out;
    }

    public List<ReferencePriceResponse> latestReferences() {
        return latestReferenceByIngredient().values().stream().map(this::toResponse)
                .sorted(Comparator.comparing(ReferencePriceResponse::ingredientCode))
                .toList();
    }

    // --- shelf prices ----------------------------------------------------------------------------------------------

    @Transactional
    public List<ShelfPriceResult> recordShelfPrices(Long adminId, List<ShelfPriceEntry> entries) {
        LocalDate today = LocalDate.now(clock);
        List<ApiErrorDetail> errors = new ArrayList<>();
        List<Store> entryStores = new ArrayList<>();
        List<Ingredient> entryIngredients = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            ShelfPriceEntry entry = entries.get(i);
            String field = "entries[" + i + "]";
            Store store = stores.findById(entry.storeId()).orElse(null);
            Ingredient ingredient = ingredients.findById(entry.ingredientId()).orElse(null);
            if (store == null) {
                errors.add(new ApiErrorDetail(field, "Magasin introuvable."));
            }
            if (ingredient == null) {
                errors.add(new ApiErrorDetail(field, "Ingredient introuvable."));
            }
            if (entry.observedOn() != null && entry.observedOn().isAfter(today)) {
                errors.add(new ApiErrorDetail(field, "La date de releve ne peut pas etre dans le futur."));
            }
            entryStores.add(store);
            entryIngredients.add(ingredient);
        }
        if (!errors.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST,
                    "Releve rejete : aucun prix n'a ete enregistre.", errors);
        }

        Map<Long, ReferencePrice> refs = latestReferenceByIngredient();
        List<ShelfPriceResult> results = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            ShelfPriceEntry entry = entries.get(i);
            Store store = entryStores.get(i);
            Ingredient ingredient = entryIngredients.get(i);
            LocalDate observedOn = entry.observedOn() == null ? today : entry.observedOn();

            Product product = products.findByIngredient_IdAndStore_IdAndActiveTrue(ingredient.getId(), store.getId())
                    .stream()
                    .filter(p -> p.getPackSize().compareTo(entry.packSize()) == 0)
                    .findFirst()
                    .orElse(null);
            boolean created = product == null;
            if (created) {
                product = new Product();
                product.setIngredient(ingredient);
                product.setStore(store);
                product.setName(entry.productName() == null || entry.productName().isBlank()
                        ? IngredientNames.of(ingredient, "fr") + " " + entry.packSize().stripTrailingZeros().toPlainString()
                                + " " + ingredient.getBaseUnit()
                        : entry.productName().trim());
                product.setPackSize(entry.packSize());
                product.setPackUnit(ingredient.getBaseUnit());
                product.setLoose(false);
                product.setActive(true);
                product = products.save(product);
            }

            ProductPrice price = prices.findByProduct_IdAndStore_IdAndObservedOnAndSourceAndSubmittedBy(
                    product.getId(), store.getId(), observedOn, SOURCE_ADMIN, adminId).orElseGet(ProductPrice::new);
            price.setProduct(product);
            price.setStore(store);
            price.setPriceCentimes(entry.priceCentimes());
            price.setCurrency("MAD");
            price.setObservedOn(observedOn);
            price.setSource(SOURCE_ADMIN);
            price.setVerification("VERIFIED");
            price.setStatus("APPROVED");
            price.setSubmittedBy(adminId);
            price.setNote(entry.note());
            prices.save(price);

            results.add(new ShelfPriceResult(product.getId(), product.getName(), store.getName(),
                    Money.of(entry.priceCentimes()), observedOn, created,
                    plausibilityWarning(ingredient, entry.packSize(), entry.priceCentimes(), refs.get(ingredient.getId()))));
        }
        return results;
    }

    /** Null when plausible or when there is nothing to compare with (no band, or not sold by weight). */
    static String plausibilityWarning(Ingredient ingredient, BigDecimal packSize, long priceCentimes,
            ReferencePrice ref) {
        if (ref == null || !"G".equals(ingredient.getBaseUnit())) {
            return null;
        }
        long perKg = BigDecimal.valueOf(priceCentimes).multiply(KG)
                .divide(packSize, 0, RoundingMode.HALF_UP).longValueExact();
        if (perKg < ref.getMinCentimes()) {
            return "Prix au kg (" + Money.of(perKg).display() + ") inferieur au prix de gros minimum ("
                    + Money.of(ref.getMinCentimes()).display() + ", " + ref.getMarket() + ", " + ref.getWeekOf() + ").";
        }
        if (perKg > ref.getMaxCentimes() * 3) {
            return "Prix au kg (" + Money.of(perKg).display() + ") superieur a 3 fois le prix de gros maximum ("
                    + Money.of(ref.getMaxCentimes()).display() + ", " + ref.getMarket() + ", " + ref.getWeekOf() + ").";
        }
        return null;
    }

    // --- checklist -------------------------------------------------------------------------------------------------

    /** Every ingredient used by a public recipe, unpriced first, then by how many recipes need it. */
    public List<ChecklistItem> checklist(String locale) {
        LocalDate today = LocalDate.now(clock);
        Map<Long, Long> recipeCounts = new HashMap<>();
        for (Object[] row : recipes.countPublicRecipesByIngredient()) {
            recipeCounts.put((Long) row[0], (Long) row[1]);
        }

        Map<Long, ProductPrice> latestByProduct = new HashMap<>();
        for (ProductPrice price : prices.findApprovedAsOf(today)) {
            latestByProduct.putIfAbsent(price.getProduct().getId(), price);
        }
        Map<Long, List<Product>> productsByIngredient = new HashMap<>();
        for (Product product : products.findAll()) {
            if (product.isActive()) {
                productsByIngredient.computeIfAbsent(product.getIngredient().getId(), k -> new ArrayList<>()).add(product);
            }
        }
        Map<Long, ReferencePrice> refs = latestReferenceByIngredient();

        List<ChecklistItem> items = new ArrayList<>();
        for (Ingredient ingredient : ingredients.findAllById(recipeCounts.keySet())) {
            List<ChecklistProduct> rows = new ArrayList<>();
            boolean priced = false;
            for (Product product : productsByIngredient.getOrDefault(ingredient.getId(), List.of())) {
                ProductPrice latest = latestByProduct.get(product.getId());
                priced |= latest != null;
                rows.add(new ChecklistProduct(product.getId(), product.getName(), product.getPackSize(),
                        product.getStore() == null ? null : product.getStore().getId(),
                        product.getStore() == null ? null : product.getStore().getName(),
                        latest == null ? null : Money.of(latest.getPriceCentimes(), latest.getCurrency()),
                        latest == null ? null : latest.getObservedOn(),
                        latest != null && latest.getObservedOn().isBefore(today.minusDays(CostModel.MAX_PRICE_AGE_DAYS))));
            }
            rows.sort(Comparator.comparing(ChecklistProduct::storeName, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(ChecklistProduct::packSize));
            ReferencePrice ref = refs.get(ingredient.getId());
            items.add(new ChecklistItem(ingredient.getId(), ingredient.getCode(), IngredientNames.of(ingredient, locale),
                    ingredient.getBaseUnit(), recipeCounts.get(ingredient.getId()).intValue(), priced,
                    ref == null ? null : toResponse(ref), rows));
        }
        items.sort(Comparator.comparing(ChecklistItem::priced)
                .thenComparing(ChecklistItem::recipeCount, Comparator.reverseOrder())
                .thenComparing(ChecklistItem::code));
        return items;
    }

    private Map<Long, ReferencePrice> latestReferenceByIngredient() {
        Map<Long, ReferencePrice> latest = new HashMap<>();
        for (ReferencePrice ref : references.findAllByOrderByWeekOfDescIdDesc()) {
            latest.putIfAbsent(ref.getIngredient().getId(), ref);
        }
        return latest;
    }

    private ReferencePriceResponse toResponse(ReferencePrice ref) {
        return new ReferencePriceResponse(ref.getIngredient().getId(), ref.getIngredient().getCode(), ref.getMarket(),
                ref.getWeekOf(), Money.of(ref.getMinCentimes()), Money.of(ref.getMaxCentimes()),
                ref.getSourceName(), ref.getSourceUrl());
    }
}
