package ma.kouzina.api.recipe;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import ma.kouzina.api.catalog.Ingredient;
import ma.kouzina.api.catalog.IngredientRepository;
import ma.kouzina.api.catalog.SeasonalAvailability;
import ma.kouzina.api.catalog.SeasonalAvailabilityRepository;
import ma.kouzina.api.optimization.EngineModels.Catalog;
import ma.kouzina.api.optimization.EngineModels.PriceOption;
import ma.kouzina.api.optimization.EngineModels.RecipeCandidate;
import ma.kouzina.api.pricing.ProductPrice;
import ma.kouzina.api.pricing.ProductPriceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the engine's read-only catalog snapshot: public recipes, and the latest APPROVED price per product as of a
 * date (docs/DATABASE.md §7 rule 3). Nothing here invents a price: an ingredient without approved observations
 * simply has no purchase option.
 */
@Service
@Transactional(readOnly = true)
public class PlanningCatalogService {

    private final RecipeRepository recipes;
    private final ProductPriceRepository prices;
    private final IngredientRepository ingredients;
    private final SeasonalAvailabilityRepository seasonality;

    public PlanningCatalogService(RecipeRepository recipes, ProductPriceRepository prices,
            IngredientRepository ingredients, SeasonalAvailabilityRepository seasonality) {
        this.recipes = recipes;
        this.prices = prices;
        this.ingredients = ingredients;
        this.seasonality = seasonality;
    }

    public Catalog load(LocalDate asOf) {
        Map<Long, RecipeCandidate> candidates = new LinkedHashMap<>();
        for (Recipe recipe : recipes.findByIsPublicTrueOrderByIdAsc()) {
            candidates.put(recipe.getId(), toCandidate(recipe));
        }
        Map<Long, String> codes = new TreeMap<>();
        for (Ingredient ingredient : ingredients.findAll()) {
            codes.put(ingredient.getId(), ingredient.getCode());
        }
        Map<Long, Map<Integer, String>> seasonal = new TreeMap<>();
        for (SeasonalAvailability entry : seasonality.findAll()) {
            seasonal.computeIfAbsent(entry.getIngredientId(), k -> new TreeMap<>())
                    .put(entry.getMonth().intValue(), entry.getLevel());
        }
        return new Catalog(candidates, priceOptions(asOf), codes, seasonal);
    }

    public Map<Long, List<PriceOption>> priceOptions(LocalDate asOf) {
        Map<Long, List<PriceOption>> byIngredient = new TreeMap<>();
        Set<Long> seenProducts = new HashSet<>();
        for (ProductPrice price : prices.findApprovedAsOf(asOf)) {
            Long productId = price.getProduct().getId();
            if (!seenProducts.add(productId)) {
                continue; // an older observation of a product we already priced
            }
            Long ingredientId = price.getProduct().getIngredient().getId();
            byIngredient.computeIfAbsent(ingredientId, k -> new ArrayList<>()).add(new PriceOption(
                    productId, ingredientId,
                    price.getProduct().getStore() == null ? null : price.getProduct().getStore().getId(),
                    price.getProduct().getPackSize(), price.getPriceCentimes(), price.getObservedOn()));
        }
        return byIngredient;
    }

    static RecipeCandidate toCandidate(Recipe recipe) {
        Map<Long, BigDecimal> perServing = new TreeMap<>();
        for (RecipeIngredient ri : recipe.getIngredients()) {
            if (!ri.isOptional()) {
                perServing.merge(ri.getIngredient().getId(), ri.getQuantity(), BigDecimal::add);
            }
        }
        return new RecipeCandidate(
                recipe.getId(),
                recipe.getName(),
                recipe.getTotalMinutes(),
                Set.copyOf(recipe.getSlots()),
                Set.copyOf(recipe.getDietaryTags()),
                perServing);
    }
}
