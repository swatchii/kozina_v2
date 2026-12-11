package ma.kouzina.api.meal;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.household.HouseholdService;
import ma.kouzina.api.meal.MealModels.*;
import ma.kouzina.api.pantry.PantryItemRepository;
import ma.kouzina.api.recipe.PlanningCatalogService;
import ma.kouzina.api.recipe.RecipeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Transactional(readOnly=true)
public class MealDecisionService {
    private final RecipeRepository recipes;
    private final MerchantProvider merchants;
    private final HouseholdService households;
    private final PantryItemRepository pantry;
    private final Clock clock;
    private final MealDecisionEngine engine=new MealDecisionEngine();
    public MealDecisionService(RecipeRepository recipes,MerchantProvider merchants,
            HouseholdService households,PantryItemRepository pantry,Clock clock) {
        this.recipes=recipes;this.merchants=merchants;this.households=households;this.pantry=pantry;this.clock=clock;
    }
    public Result recommend(long userId,Criteria c) {
        if(!Double.isFinite(c.latitude())||!Double.isFinite(c.longitude())||!Double.isFinite(c.maxDistanceKm()))
            throw ApiException.conflict("Location must contain finite numbers.");
        Map<String,BigDecimal> owned=new TreeMap<>();
        if(c.usePantry()) {
            if(c.householdId()==null) throw ApiException.conflict("Choose a household to use its pantry.");
            households.requireMembership(c.householdId(),userId);
            for(var p:pantry.findWithIngredients(c.householdId())) {
                if((p.getExpiresOn()==null||!p.getExpiresOn().isBefore(LocalDate.now(clock)))
                        && p.getUnit().equals(p.getIngredient().getBaseUnit()))
                    owned.merge(p.getIngredient().getCode(),p.getQuantity(),BigDecimal::add);
            }
        }
        List<Meal> meals=recipes.findByIsPublicTrueOrderByIdAsc().stream()
                .filter(r->c.mealSlot()==null || r.getSlots().contains(c.mealSlot())).map(r->{
            var candidate=PlanningCatalogService.toCandidate(r);
            // Include optional ingredients conservatively for composition, exclusions and basket costing.
            List<Ingredient> ingredients=r.getIngredients().stream().map(i->new Ingredient(i.getIngredient().getId(),
                    i.getIngredient().getCode(),i.getIngredient().getBaseUnit(),i.getQuantity())).toList();
            return new Meal(r.getId(),r.getSlug(),r.getName(),r.getCuisine(),r.getTotalMinutes(),Set.copyOf(r.getDietaryTags()),
                    Set.copyOf(r.getAllergens()),candidate.proteinGroup(),candidate.vegetableGrams(),ingredients);
        }).toList();
        Market market=merchants.snapshot(meals);
        return engine.solve(c,meals,market,Map.copyOf(owned));
    }
    public Quote selection(long userId,QuoteRequest request) {
        Result result=recommend(userId,request.criteria());
        Recommendation meal=result.recommendations().stream().filter(r->r.recipeId()==request.recipeId()).findFirst()
                .orElseThrow(()->ApiException.conflict("Meal no longer meets these requirements."));
        Option option=meal.options().stream().filter(o->o.key().equals(request.optionKey()) && o.mode()!=Mode.COOK).findFirst()
                .orElseThrow(()->ApiException.conflict("Offer unavailable. Refresh the comparison."));
        return new Quote(UUID.randomUUID(),clock.instant().plusSeconds(300),request.criteria(),meal.name(),option);
    }
}
