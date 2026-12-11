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
 * plan total, the meal costs and the list total are always computed together (docs/DATABASE.md Â§7 rule 5).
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
        boolean student = "STUDENT".equalsIgnoreCase(request.planningMode());

        LocalDate start = request.startsOn() != null ? request.startsOn() : LocalDate.now(clock);
        LocalDate end = request.endsOn() != null ? request.endsOn() : (student ? start.plusDays(2) : start.plusDays(6));
        if (end.isBefore(start)) {
            throw badRequest("La date de fin doit etre posterieure a la date de debut.");
        }
        long days = end.toEpochDay() - start.toEpochDay() + 1;
        if (student && (days < 1 || days > 3)) {
            throw badRequest("Le mode etudiant permet 1, 2 ou 3 jours.");
        }
        if (days > MAX_PLAN_DAYS) {
            throw badRequest("Un plan couvre au maximum " + MAX_PLAN_DAYS + " jours.");
        }
        List<String> slots = normalizeSlots(request.slots() == null ? DEFAULT_SLOTS : request.slots());
        if (slots.isEmpty()) {
            throw badRequest("Selectionnez au moins un type de repas.");
        }

        UserPreference pref = preferences.findByUser_Id(household.getOwner().getId()).orElse(null);
        int defaultCook = student ? 35 : 45;
        int maxCook = request.maxCookMinutes() != null ? request.maxCookMinutes()
                : pref != null ? pref.getMaxCookMinutes() : defaultCook;
        if (student) {
            maxCook = Math.min(maxCook, 45); // keep recipes simple/quick for students
        }
        int servings = request.servings() != null ? request.servings()
                : Math.max(1, members.findByHousehold_IdOrderByCreatedAtAsc(householdId).size());

        Budget active = budgets.findByHousehold_IdAndActiveTrue(householdId).orElse(null);
        Long budget = request.budgetCentimes() != null ? request.budgetCentimes()
                : (student ? 10000L : (active != null ? active.getAmountCentimes() : null));
        if (budget == null) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.UNPROCESSABLE_ENTITY,
                    "Aucun budget actif : creez un budget ou indiquez un montant.");
        }
        BigDecimal reserve = request.reservePercent() != null ? request.reservePercent()
                : (student ? BigDecimal.ZERO : (active != null ? active.getReservePercent() : BigDecimal.valueOf(8)));

        MealPlan plan = new MealPlan();
        plan.setHousehold(household);
        plan.setBudgetId(request.budgetCentimes() == null && !student && active != null ? active.getId() : null);
        plan.setName(request.name() == null || request.name().isBlank()
                ? (student ? "Plan Ã©tudiant du " + start : "Plan du " + start) : request.name().trim());
        plan.setStartsOn(start);
        plan.setEndsOn(end);
        plan.setSource("DETERMINISTIC");
        plan.setPlanningMode(student ? "STUDENT" : "STANDARD");
        // Deterministic for the same request; regenerate() randomizes seed for variety.
        long seed = java.util.Objects.hash(householdId, start, end, slots, maxCook, servings,
                budget != null ? budget : 0L, 31, plan.getPlanningMode());
        plan.setSeed(seed == 0 ? 1L : seed);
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
        if (student) {
            annotateStudentBudget(plan);
        }
        applyRestaurantPlaceholders(plan, request);
        if (request.restaurantMealsPerWeek() != null && request.restaurantMealsPerWeek() > 0) {
            recalcTotals(plan);
        }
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
        if(plan.getMeals().stream().anyMatch(Meal::isDiningOut)) {
            var locked=homeAssignments(plan).stream().filter(MealAssignment::locked).toList();
            plan.setSeed(java.util.concurrent.ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
            applyHomeRecipes(plan,run(plan,engine->engine.generate(locked)));
            return toResponse(plan);
        }
        List<MealAssignment> locked = assignments(plan).stream().filter(MealAssignment::locked).toList();
        // New seed so regeneration produces a different (but valid) plan.
        plan.setSeed(java.util.concurrent.ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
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
        if(plan.getMeals().stream().anyMatch(Meal::isDiningOut)) {
            if(sortedMeals(plan).get(index).isDiningOut()) throw ApiException.conflict("Choose a restaurant or restore this home meal first.");
            var homes=sortedMeals(plan).stream().filter(m->!m.isDiningOut()).toList();
            int homeIndex=homes.indexOf(sortedMeals(plan).get(index));
            var currentHomes=homeAssignments(plan);
            applyHomeRecipes(plan,run(plan,engine->recipeId==null?engine.replaceBest(currentHomes,homeIndex):engine.replaceWith(currentHomes,homeIndex,recipeId)));
            return toResponse(plan);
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
        recalcTotals(plan);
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
                plan.getMaxCookMinutes(), diet, excluded, pantryQty, plan.getSeed(), plan.isSingleStore(),
                "STUDENT".equalsIgnoreCase(plan.getPlanningMode()));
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
                    message += " Recette la plus proche : Â« " + ex.closestRecipe() + " Â» â€” il suffit d'ajouter le prix de : "
                            + String.join(", ", ex.closestRecipeMissing()) + ".";
                }
            }
            throw new ApiException(ErrorCode.NO_ELIGIBLE_RECIPES, HttpStatus.UNPROCESSABLE_ENTITY, message);
        } catch (IneligibleRecipeException ex) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
        }
    }

    /** Pantry quantities in base units; expired items and unit mismatches are ignored and reported (Â§8). */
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

    private void applyRestaurantPlaceholders(MealPlan plan, GeneratePlanRequest request) {
        int n = request.restaurantMealsPerWeek() == null ? 0 : Math.max(0, request.restaurantMealsPerWeek());
        if (n <= 0 || plan.getMeals().isEmpty()) return;
        java.util.Set<String> preferredDays = request.restaurantPreferredDays() == null ? java.util.Set.of()
                : request.restaurantPreferredDays().stream().filter(x -> x != null && !x.isBlank()).map(String::toUpperCase).collect(java.util.stream.Collectors.toSet());
        java.util.Set<String> preferredSlots = request.restaurantPreferredSlots() == null ? java.util.Set.of()
                : request.restaurantPreferredSlots().stream().filter(x -> x != null && !x.isBlank()).map(String::toUpperCase).collect(java.util.stream.Collectors.toSet());
        java.util.List<Meal> candidates = new java.util.ArrayList<>(plan.getMeals().stream()
                .filter(m -> !m.isLocked() && !"DINING_OUT".equals(m.getMealType()))
                .toList());
        // prioritize preferred day/slot matches
        candidates.sort((a,b) -> Integer.compare(scoreDiningCandidate(b, preferredDays, preferredSlots), scoreDiningCandidate(a, preferredDays, preferredSlots)));
        int picked = 0;
        for (Meal m : candidates) {
            if (picked >= n) break;
            // keep as pending selection (no fabricated restaurant)
            m.setMealType("DINING_OUT");
            m.setDiningOutCostCentimes(0L);
            m.setEstimatedCostCentimes(0L);
            m.setRestaurantName(null);
            m.setRestaurantSource("PENDING_SELECTION");
            m.setRestaurantExternalId(null);
            m.setRestaurantCuisine(null);
            m.setRestaurantAddress(null);
            m.setRestaurantLat(null);
            m.setRestaurantLon(null);
            m.setRestaurantUrl(null);
            // keep recipe for undo? no recipe was "chosen" as restaurant; but keep original as fallback? better keep null
            m.setRecipe(null);
            picked++;
        }
        if (picked < n) {
            // not enough slots; leave as-is (no fake slots)
            plan.setWarnings(appendWarning(plan.getWarnings(), "DINING_OUT_SLOTS_PARTIAL:" + picked + "/" + n));
        }
    }

    private int scoreDiningCandidate(Meal m, java.util.Set<String> preferredDays, java.util.Set<String> preferredSlots) {
        int score = 0;
        if (!preferredDays.isEmpty()) {
            String day = m.getMealDate().getDayOfWeek().name();
            if (preferredDays.contains(day)) score += 2;
        }
        if (!preferredSlots.isEmpty() && preferredSlots.contains(m.getSlot())) score += 1;
        return score;
    }

    private String appendWarning(String existing, String add) {
        if (add == null || add.isBlank()) return existing;
        if (existing == null || existing.isBlank()) return add;
        if (existing.contains(add)) return existing;
        return existing + ";" + add;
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
                .map(m -> {
                    PlanResponse.RecipeRef recipeRef = m.getRecipe() == null ? null
                            : new PlanResponse.RecipeRef(m.getRecipe().getId(), m.getRecipe().getName(),
                                    m.getRecipe().getTotalMinutes(), m.getRecipe().getImageUrl());
                    PlanResponse.DiningOutRef diningOut = m.isDiningOut()
                            ? new PlanResponse.DiningOutRef(m.getRestaurantExternalId(), m.getRestaurantName(),
                                    m.getRestaurantCuisine(), m.getRestaurantAddress(), m.getRestaurantLat(),
                                    m.getRestaurantLon(), m.getRestaurantUrl(), m.getRestaurantSource(),
                                    Money.of(m.getDiningOutCostCentimes() == null ? 0 : m.getDiningOutCostCentimes(), currency))
                            : null;
                    return new PlanResponse.MealResponse(
                            m.getId(), m.getMealDate(), m.getSlot(), recipeRef,
                            m.getServings(), Money.of(m.getEstimatedCostCentimes(), currency), m.isLocked(),
                            m.getMealType(), diningOut);
                })
                .toList();
        String storeName = plan.getStoreId() == null ? null
                : stores.findById(plan.getStoreId()).map(Store::getName).orElse(null);
        return new PlanResponse(plan.getId(), plan.getHousehold().getId(), plan.getName(), plan.getStartsOn(),
                plan.getEndsOn(), plan.getStatus(), plan.getSource(), plan.getFeasibility(), plan.getSeed(),
                plan.getSlotList(), plan.getMaxCookMinutes(), plan.isSingleStore(), plan.getPlanningMode(),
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

    @Transactional
    public PlanResponse setDiningOut(Long planId, Long mealId, Long userId, ma.kouzina.api.plan.dto.DiningOutRequest request) {
        MealPlan plan = requirePlan(planId, userId);
        Meal meal = sortedMeals(plan).get(indexOf(plan, mealId));
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw badRequest("Restaurant name is required.");
        }
        long cost = request.estimatedCostCentimes() == null ? meal.getEstimatedCostCentimes() : request.estimatedCostCentimes();
        if (cost < 0) throw badRequest("Estimated cost must be positive.");
        meal.setMealType("DINING_OUT");
        meal.setDiningOutCostCentimes(cost);
        meal.setEstimatedCostCentimes(cost);
        meal.setRestaurantExternalId(request.externalId());
        meal.setRestaurantSource(request.source() == null ? "OSM" : request.source());
        meal.setRestaurantName(request.name().trim());
        meal.setRestaurantCuisine(request.cuisine());
        meal.setRestaurantAddress(request.address());
        meal.setRestaurantLat(request.lat());
        meal.setRestaurantLon(request.lon());
        meal.setRestaurantUrl(request.url());
        recalcTotals(plan);
        return toResponse(plan);
    }

    @Transactional
    public PlanResponse clearDiningOut(Long planId, Long mealId, Long userId) {
        MealPlan plan = requirePlan(planId, userId);
        Meal meal = sortedMeals(plan).get(indexOf(plan, mealId));
        if (!meal.isDiningOut()) {
            return toResponse(plan);
        }
        if (meal.getRecipe() == null) {
            // The slot was reserved as "dining out, restaurant not chosen yet": undo returns it to that pending state
            // instead of producing a recipe-less RECIPE meal.
            meal.setMealType("DINING_OUT");
            meal.setDiningOutCostCentimes(0L);
            meal.setEstimatedCostCentimes(0L);
            meal.setRestaurantSource("PENDING_SELECTION");
        } else {
            meal.setMealType("RECIPE");
            meal.setDiningOutCostCentimes(null);
            meal.setRestaurantSource(null);
        }
        meal.setRestaurantExternalId(null);
        meal.setRestaurantName(null);
        meal.setRestaurantCuisine(null);
        meal.setRestaurantAddress(null);
        meal.setRestaurantLat(null);
        meal.setRestaurantLon(null);
        meal.setRestaurantUrl(null);
        recalcTotals(plan);
        return toResponse(plan);
    }

    private List<MealAssignment> homeAssignments(MealPlan plan) {
        return sortedMeals(plan).stream().filter(m->!m.isDiningOut() && m.getRecipe()!=null)
                .map(m->new MealAssignment(m.getMealDate(),m.getSlot(),m.getRecipe().getId(),m.getServings(),m.isLocked())).toList();
    }
    private void applyHomeRecipes(MealPlan plan,PlanResult result) {
        for(Meal meal:plan.getMeals()) if(!meal.isDiningOut()) result.meals().stream()
                .filter(a->a.date().equals(meal.getMealDate()) && a.slot().equals(meal.getSlot())).findFirst()
                .ifPresent(a->meal.setRecipe(recipes.getReferenceById(a.recipeId())));
        recalcTotals(plan);
    }
    private void checkCombinedBudget(MealPlan plan) {
        long available=plan.getBudgetCentimes()-plan.getReserveCentimes();
        if(plan.getEstimatedTotalCentimes()>available) {
            plan.setFeasibility("INFEASIBLE");
            try { plan.setShortfall(json.writeValueAsString(new ma.kouzina.api.optimization.EngineModels.Shortfall(
                    plan.getEstimatedTotalCentimes()-available,plan.getEstimatedTotalCentimes(),available,List.of()))); }
            catch(JsonProcessingException e){throw new IllegalStateException(e);}
        }
    }

    private void recalcTotals(MealPlan plan) {
        List<Meal> all = sortedMeals(plan);
        List<Meal> recipeMeals = all.stream()
                .filter(m -> !m.isDiningOut() && m.getRecipe() != null)
                .toList();
        List<MealAssignment> recipeAssignments = recipeMeals.stream()
                .map(m -> new MealAssignment(m.getMealDate(), m.getSlot(), m.getRecipe().getId(), m.getServings(), m.isLocked()))
                .toList();
        long diningOutTotal = all.stream().filter(Meal::isDiningOut)
                .mapToLong(m -> m.getDiningOutCostCentimes() == null ? 0 : m.getDiningOutCostCentimes()).sum();
        if (recipeAssignments.isEmpty()) {
            plan.setEstimatedTotalCentimes(diningOutTotal);
            plan.setFeasibility("FEASIBLE");
            plan.setWarnings("[]");
            plan.setSubstitutions("[]");
            plan.setShortfall(null);
            plan.setWasteCentimes(0);
            plan.setWastePercent(0);
            shopping.clearForPlan(plan.getId(), plan.getHousehold().getId());
            checkCombinedBudget(plan);
            return;
        }
        PlanResult result = run(plan, engine -> engine.evaluate(recipeAssignments));
        for (int i = 0; i < recipeMeals.size(); i++) {
            recipeMeals.get(i).setEstimatedCostCentimes(result.mealCostsCentimes().get(i));
        }
        plan.setEstimatedTotalCentimes(result.estimatedTotalCentimes() + diningOutTotal);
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
        shopping.syncFromPlan(plan.getId(), plan.getHousehold().getId(), result);
        checkCombinedBudget(plan);
    }

    private void annotateStudentBudget(MealPlan plan) {
        if (!"INFEASIBLE".equals(plan.getFeasibility())) {
            return;
        }
        try {
            List<PlanResponse.PlanWarning> warnings = new ArrayList<>(json.readValue(plan.getWarnings(), WARNINGS));
            boolean exists = warnings.stream().anyMatch(w -> "STUDENT_BUDGET_INSUFFICIENT".equals(w.code()));
            if (!exists) {
                long gap = Math.max(0, plan.getEstimatedTotalCentimes() - (plan.getBudgetCentimes() - plan.getReserveCentimes()));
                String msg = "Budget Ã©tudiant insuffisant pour ce plan (dÃ©passement estimÃ© "
                        + Money.of(gap).display() + "). Le total n'a pas Ã©tÃ© augmentÃ©: rÃ©duisez la durÃ©e, le nombre de personnes, "
                        + "ou choisissez un budget total plus Ã©levÃ© (ex. 150 MAD). Des alternatives moins chÃ¨res sont proposÃ©es dans le dÃ©tail du plan.";
                warnings.add(new PlanResponse.PlanWarning("STUDENT_BUDGET_INSUFFICIENT", msg));
                plan.setWarnings(json.writeValueAsString(warnings));
                plans.save(plan);
            }
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiException badRequest(String message) {
        return new ApiException(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, message);
    }
}
