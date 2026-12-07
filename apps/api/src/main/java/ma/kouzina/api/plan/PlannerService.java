package ma.kouzina.api.plan;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.kouzina.api.budget.Budget;
import ma.kouzina.api.budget.BudgetRepository;
import ma.kouzina.api.catalog.Store;
import ma.kouzina.api.catalog.StoreRepository;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.error.ErrorCode;
import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.household.Household;
import ma.kouzina.api.household.HouseholdMemberRepository;
import ma.kouzina.api.household.HouseholdService;
import ma.kouzina.api.optimization.EngineModels.Catalog;
import ma.kouzina.api.optimization.EngineModels.IneligibleRecipeException;
import ma.kouzina.api.optimization.EngineModels.MealAssignment;
import ma.kouzina.api.optimization.EngineModels.NoCandidatesException;
import ma.kouzina.api.optimization.EngineModels.PlanRequest;
import ma.kouzina.api.optimization.EngineModels.PlanResult;
import ma.kouzina.api.optimization.EngineModels.Shortfall;
import ma.kouzina.api.optimization.EngineModels.Substitution;
import ma.kouzina.api.optimization.EngineModels.Warning;
import ma.kouzina.api.optimization.OptimizationEngine;
import ma.kouzina.api.pantry.PantryItem;
import ma.kouzina.api.pantry.PantryItemRepository;
import ma.kouzina.api.plan.dto.GeneratePlanRequest;
import ma.kouzina.api.plan.dto.PlanResponse;
import ma.kouzina.api.plan.dto.PlanSummaryResponse;
import ma.kouzina.api.recipe.PlanningCatalogService;
import ma.kouzina.api.recipe.RecipeRepository;
import ma.kouzina.api.shopping.ShoppingListService;
import ma.kouzina.api.user.UserExcludedIngredient;
import ma.kouzina.api.user.UserExcludedIngredientRepository;
import ma.kouzina.api.user.UserPreference;
import ma.kouzina.api.user.UserPreferenceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Plan lifecycle. Every mutation re-runs the engine and rewrites the shopping list in the same transaction, so the
 * plan total, the meal costs and the list total are always computed together (docs/DATABASE.md §7 rule 5).
 *
 * <p>Diet tags, exclusions and pantry are read from the household owner at each run, so editing a plan always
 * honours the current constraints.</p>
 */
@Service
@Transactional(readOnly = true)
public class PlannerService {

    static final List<String> ALL_SLOTS = List.of("BREAKFAST", "LUNCH", "DINNER", "SNACK");
    private static final List<String> DEFAULT_SLOTS = List.of("BREAKFAST", "LUNCH", "DINNER");
    private static final int MAX_PLAN_DAYS = 31;
    private static final TypeReference<List<PlanResponse.PlanWarning>> WARNINGS = new TypeReference<>() {
    };
    private static final TypeReference<List<Substitution>> SUBSTITUTIONS = new TypeReference<>() {
    };
    private static final TypeReference<Shortfall> SHORTFALL = new TypeReference<>() {
    };

    private final MealPlanRepository plans;
    private final HouseholdService households;
    private final HouseholdMemberRepository members;
    private final BudgetRepository budgets;
    private final UserPreferenceRepository preferences;
    private final UserExcludedIngredientRepository exclusions;
    private final PantryItemRepository pantry;
    private final PlanningCatalogService catalogService;
    private final RecipeRepository recipes;
    private final ShoppingListService shopping;
    private final StoreRepository stores;
    private final ObjectMapper json;
    private final Clock clock;

    public PlannerService(MealPlanRepository plans, HouseholdService households, HouseholdMemberRepository members,
            BudgetRepository budgets, UserPreferenceRepository preferences,
            UserExcludedIngredientRepository exclusions, PantryItemRepository pantry,
            PlanningCatalogService catalogService, RecipeRepository recipes, ShoppingListService shopping,
            StoreRepository stores, ObjectMapper json, Clock clock) {
        this.plans = plans;
        this.households = households;
        this.members = members;
        this.budgets = budgets;
        this.preferences = preferences;
        this.exclusions = exclusions;
        this.pantry = pantry;
        this.catalogService = catalogService;
        this.recipes = recipes;
        this.shopping = shopping;
        this.stores = stores;
        this.json = json;
        this.clock = clock;
    }

