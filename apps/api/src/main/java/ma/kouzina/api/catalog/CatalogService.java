package ma.kouzina.api.catalog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ma.kouzina.api.catalog.dto.IngredientDetailResponse;
import ma.kouzina.api.catalog.dto.IngredientSummaryResponse;
import ma.kouzina.api.catalog.dto.ProductSummaryResponse;
import ma.kouzina.api.catalog.dto.SeasonalAvailabilityResponse;
import ma.kouzina.api.catalog.dto.StoreResponse;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.common.web.PageResponse;
import ma.kouzina.api.pricing.ProductPriceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    private static final List<String> SUPPORTED_LOCALES = List.of("fr", "ar", "en");

    private final IngredientRepository ingredients;
    private final IngredientAllergenRepository allergens;
    private final SeasonalAvailabilityRepository seasonality;
    private final StoreRepository stores;
    private final ProductRepository products;
    private final ProductPriceRepository prices;

    public CatalogService(IngredientRepository ingredients,
            IngredientAllergenRepository allergens,
            SeasonalAvailabilityRepository seasonality,
            StoreRepository stores,
            ProductRepository products,
            ProductPriceRepository prices) {
        this.ingredients = ingredients;
        this.allergens = allergens;
        this.seasonality = seasonality;
        this.stores = stores;
        this.products = products;
        this.prices = prices;
    }

    public PageResponse<IngredientSummaryResponse> search(String q, String category, String locale, int page, int size) {
        String query = (q == null || q.isBlank()) ? "%" : "%" + q.trim().toLowerCase() + "%";
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size));
        Page<Ingredient> result = ingredients.search(query, category, pageable);
        List<IngredientSummaryResponse> content = new ArrayList<>();
        for (Ingredient ingredient : result.getContent()) {
            content.add(toSummary(ingredient, locale));
        }
        return new PageResponse<>(
                content, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    public IngredientDetailResponse detail(Long id, String locale) {
        Ingredient ingredient = ingredients.findById(id)
                .orElseThrow(() -> ApiException.notFound("Ingrédient introuvable."));
        List<String> allergenList = new ArrayList<>();
        allergens.findByIngredientId(id).forEach(a -> allergenList.add(a.getAllergen()));
        List<SeasonalAvailabilityResponse> seasonalityList = seasonality.findByIngredientId(id).stream()
                .map(s -> new SeasonalAvailabilityResponse(s.getMonth(), s.getLevel()))
                .toList();
        Map<String, String> translations = new HashMap<>();
        ingredient.getTranslations().forEach(t -> translations.put(t.getLocale(), t.getName()));
        String name = nameOf(ingredient, locale);
        return new IngredientDetailResponse(
                ingredient.getId(),
                ingredient.getCode(),
                ingredient.getCategory(),
                ingredient.getBaseUnit(),
                ingredient.getShelfLifeDays(),
                ingredient.getStorage(),
                ingredient.isStaple(),
                name,
                allergenList,
                seasonalityList,
                translations);
    }

    public List<StoreResponse> stores(String city, String countryCode) {
        List<Store> found;
        if (city != null && !city.isBlank()) {
            found = stores.findByCountryCodeAndCityIgnoreCase(countryCode == null ? "MA" : countryCode, city);
        } else if (countryCode != null && !countryCode.isBlank()) {
            found = stores.findByCountryCode(countryCode);
        } else {
            found = stores.findAll();
        }
        List<StoreResponse> content = new ArrayList<>();
        for (Store store : found) {
            content.add(new StoreResponse(store.getId(), store.getName(), store.getChainCode(), store.getCity(),
                    store.getCountryCode(), store.getType()));
        }
        return content;
    }

    public List<ProductSummaryResponse> products(Long ingredientId, Long storeId, String q, String locale) {
        List<Product> found;
        if (ingredientId != null) {
            found = storeId == null
                    ? products.findByIngredient_IdAndActiveTrue(ingredientId)
                    : products.findByIngredient_IdAndStore_IdAndActiveTrue(ingredientId, storeId);
        } else if (storeId != null) {
            found = products.findByStore_IdAndActiveTrue(storeId);
        } else {
            found = List.of();
        }
        if (q != null && !q.isBlank()) {
            String needle = q.trim().toLowerCase();
            List<Product> filtered = new ArrayList<>();
            for (Product product : found) {
                if (product.getName().toLowerCase().contains(needle)) {
                    filtered.add(product);
                }
            }
            found = filtered;
        }
        List<ProductSummaryResponse> content = new ArrayList<>();
        for (Product product : found) {
            content.add(toSummary(product, locale));
        }
        return content;
    }

    private IngredientSummaryResponse toSummary(Ingredient ingredient, String locale) {
        return new IngredientSummaryResponse(
                ingredient.getId(),
                ingredient.getCode(),
                ingredient.getCategory(),
                ingredient.getBaseUnit(),
                ingredient.getShelfLifeDays(),
                ingredient.getStorage(),
                ingredient.isStaple(),
                nameOf(ingredient, locale));
    }

    private ProductSummaryResponse toSummary(Product product, String locale) {
        Money latestPrice = null;
        java.time.LocalDate observedOn = null;
        String source = null;
        if (product.getStore() != null) {
            var price = prices.findTopByProduct_IdAndStore_IdAndStatusOrderByObservedOnDesc(
                    product.getId(), product.getStore().getId(), "APPROVED").orElse(null);
            if (price != null) {
                latestPrice = Money.of(price.getPriceCentimes(), price.getCurrency());
                observedOn = price.getObservedOn();
                source = price.getSource();
            }
        }
        return new ProductSummaryResponse(
                product.getId(),
                product.getIngredient().getId(),
                product.getIngredient().getCode(),
                nameOf(product.getIngredient(), locale),
                product.getName(),
                product.getBrand(),
                product.getPackSize(),
                product.getPackUnit(),
                product.isLoose(),
                latestPrice,
                observedOn,
                source);
    }

    private String nameOf(Ingredient ingredient, String locale) {
        String normalized = (locale == null || locale.isBlank()) ? "fr" : locale;
        if (!SUPPORTED_LOCALES.contains(normalized)) {
            normalized = "fr";
        }
        Map<String, String> map = new HashMap<>();
        ingredient.getTranslations().forEach(t -> map.put(t.getLocale(), t.getName()));
        return map.getOrDefault(normalized, map.getOrDefault("fr", ""));
    }
}