    @Transactional
    public PlanResponse generate(Long householdId, Long userId, GeneratePlanRequest request) {
        Household household = households.requireMembership(householdId, userId);

        LocalDate start = request.startsOn() != null ? request.startsOn() : LocalDate.now(clock);
        LocalDate end = request.endsOn() != null ? request.endsOn() : start.plusDays(6);
        if (end.isBefore(start)) {
            throw badRequest("La date de fin doit etre posterieure a la date de debut.");
        }
        if (end.toEpochDay() - start.toEpochDay() + 1 > MAX_PLAN_DAYS) {
            throw badRequest("Un plan couvre au maximum " + MAX_PLAN_DAYS + " jours.");
        }
        List<String> slots = normalizeSlots(request.slots() == null ? DEFAULT_SLOTS : request.slots());

        UserPreference pref = preferences.findByUser_Id(household.getOwner().getId()).orElse(null);
        int maxCook = request.maxCookMinutes() != null ? request.maxCookMinutes()
                : pref != null ? pref.getMaxCookMinutes() : 45;
        int servings = request.servings() != null ? request.servings()
                : Math.max(1, members.findByHousehold_IdOrderByCreatedAtAsc(householdId).size());

        Budget active = budgets.findByHousehold_IdAndActiveTrue(householdId).orElse(null);
        Long budget = request.budgetCentimes() != null ? request.budgetCentimes()
                : active != null ? active.getAmountCentimes() : null;
        if (budget == null) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.UNPROCESSABLE_ENTITY,
                    "Aucun budget actif : creez un budget ou indiquez un montant.");
        }
        BigDecimal reserve = request.reservePercent() != null ? request.reservePercent()
                : active != null ? active.getReservePercent() : BigDecimal.valueOf(8);

        MealPlan plan = new MealPlan();
        plan.setHousehold(household);
        plan.setBudgetId(request.budgetCentimes() == null && active != null ? active.getId() : null);
        plan.setName(request.name() == null || request.name().isBlank()
                ? "Plan du " + start : request.name().trim());
        plan.setStartsOn(start);
        plan.setEndsOn(end);
        plan.setSource("DETERMINISTIC");
        plan.setSeed(0L);
        plan.setBudgetCentimes(budget);
        plan.setCurrency(household.getCurrency());
        plan.setReservePercent(reserve);
        plan.setSlots(String.join(",", slots));
        plan.setMaxCookMinutes(maxCook);
        plan.setServings(servings);
        plan.setSingleStore(Boolean.TRUE.equals(request.singleStore()));

        PlanResult result = run(plan, engine -> engine.generate(List.of()));
        for (MealAssignment assignment : result.meals()) {
            Meal meal = new Meal();
            meal.setPlan(plan);
            meal.setMealDate(assignment.date());
            meal.setSlot(assignment.slot());
            meal.setServings(assignment.servings());
            meal.setPosition(slots.indexOf(assignment.slot()));
            plan.getMeals().add(meal);
        }
        apply(plan, result);
        return toResponse(plan);
    }

    public List<PlanSummaryResponse> list(Long householdId, Long userId) {
        households.requireMembership(householdId, userId);
        return plans.findByHousehold_IdOrderByStartsOnDescIdDesc(householdId).stream()
                .map(p -> new PlanSummaryResponse(p.getId(), p.getName(), p.getStartsOn(), p.getEndsOn(),
                        p.getStatus(), p.getFeasibility(), Money.of(p.getBudgetCentimes(), p.getCurrency()),
                        Money.of(p.getEstimatedTotalCentimes(), p.getCurrency()), p.getMeals().size()))
                .toList();
    }

    public PlanResponse get(Long planId, Long userId) {
        return toResponse(requirePlan(planId, userId));
    }

    @Transactional
    public PlanResponse activate(Long planId, Long userId) {
        MealPlan plan = requirePlan(planId, userId);
        plans.findByHousehold_IdAndStatus(plan.getHousehold().getId(), "ACTIVE")
                .filter(other -> !other.getId().equals(plan.getId()))
                .ifPresent(other -> {
                    other.setStatus("ARCHIVED");
                    plans.saveAndFlush(other);
                });
        plan.setStatus("ACTIVE");
        return toResponse(plans.save(plan));
    }

    /** Rebuilds every unlocked meal; locked meals are passed through untouched (I7). */
    @Transactional
    public PlanResponse regenerate(Long planId, Long userId) {
        MealPlan plan = requirePlan(planId, userId);
        List<MealAssignment> locked = assignments(plan).stream().filter(MealAssignment::locked).toList();
        apply(plan, run(plan, engine -> engine.generate(locked)));
        return toResponse(plan);
    }

    @Transactional
    public PlanResponse replaceMeal(Long planId, Long mealId, Long userId, Long recipeId) {
        MealPlan plan = requirePlan(planId, userId);
        int index = indexOf(plan, mealId);
        if (sortedMeals(plan).get(index).isLocked()) {
            throw ApiException.conflict("Ce repas est verrouille : deverrouillez-le avant de le remplacer.");
        }
        List<MealAssignment> current = assignments(plan);
        PlanResult result = run(plan, engine -> recipeId == null
                ? engine.replaceBest(current, index)
                : engine.replaceWith(current, index, recipeId));
        apply(plan, result);
        return toResponse(plan);
    }

    @Transactional
    public PlanResponse lockMeal(Long planId, Long mealId, Long userId, boolean locked) {
        MealPlan plan = requirePlan(planId, userId);
        sortedMeals(plan).get(indexOf(plan, mealId)).setLocked(locked);
        return toResponse(plans.save(plan));
    }

    @Transactional
    public PlanResponse updateServings(Long planId, Long mealId, Long userId, int servings) {
        MealPlan plan = requirePlan(planId, userId);
        sortedMeals(plan).get(indexOf(plan, mealId)).setServings(servings);
        apply(plan, run(plan, engine -> engine.evaluate(assignments(plan))));
        return toResponse(plan);
    }

    public MealPlan requirePlan(Long planId, Long userId) {
        MealPlan plan = plans.findById(planId).orElseThrow(() -> ApiException.notFound("Plan introuvable."));
        households.requireMembership(plan.getHousehold().getId(), userId);
        return plan;
    }

    // --- engine wiring -------------------------------------------------------------------------------------------

    private interface EngineCall {
        PlanResult apply(OptimizationEngine engine);
    }

    private PlanResult run(MealPlan plan, EngineCall call) {
        Household household = plan.getHousehold();
        Long ownerId = household.getOwner().getId();
        UserPreference pref = preferences.findByUser_Id(ownerId).orElse(null);
        Set<String> diet = pref == null ? Set.of() : new TreeSet<>(pref.getDietaryPreferences());
        Set<Long> excluded = new TreeSet<>();
        for (UserExcludedIngredient e : exclusions.findByUserId(ownerId)) {
            excluded.add(e.getIngredientId());
        }

        List<Warning> context = new ArrayList<>();
        Map<Long, BigDecimal> pantryQty = pantryFor(household.getId(), plan.getStartsOn(), context);

        PlanRequest request = new PlanRequest(plan.getBudgetCentimes(), plan.getReservePercent(),
                plan.getStartsOn(), plan.getEndsOn(), plan.getSlotList(), plan.getServings(),
                plan.getMaxCookMinutes(), diet, excluded, pantryQty, plan.getSeed(), plan.isSingleStore());
        Catalog catalog = catalogService.load(plan.getStartsOn());
        try {
            return call.apply(new OptimizationEngine(catalog, request, context));
        } catch (NoCandidatesException ex) {
            String message;
            if (ex.missingPriceIngredients().isEmpty()) {
                message = "Aucune recette ne respecte vos contraintes (regime, exclusions, temps de cuisson) pour le creneau "
                        + ex.slot() + ". Assouplissez une contrainte.";
            } else {
                message = "Aucune recette ne peut encore etre chiffree pour le creneau " + ex.slot()
                        + " : il manque des prix approuves.";
                if (ex.closestRecipe() != null) {
                    message += " Recette la plus proche : « " + ex.closestRecipe() + " » — il suffit d'ajouter le prix de : "
                            + String.join(", ", ex.closestRecipeMissing()) + ".";
                }
            }
            throw new ApiException(ErrorCode.NO_ELIGIBLE_RECIPES, HttpStatus.UNPROCESSABLE_ENTITY, message);
        } catch (IneligibleRecipeException ex) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
        }
    }

    /** Pantry quantities in base units; expired items and unit mismatches are ignored and reported (§8). */
    private Map<Long, BigDecimal> pantryFor(Long householdId, LocalDate asOf, List<Warning> warnings) {
        Map<Long, BigDecimal> result = new TreeMap<>();
        Set<String> expired = new LinkedHashSet<>();
        Set<String> mismatched = new LinkedHashSet<>();
        for (PantryItem item : pantry.findByHousehold_IdOrderByAddedAtAsc(householdId)) {
            String code = item.getIngredient().getCode();
            if (item.getExpiresOn() != null && item.getExpiresOn().isBefore(asOf)) {
                expired.add(code);
            } else if (!item.getIngredient().getBaseUnit().equalsIgnoreCase(item.getUnit())) {
                mismatched.add(code);
            } else {
                result.merge(item.getIngredient().getId(), item.getQuantity(), BigDecimal::add);
            }
        }
        if (!expired.isEmpty()) {
            warnings.add(new Warning("PANTRY_EXPIRED",
                    "Articles perimes ignores dans le garde-manger : " + String.join(", ", expired) + "."));
        }
        if (!mismatched.isEmpty()) {
            warnings.add(new Warning("PANTRY_UNIT_MISMATCH",
                    "Unite incompatible, articles ignores : " + String.join(", ", mismatched) + "."));
        }
        return result;
    }

    private void apply(MealPlan plan, PlanResult result) {
        List<Meal> meals = sortedMeals(plan);
        for (int i = 0; i < meals.size(); i++) {
            Meal meal = meals.get(i);
            MealAssignment assignment = result.meals().get(i);
            if (!assignment.date().equals(meal.getMealDate()) || !assignment.slot().equals(meal.getSlot())) {
                throw new IllegalStateException("Engine returned meals out of order");
            }
            meal.setRecipe(recipes.getReferenceById(assignment.recipeId()));
            meal.setEstimatedCostCentimes(result.mealCostsCentimes().get(i));
        }
        plan.setEstimatedTotalCentimes(result.estimatedTotalCentimes());
        plan.setReserveCentimes(result.reserveCentimes());
        plan.setFeasibility(result.feasibility().name());
        plan.setWasteCentimes(result.wasteCentimes());
        plan.setWastePercent(result.wastePercent());
        plan.setSeasonalScore(result.seasonalScore());
        plan.setStoreId(result.storeId());
        try {
            plan.setWarnings(json.writeValueAsString(result.warnings()));
            plan.setSubstitutions(json.writeValueAsString(result.substitutions()));
            plan.setShortfall(result.shortfall() == null ? null : json.writeValueAsString(result.shortfall()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        MealPlan saved = plans.save(plan);
        shopping.syncFromPlan(saved.getId(), saved.getHousehold().getId(), result);
    }

    private List<MealAssignment> assignments(MealPlan plan) {
        return sortedMeals(plan).stream()
                .map(m -> new MealAssignment(m.getMealDate(), m.getSlot(), m.getRecipe().getId(), m.getServings(),
                        m.isLocked()))
                .toList();
    }

    /** Meals in engine order: by day, then by the plan's slot order. */
    private List<Meal> sortedMeals(MealPlan plan) {
        List<String> slots = plan.getSlotList();
        return plan.getMeals().stream()
                .sorted(Comparator.comparing(Meal::getMealDate).thenComparing(m -> slots.indexOf(m.getSlot())))
                .toList();
    }

    private int indexOf(MealPlan plan, Long mealId) {
        List<Meal> meals = sortedMeals(plan);
        for (int i = 0; i < meals.size(); i++) {
            if (meals.get(i).getId().equals(mealId)) {
                return i;
            }
        }
        throw ApiException.notFound("Repas introuvable.");
    }

    private List<String> normalizeSlots(List<String> requested) {
        List<String> slots = new ArrayList<>();
        for (String raw : requested) {
            String slot = raw == null ? "" : raw.trim().toUpperCase();
            if (!ALL_SLOTS.contains(slot)) {
                throw badRequest("Creneau inconnu : " + raw);
            }
            if (!slots.contains(slot)) {
                slots.add(slot);
            }
        }
        slots.sort(Comparator.comparingInt(ALL_SLOTS::indexOf));
        return slots;
    }

    private PlanResponse toResponse(MealPlan plan) {
        String currency = plan.getCurrency();
        long available = plan.getBudgetCentimes() - plan.getReserveCentimes();
        List<PlanResponse.PlanWarning> warnings;
        List<Substitution> substitutions;
        Shortfall shortfall;
        try {
            warnings = json.readValue(plan.getWarnings(), WARNINGS);
            substitutions = json.readValue(
                    plan.getSubstitutions() == null ? "[]" : plan.getSubstitutions(), SUBSTITUTIONS);
            shortfall = plan.getShortfall() == null ? null : json.readValue(plan.getShortfall(), SHORTFALL);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        List<PlanResponse.MealResponse> meals = sortedMeals(plan).stream()
                .map(m -> new PlanResponse.MealResponse(
                        m.getId(), m.getMealDate(), m.getSlot(),
                        new PlanResponse.RecipeRef(m.getRecipe().getId(), m.getRecipe().getName(),
                                m.getRecipe().getTotalMinutes(), m.getRecipe().getImageUrl()),
                        m.getServings(), Money.of(m.getEstimatedCostCentimes(), currency), m.isLocked()))
                .toList();
        String storeName = plan.getStoreId() == null ? null
                : stores.findById(plan.getStoreId()).map(Store::getName).orElse(null);
        return new PlanResponse(plan.getId(), plan.getHousehold().getId(), plan.getName(), plan.getStartsOn(),
                plan.getEndsOn(), plan.getStatus(), plan.getSource(), plan.getFeasibility(), plan.getSeed(),
                plan.getSlotList(), plan.getMaxCookMinutes(), plan.isSingleStore(),
                Money.of(plan.getBudgetCentimes(), currency),
                Money.of(plan.getReserveCentimes(), currency),
                Money.of(available, currency),
                Money.of(plan.getEstimatedTotalCentimes(), currency),
                Money.of(available - plan.getEstimatedTotalCentimes(), currency),
                Money.of(plan.getWasteCentimes(), currency), plan.getWastePercent(), plan.getSeasonalScore(),
                plan.getStoreId(), storeName, warnings, substitutionResponses(substitutions, currency),
                shortfallResponse(shortfall, currency), meals);
    }

    private static List<PlanResponse.SubstitutionResponse> substitutionResponses(List<Substitution> substitutions,
            String currency) {
        return substitutions.stream()
                .map(s -> new PlanResponse.SubstitutionResponse(s.date(), s.slot(), s.fromIngredientId(),
                        s.fromCode(), s.toIngredientId(), s.toCode(), Money.of(s.savedCentimes(), currency)))
                .toList();
    }

    private static PlanResponse.ShortfallResponse shortfallResponse(Shortfall shortfall, String currency) {
        if (shortfall == null) {
            return null;
        }
        List<PlanResponse.ShortfallOptionResponse> options = shortfall.options().stream()
                .map(o -> new PlanResponse.ShortfallOptionResponse(o.code(), Money.of(o.savesCentimes(), currency),
                        o.slot(), o.mealCount(), o.fromIngredientId(), o.fromCode(), o.toIngredientId(), o.toCode(),
                        o.message()))
                .toList();
        return new PlanResponse.ShortfallResponse(Money.of(shortfall.gapCentimes(), currency),
                Money.of(shortfall.planCentimes(), currency),
                Money.of(shortfall.availableCentimes(), currency), options);
    }

    private static ApiException badRequest(String message) {
        return new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, message);
    }
}
