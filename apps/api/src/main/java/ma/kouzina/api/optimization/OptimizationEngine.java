package ma.kouzina.api.optimization;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.optimization.CostModel.Costing;
import ma.kouzina.api.optimization.CostModel.Totals;
import ma.kouzina.api.optimization.EngineModels.Catalog;
import ma.kouzina.api.optimization.EngineModels.Feasibility;
import ma.kouzina.api.optimization.EngineModels.IneligibleRecipeException;
import ma.kouzina.api.optimization.EngineModels.MealAssignment;
import ma.kouzina.api.optimization.EngineModels.NoCandidatesException;
import ma.kouzina.api.optimization.EngineModels.PlanRequest;
import ma.kouzina.api.optimization.EngineModels.PlanResult;
import ma.kouzina.api.optimization.EngineModels.ProteinGroup;
import ma.kouzina.api.optimization.EngineModels.RecipeCandidate;
import ma.kouzina.api.optimization.EngineModels.Shortfall;
import ma.kouzina.api.optimization.EngineModels.ShortfallOption;
import ma.kouzina.api.optimization.EngineModels.Substitution;
import ma.kouzina.api.optimization.EngineModels.Warning;

/**
 * Deterministic planner (docs/BUDGET-ENGINE.md §6).
 *
 * <ol>
 *   <li>Candidates: hard filters (slot, cook time, diet, exclusions, priceability). Never relaxed.</li>
 *   <li>Seed plan: greedy, each slot takes the recipe with the lowest marginal basket cost; seasonal ingredients and
 *       lower waste break ties.</li>
 *   <li>Local search: best strictly-improving single swap until none is left (bounded).</li>
 *   <li>Substitutions: when still over budget, curated same-unit swaps with a strictly lower basket cost are applied,
 *       at most {@value #MAX_SUBSTITUTIONS_PER_MEAL} per meal and {@value #MAX_SUBSTITUTIONS} per plan.</li>
 *   <li>Report: explicit shortfall with concrete options (raise budget, remove meals, swap ingredients).</li>
 * </ol>
 *
 * <p>No randomness: identical inputs give identical output. Ties break deterministically. The {@code seed} is recorded
 * so a future stochastic planner can replay a plan; the current planner is seed-independent by design.</p>
 */
public final class OptimizationEngine {

    public static final int MAX_ITER = 200;
    public static final int MAX_SUBSTITUTIONS_PER_MEAL = 3;
    public static final int MAX_SUBSTITUTIONS = 12;

    private static final int SEASON_ABUNDANT = 2;
    private static final int SEASON_AVAILABLE = 1;

    private final Catalog catalog;
    private final PlanRequest request;
    private final List<Warning> contextWarnings;
    private final CostModel costModel;
    private final Map<String, List<RecipeCandidate>> candidatesBySlot = new LinkedHashMap<>();
    private final Set<Long> missingPriceIngredients = new TreeSet<>();
    /** Per slot: missing-price ingredients of the otherwise-eligible recipe that is closest to being usable. */
    private final Map<String, RecipeCandidate> closestUnpriced = new HashMap<>();
    private final Map<String, Set<Long>> closestMissing = new HashMap<>();
    private final Map<String, Set<Long>> missingBySlot = new HashMap<>();
    private final Map<String, Long> ingredientIdByCode = new HashMap<>();
    private final Map<Long, Integer> seasonalByRecipe = new HashMap<>();
    /** Catalog text features are immutable for this solve; avoid regex/string work in every trial score. */
    private record RecipeTraits(String name,String base,String breakfast) { }
    private final Map<Long,RecipeTraits> traitsByRecipe=new HashMap<>();
    private final int month;
    private final int varietyCap;
    private final long available;
    /** False for synthetic catalogs without protein data: protein rules are then skipped, not guessed. */
    private final boolean nutritionKnown;
    private final boolean studentMode;
    private final int repeatPenalty;
    private final int similarPenalty;

    public OptimizationEngine(Catalog catalog, PlanRequest request, List<Warning> contextWarnings) {
        this.catalog = catalog;
        this.request = request;
        this.contextWarnings = contextWarnings == null ? List.of() : List.copyOf(contextWarnings);
        this.costModel = new CostModel(catalog, request.pantry(), request.start());
        this.month = request.start().getMonthValue();
        // Target unique recipes across the plan. Repeats are allowed only as last resort (penalized, not hard-blocked).
        this.varietyCap = 1;
        this.studentMode = request.studentMode();
        this.repeatPenalty = studentMode ? 120 : P_REPEAT;
        this.similarPenalty = studentMode ? 20 : P_SIMILAR_RECIPE;
        long reserve = BigDecimal.valueOf(request.budgetCentimes())
                .multiply(request.reservePercent() == null ? BigDecimal.ZERO : request.reservePercent())
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.CEILING)
                .longValueExact();
        this.available = request.budgetCentimes() - reserve;
        this.nutritionKnown = catalog.recipes().values().stream()
                .anyMatch(r -> r.proteinGroup() != ProteinGroup.NONE);
        catalog.ingredientCodes().forEach((id, code) -> ingredientIdByCode.put(code, id));
        for (RecipeCandidate recipe : catalog.recipes().values()) {
            String normalized=normalizeName(recipe.slug().isBlank()?recipe.name():recipe.slug());
            traitsByRecipe.put(recipe.id(),new RecipeTraits(normalized,baseDish(normalized),breakfastType(recipe)));
            int score = 0;
            for (long ingredientId : recipe.perServing().keySet()) {
                String level = catalog.seasonalityLevel(ingredientId, month);
                if ("ABUNDANT".equals(level)) {
                    score += SEASON_ABUNDANT;
                } else if ("AVAILABLE".equals(level)) {
                    score += SEASON_AVAILABLE;
                }
            }
            seasonalByRecipe.put(recipe.id(), score);
        }
        for (String slot : request.slots()) {
            candidatesBySlot.put(slot, selectCandidates(slot));
        }
    }

    /** Builds a full plan. {@code locked} meals are kept as-is (I7); every other slot is (re)computed. */
    public PlanResult generate(List<MealAssignment> locked) {
        Map<String, MealAssignment> lockedByKey = new HashMap<>();
        for (MealAssignment meal : locked == null ? List.<MealAssignment>of() : locked) {
            lockedByKey.put(key(meal.date(), meal.slot()), meal);
        }
        for (String slot : request.slots()) {
            if (candidatesBySlot.get(slot).isEmpty()) {
                RecipeCandidate closest = closestUnpriced.get(slot);
                throw new NoCandidatesException(slot,
                        codes(missingBySlot.getOrDefault(slot, Set.of())),
                        closest == null ? null : closest.name(),
                        closest == null ? List.of() : codes(closestMissing.get(slot)));
            }
        }

        List<MealAssignment> meals = new ArrayList<>();
        Map<Long, BigDecimal> aggregate = new TreeMap<>();
        int seasonal = 0;
        for (LocalDate day = request.start(); !day.isAfter(request.end()); day = day.plusDays(1)) {
            for (String slot : request.slots()) {
                MealAssignment fixed = lockedByKey.get(key(day, slot));
                if (fixed != null) {
                    meals.add(fixed);
                    RecipeCandidate recipe = catalog.recipes().get(fixed.recipeId());
                    if (recipe != null) {
                        aggregate = costModel.add(aggregate, recipe, fixed.servings());
                        seasonal += seasonal(recipe.id());
                    }
                    continue;
                }

                RecipeCandidate best = null;
                Score bestScore = null;
                int bestSeasonal = 0;
                for (RecipeCandidate candidate : candidatesBySlot.get(slot)) {
                    Map<Long, BigDecimal> trial = costModel.add(aggregate, candidate, request.servings());
                    Totals totals = costModel.totalsOf(trial);
                    int candidateSeasonal = seasonal + seasonal(candidate.id());
                    meals.add(new MealAssignment(day, slot, candidate.id(), request.servings(), false));
                    Score score = score(totals, meals, candidateSeasonal);
                    meals.remove(meals.size() - 1);
                    boolean better;
                    if (bestScore == null) {
                        better = true;
                    } else {
                        int cmp = score.compareTo(bestScore);
                        if (cmp < 0) {
                            better = true;
                        } else if (cmp == 0) {
                            if (request.seed() != 0) {
                                better = tieBreak(request.seed(), candidate.id(), day, slot, meals.size())
                                        < tieBreak(request.seed(), best.id(), day, slot, meals.size());
                            } else {
                                better = candidate.id() < best.id();
                            }
                        } else if (request.seed() != 0
                                && score.overBudget() == bestScore.overBudget()
                                && score.diversity() == bestScore.diversity()
                                && score.cost() <= bestScore.cost() + 300) {
                            // Small cost window: prefer seed-varied choice for plan variety (non-zero seed only).
                            better = tieBreak(request.seed(), candidate.id(), day, slot, meals.size())
                                    < tieBreak(request.seed(), best.id(), day, slot, meals.size());
                        } else {
                            better = false;
                        }
                    }
                    if (better) {
                        best = candidate;
                        bestScore = score;
                        bestSeasonal = candidateSeasonal;
                    }
                }
                meals.add(new MealAssignment(day, slot, best.id(), request.servings(), false));
                aggregate = costModel.add(aggregate, best, request.servings());
                seasonal = bestSeasonal;
            }
        }
        List<MealAssignment> optimized = localSearch(meals);
        if (studentMode) {
            optimized = improveDiversityWithinBudget(optimized);
        }
        return finish(optimized);
    }

    /** Recosts an existing plan without changing any meal. */
    public PlanResult evaluate(List<MealAssignment> meals) {
        return finish(meals);
    }

    /** Swaps one meal for the cheapest eligible alternative (any recipe but the current one). */
    public PlanResult replaceBest(List<MealAssignment> meals, int index) {
        MealAssignment target = meals.get(index);
        List<RecipeCandidate> pool = candidatesFor(target.slot()).stream()
                .filter(c -> c.id() != target.recipeId())
                .toList();
        if (pool.isEmpty()) {
            throw new IneligibleRecipeException("Aucune autre recette eligible pour ce repas.");
        }
        List<MealAssignment> best = null;
        Score bestScore = null;
        for (RecipeCandidate candidate : pool) {
            List<MealAssignment> trial = new ArrayList<>(meals);
            trial.set(index, target.withRecipe(candidate.id()));
            Score score = score(costModel.totalsOf(costModel.aggregate(trial)), trial, seasonalScore(trial));
            if (bestScore == null || score.compareTo(bestScore) < 0) {
                best = trial;
                bestScore = score;
            }
        }
        return finish(best);
    }

    /** Swaps one meal for a specific recipe, after checking every hard constraint. */
    public PlanResult replaceWith(List<MealAssignment> meals, int index, long recipeId) {
        MealAssignment target = meals.get(index);
        boolean eligible = candidatesFor(target.slot()).stream().anyMatch(c -> c.id() == recipeId);
        if (!eligible) {
            throw new IneligibleRecipeException(
                    "Cette recette ne respecte pas les contraintes du plan (creneau, temps, regime, prix).");
        }
        List<MealAssignment> next = new ArrayList<>(meals);
        next.set(index, target.withRecipe(recipeId));
        return finish(next);
    }

    /**
     * Student-mode pass: prefer unique recipes when they fit the same budget (budget correctness first).
     */
    private List<MealAssignment> improveDiversityWithinBudget(List<MealAssignment> start) {
        List<MealAssignment> meals = new ArrayList<>(start);
        Map<Long, BigDecimal> aggregate = costModel.aggregate(meals);
        int currentSeasonal = seasonalScore(meals);
        Score current = score(costModel.totalsOf(aggregate), meals, currentSeasonal);
        for (int iteration = 0; iteration < MAX_ITER; iteration++) {
            int bestIndex = -1;
            long bestRecipe = -1;
            Score bestScore = current;
            int bestSeasonal = currentSeasonal;
            Map<Long, BigDecimal> bestAggregate = null;
            for (int i = 0; i < meals.size(); i++) {
                MealAssignment meal = meals.get(i);
                if (meal.locked()) continue;
                RecipeCandidate currentRecipe = catalog.recipes().get(meal.recipeId());
                if (currentRecipe == null) continue;
                for (RecipeCandidate candidate : candidatesFor(meal.slot())) {
                    if (candidate.id() == meal.recipeId()) continue;
                    Map<Long, BigDecimal> trialAgg = costModel.replace(aggregate, currentRecipe, candidate, meal.servings());
                    int trialSeasonal = currentSeasonal - seasonal(currentRecipe.id()) + seasonal(candidate.id());
                    meals.set(i, meal.withRecipe(candidate.id()));
                    Score trial = score(costModel.totalsOf(trialAgg), meals, trialSeasonal);
                    meals.set(i, meal);
                    // Budget correctness first: never accept a swap that worsens over-budget.
                    if (trial.overBudget() > current.overBudget()) continue;
                    // If currently within budget, do not cross over budget.
                    if (current.overBudget() == 0 && trial.overBudget() > 0) continue;
                    boolean better;
                    if (trial.diversity() != bestScore.diversity()) {
                        better = trial.diversity() < bestScore.diversity();
                    } else if (trial.overBudget() != bestScore.overBudget()) {
                        better = trial.overBudget() < bestScore.overBudget();
                    } else if (trial.cost() != bestScore.cost()) {
                        better = trial.cost() < bestScore.cost();
                    } else {
                        better = trial.waste() < bestScore.waste();
                    }
                    if (better) {
                        bestScore = trial;
                        bestSeasonal = trialSeasonal;
                        bestIndex = i;
                        bestRecipe = candidate.id();
                        bestAggregate = trialAgg;
                    }
                }
            }
            if (bestIndex < 0) break;
            meals.set(bestIndex, meals.get(bestIndex).withRecipe(bestRecipe));
            aggregate = bestAggregate;
            current = bestScore;
            currentSeasonal = bestSeasonal;
        }
        return meals;
    }

    private List<MealAssignment> localSearch(List<MealAssignment> start) {
        List<MealAssignment> meals = new ArrayList<>(start);
        Map<Long, BigDecimal> aggregate = costModel.aggregate(meals);
        int currentSeasonal = seasonalScore(meals);
        Score current = score(costModel.totalsOf(aggregate), meals, currentSeasonal);
        for (int iteration = 0; iteration < MAX_ITER; iteration++) {
            int bestIndex = -1;
            long bestRecipe = -1;
            Score bestScore = current;
            int bestSeasonal = currentSeasonal;
            Map<Long, BigDecimal> bestAggregate = null;
            for (int i = 0; i < meals.size(); i++) {
                MealAssignment meal = meals.get(i);
                if (meal.locked()) {
                    continue;
                }
                RecipeCandidate currentRecipe = catalog.recipes().get(meal.recipeId());
                if (currentRecipe == null) {
                    continue;
                }
                for (RecipeCandidate candidate : candidatesFor(meal.slot())) {
                    if (candidate.id() == meal.recipeId()) {
                        continue;
                    }
                    Map<Long, BigDecimal> trial = costModel.replace(aggregate, currentRecipe, candidate,
                            meal.servings());
                    int trialSeasonal = currentSeasonal - seasonal(currentRecipe.id()) + seasonal(candidate.id());
                    meals.set(i, meal.withRecipe(candidate.id()));
                    Score score = score(costModel.totalsOf(trial), meals, trialSeasonal);
                    meals.set(i, meal);
                    if (score.compareTo(bestScore) < 0) {
                        bestScore = score;
                        bestSeasonal = trialSeasonal;
                        bestIndex = i;
                        bestRecipe = candidate.id();
                        bestAggregate = trial;
                    }
                }
            }
            if (bestIndex < 0) {
                break;
            }
            meals.set(bestIndex, meals.get(bestIndex).withRecipe(bestRecipe));
            aggregate = bestAggregate;
            current = bestScore;
            currentSeasonal = bestSeasonal;
        }
        return meals;
    }

    private PlanResult finish(List<MealAssignment> meals) {
        long reserve = BigDecimal.valueOf(request.budgetCentimes())
                .multiply(request.reservePercent() == null ? BigDecimal.ZERO : request.reservePercent())
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.CEILING)
                .longValueExact();
        long available = request.budgetCentimes() - reserve;

        CostModel model = new CostModel(catalog, request.pantry(), request.start(), request.singleStore());
        Costing costing = model.cost(meals);
        List<Substitution> substitutions = List.of();
        if (costing.totalCentimes() > available) {
            substitutions = findSubstitutions(meals, available);
            if (!substitutions.isEmpty()) {
                model = new CostModel(catalog, request.pantry(), request.start(), request.singleStore(),
                        substitutions);
                costing = model.cost(meals);
            }
        }

        List<Warning> warnings = new ArrayList<>(contextWarnings);
        if (!costing.unpricedIngredientIds().isEmpty()) {
            warnings.add(new Warning("MISSING_PRICE",
                    "Aucun prix approuve pour : " + String.join(", ", codes(costing.unpricedIngredientIds())) + "."));
        }
        if (!costing.staleIngredientIds().isEmpty()) {
            warnings.add(new Warning("STALE_PRICE",
                    "Prix de plus de " + CostModel.MAX_PRICE_AGE_DAYS + " jours pour : "
                            + String.join(", ", codes(costing.staleIngredientIds())) + "."));
        }
        if (!missingPriceIngredients.isEmpty()) {
            warnings.add(new Warning("RECIPES_EXCLUDED_NO_PRICE",
                    "Des recettes ont ete ecartees faute de prix pour : "
                            + String.join(", ", codes(missingPriceIngredients)) + "."));
        }
        Diversity diversity = diversity(meals);
        long unique = meals.stream().map(MealAssignment::recipeId).distinct().count();
        if (unique < meals.size() || diversity.overCap() > 0 || diversity.sameDayRepeats() > 0) {
            String reason = studentMode
                    ? "Certaines recettes ont été répétées car aucune alternative éligible ne rentrait dans le budget total sans dépasser le plafond."
                    : "Certaines recettes ont été répétées faute d'alternatives éligibles.";
            warnings.add(new Warning("VARIETY_RELAXED",
                    "Variété incomplète (" + unique + "/" + meals.size() + " recettes uniques). " + reason));
        }
        if (diversity.daysWithoutProtein() > 0) {
            warnings.add(new Warning("BALANCE_LOW_PROTEIN",
                    diversity.daysWithoutProtein() + " jour(s) sans plat riche en proteines au dejeuner ou au diner."));
        }
        if (request.singleStore() && costing.storeId() == null) {
            warnings.add(new Warning("SINGLE_STORE_UNAVAILABLE",
                    "Aucun magasin ne couvre tout le panier : les prix les moins chers par article sont utilises."));
        }
        for (Substitution substitution : substitutions) {
            warnings.add(new Warning("SUBSTITUTION",
                    substitution.date() + " " + substitution.slot() + " : " + substitution.fromCode() + " -> "
                            + substitution.toCode() + " (economie "
                            + Money.of(substitution.savedCentimes()).display() + ")."));
        }

        Feasibility feasibility;
        Shortfall shortfall = null;
        if (!costing.unpricedIngredientIds().isEmpty()) {
            feasibility = Feasibility.INFEASIBLE;
        } else if (costing.totalCentimes() > available) {
            feasibility = Feasibility.INFEASIBLE;
            shortfall = shortfall(meals, costing, substitutions, available);
            warnings.add(new Warning("BUDGET_SHORTFALL",
                    "Il manque " + Money.of(costing.totalCentimes() - available).display()
                            + " (plan " + Money.of(costing.totalCentimes()).display()
                            + ", disponible " + Money.of(available).display() + ")."));
        } else {
            feasibility = warnings.isEmpty() ? Feasibility.FEASIBLE : Feasibility.FEASIBLE_WITH_WARNINGS;
        }

        int wastePercent = costing.totalCentimes() == 0 ? 0
                : BigDecimal.valueOf(costing.wasteCentimes())
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(costing.totalCentimes()), 0, RoundingMode.HALF_UP)
                        .intValueExact();

        return new PlanResult(List.copyOf(meals), costing.mealCostsCentimes(), costing.lines(),
                costing.totalCentimes(), reserve, available, feasibility, List.copyOf(warnings), request.seed(),
                costing.wasteCentimes(), wastePercent, seasonalScore(meals), costing.storeId(),
                List.copyOf(substitutions), shortfall);
    }

    // --- substitutions -------------------------------------------------------------------------------------------

    private List<Substitution> findSubstitutions(List<MealAssignment> meals, long available) {
        List<Substitution> applied = new ArrayList<>();
        for (int attempt = 0; attempt < MAX_SUBSTITUTIONS; attempt++) {
            CostModel model = new CostModel(catalog, request.pantry(), request.start(), request.singleStore(), applied);
            if (model.cost(meals).totalCentimes() <= available) {
                break;
            }
            List<Substitution> candidates = substitutionCandidates(meals, applied);
            if (candidates.isEmpty()) {
                break;
            }
            applied.add(candidates.get(0));
        }
        return List.copyOf(applied);
    }

    /** Positive-saving swaps that respect per-meal limits, sorted best first. */
    private List<Substitution> substitutionCandidates(List<MealAssignment> meals, List<Substitution> applied) {
        CostModel model = new CostModel(catalog, request.pantry(), request.start(), request.singleStore(), applied);
        long base = model.cost(meals).totalCentimes();
        List<Substitution> result = new ArrayList<>();
        for (int index = 0; index < meals.size(); index++) {
            MealAssignment meal = meals.get(index);
            if (meal.locked()) {
                continue;
            }
            long perMeal = applied.stream()
                    .filter(s -> s.date().equals(meal.date()) && s.slot().equals(meal.slot()))
                    .count();
            if (perMeal >= MAX_SUBSTITUTIONS_PER_MEAL) {
                continue;
            }
            RecipeCandidate recipe = catalog.recipes().get(meal.recipeId());
            if (recipe == null) {
                continue;
            }
            for (Map.Entry<Long, BigDecimal> entry : recipe.perServing().entrySet()) {
                long from = entry.getKey();
                if (applied.stream().anyMatch(s -> s.date().equals(meal.date()) && s.slot().equals(meal.slot())
                        && s.fromIngredientId() == from)) {
                    continue;
                }
                String fromCode = catalog.ingredientCodes().get(from);
                if (fromCode == null) {
                    continue;
                }
                for (Substitutions.Rule rule : Substitutions.forCode(fromCode)) {
                    if (!Substitutions.dietAllowed(request.requiredDietaryTags(), rule)) {
                        continue;
                    }
                    Long to = ingredientIdByCode.get(rule.toCode());
                    if (to == null || to == from || request.excludedIngredientIds().contains(to)
                            || catalog.optionsByIngredient().getOrDefault(to, List.of()).isEmpty()) {
                        continue;
                    }
                    List<Substitution> trial = new ArrayList<>(applied);
                    trial.add(new Substitution(meal.date(), meal.slot(), from, to, fromCode, rule.toCode(), 0));
                    long total = new CostModel(catalog, request.pantry(), request.start(), request.singleStore(), trial)
                            .cost(meals).totalCentimes();
                    long saved = base - total;
                    if (saved > 0) {
                        result.add(new Substitution(meal.date(), meal.slot(), from, to, fromCode, rule.toCode(), saved));
                    }
                }
            }
        }
        result.sort(Comparator.comparingLong(Substitution::savedCentimes).reversed()
                .thenComparing(Substitution::date)
                .thenComparing(s -> slotOrder(s.slot()))
                .thenComparingLong(Substitution::fromIngredientId)
                .thenComparingLong(Substitution::toIngredientId));
        return result;
    }

    // --- shortfall ------------------------------------------------------------------------------------------------

    private Shortfall shortfall(List<MealAssignment> meals, Costing costing, List<Substitution> substitutions,
            long available) {
        long gap = costing.totalCentimes() - available;
        if (gap <= 0) {
            return null;
        }
        List<ShortfallOption> options = new ArrayList<>();
        options.add(new ShortfallOption("INCREASE_BUDGET", gap, null, null, null, null, null, null,
                "Augmenter le budget de " + Money.of(gap).display() + "."));

        CostModel model = new CostModel(catalog, request.pantry(), request.start(), request.singleStore(),
                substitutions);
        Map<String, Long> savingsBySlot = new TreeMap<>();
        Map<String, Integer> countsBySlot = new TreeMap<>();
        Set<String> lockedSlots = new TreeSet<>();
        for (int index = 0; index < meals.size(); index++) {
            MealAssignment meal = meals.get(index);
            if (meal.locked()) {
                lockedSlots.add(meal.slot());
                continue;
            }
            List<MealAssignment> trial = new ArrayList<>(meals);
            trial.remove(index);
            long saves = costing.totalCentimes() - model.cost(trial).totalCentimes();
            if (saves > 0) {
                savingsBySlot.merge(meal.slot(), saves, Long::sum);
                countsBySlot.merge(meal.slot(), 1, Integer::sum);
            }
        }
        List<ShortfallOption> removals = new ArrayList<>();
        for (Map.Entry<String, Long> entry : savingsBySlot.entrySet()) {
            int count = countsBySlot.getOrDefault(entry.getKey(), 0);
            long average = entry.getValue() / count;
            if (average <= 0) {
                continue;
            }
            long need = Math.min(count, (gap + average - 1) / average);
            long saves = average * need;
            removals.add(new ShortfallOption("REMOVE_MEALS", saves, entry.getKey(), (int) need, null, null, null,
                    null, "Retirer " + need + " " + slotLabel(entry.getKey()) + " (environ "
                            + Money.of(saves).display() + ")."));
        }
        removals.sort(Comparator.comparingLong(ShortfallOption::savesCentimes).reversed()
                .thenComparing(option -> slotOrder(option.slot())));
        options.addAll(removals);

        List<Substitution> swaps = substitutionCandidates(meals, substitutions);
        for (Substitution swap : swaps.stream().limit(3).toList()) {
            options.add(new ShortfallOption("SUBSTITUTE", swap.savedCentimes(), swap.slot(), 1,
                    swap.fromIngredientId(), swap.toIngredientId(), swap.fromCode(), swap.toCode(),
                    "Remplacer " + swap.fromCode() + " par " + swap.toCode() + " (economie "
                            + Money.of(swap.savedCentimes()).display() + ")."));
        }
        return new Shortfall(gap, costing.totalCentimes(), available,
                List.copyOf(options.stream().limit(6).toList()));
    }

    // --- candidates -----------------------------------------------------------------------------------------------

    private List<RecipeCandidate> candidatesFor(String slot) {
        return candidatesBySlot.computeIfAbsent(slot, this::selectCandidates);
    }

    private List<RecipeCandidate> selectCandidates(String slot) {
        List<RecipeCandidate> result = new ArrayList<>();
        catalog.recipes().values().stream()
                .sorted((a, b) -> Long.compare(a.id(), b.id()))
                .forEach(recipe -> {
                    if (!recipe.slots().contains(slot)
                            || recipe.totalMinutes() > request.maxCookMinutes()
                            || !recipe.dietaryTags().containsAll(request.requiredDietaryTags())
                            || recipe.perServing().keySet().stream().anyMatch(request.excludedIngredientIds()::contains)) {
                        return;
                    }
                    List<Long> unpriceable = recipe.perServing().keySet().stream()
                            .filter(id -> catalog.optionsByIngredient().getOrDefault(id, List.of()).isEmpty())
                            .toList();
                    if (!unpriceable.isEmpty()) {
                        missingPriceIngredients.addAll(unpriceable);
                        missingBySlot.computeIfAbsent(slot, s -> new TreeSet<>()).addAll(unpriceable);
                        Set<Long> current = closestMissing.get(slot);
                        if (current == null || unpriceable.size() < current.size()) {
                            closestUnpriced.put(slot, recipe);
                            closestMissing.put(slot, new TreeSet<>(unpriceable));
                        }
                        return;
                    }
                    result.add(recipe);
                });
        return result;
    }

    // --- objective: budget, then variety and balance, then cost ----------------------------------------------------

    /**
     * Lexicographic plan quality, lower is better: amount over budget first (a plan must fit), then the variety and
     * balance penalty, then cost, waste and seasonality as before. Cost therefore only decides between plans that are
     * equally varied; the budget is never traded for variety.
     */
    record Score(long overBudget, int diversity, long cost, long waste, int seasonal) implements Comparable<Score> {

        @Override
        public int compareTo(Score other) {
            int c = Long.compare(overBudget, other.overBudget);
            if (c == 0) {
                c = Integer.compare(diversity, other.diversity);
            }
            if (c == 0) {
                c = Long.compare(cost, other.cost);
            }
            if (c == 0) {
                c = Long.compare(waste, other.waste);
            }
            if (c == 0) {
                c = Integer.compare(other.seasonal, seasonal);
            }
            return c;
        }
    }

    record Diversity(int penalty, int overCap, int sameDayRepeats, int daysWithoutProtein) {
    }

    // Penalty points. Repeating a dish within a day is worst, then repeating at all in the week.
    static final int P_SAME_DAY = 100;
    static final int P_REPEAT = 40;        // any repeat beyond the first use (weekly uniqueness target)
    static final int P_OVER_CAP = 20;      // extra when beyond hard cap (inventory pressure)
    static final int P_NO_PROTEIN_DAY = 5;
    static final int P_CONSECUTIVE = 6;    // same recipe in same slot on consecutive days
    static final int P_SAME_PROTEIN_DAY = 3;
    static final int P_PROTEIN_OVERUSE = 2;
    static final int P_LOW_VEGETABLE_DAY = 2;
    static final int P_SIMILAR_RECIPE = 4; // near-duplicate dish (name/ingredients)
    static final int P_SAME_CUISINE_STREAK = 1; // mild: avoid long same-cuisine lunch/dinner streaks
    static final int P_BREAKFAST_REPEAT_TYPE = 3;
    /** A day's lunch + dinner should bring at least this many grams of vegetables per person. */
    static final int MIN_DAILY_VEGETABLE_GRAMS = 150;
    /** No protein group should fill more than this share of lunches and dinners. */
    static final double MAX_PROTEIN_SHARE = 0.35;

    private Score score(Totals totals, List<MealAssignment> meals, int seasonal) {
        return new Score(Math.max(0, totals.totalCentimes() - available), diversity(meals).penalty(),
                totals.totalCentimes(), totals.wasteCentimes(), seasonal);
    }

    /** Works on partial plans too, so the greedy step can use it. */
    Diversity diversity(List<MealAssignment> meals) {
        int penalty = 0;
        int overCap = 0;
        int sameDay = 0;
        Map<Long, Integer> uses = new HashMap<>();
        Map<String, Long> byDaySlot = new HashMap<>();
        Map<LocalDate, List<MealAssignment>> byDay = new TreeMap<>();
        for (MealAssignment meal : meals) {
            int count = uses.merge(meal.recipeId(), 1, Integer::sum);
            if (count > varietyCap) {
                overCap++;
            }
            if (count > 1) {
                penalty += repeatPenalty; // any repeat is bad; unique target
                if (studentMode) {
                    penalty += (count - 1) * 30; // escalating penalty for repeated reuse in short student plans
                }
            }
            byDaySlot.put(key(meal.date(), meal.slot()), meal.recipeId());
            byDay.computeIfAbsent(meal.date(), d -> new ArrayList<>()).add(meal);
        }
        penalty += overCap * P_OVER_CAP;

        for (MealAssignment meal : meals) {
            Long yesterday = byDaySlot.get(key(meal.date().minusDays(1), meal.slot()));
            if (yesterday != null && yesterday == meal.recipeId()) {
                penalty += P_CONSECUTIVE;
            }
        }

        int daysWithoutProtein = 0;
        Map<ProteinGroup, Integer> mainProteins = new HashMap<>();
        int mainMeals = 0;
        for (List<MealAssignment> day : byDay.values()) {
            // same recipe twice in the same day (different slots)
            for (int a = 0; a < day.size(); a++) {
                for (int b = a + 1; b < day.size(); b++) {
                    if (day.get(a).recipeId() == day.get(b).recipeId()) {
                        sameDay++;
                    }
                }
            }

            // similar/near-duplicate dishes on the same day (e.g. same base dish name/ingredients)
            for (int a = 0; a < day.size(); a++) {
                RecipeCandidate ra = catalog.recipes().get(day.get(a).recipeId());
                if (ra == null) continue;
                for (int b = a + 1; b < day.size(); b++) {
                    RecipeCandidate rb = catalog.recipes().get(day.get(b).recipeId());
                    if (rb == null) continue;
                    if (similarRecipes(ra, rb)) {
                        penalty += similarPenalty;
                    }
                }
            }

            List<RecipeCandidate> mains = day.stream()
                    .filter(m -> "LUNCH".equals(m.slot()) || "DINNER".equals(m.slot()))
                    .map(m -> catalog.recipes().get(m.recipeId()))
                    .filter(Objects::nonNull)
                    .toList();
            if (!nutritionKnown || mains.isEmpty()) {
                continue;
            }
            mainMeals += mains.size();
            boolean anyProtein = false;
            int vegetables = 0;
            Set<ProteinGroup> seenToday = new java.util.HashSet<>();
            for (RecipeCandidate recipe : mains) {
                vegetables += recipe.vegetableGrams();
                if (recipe.proteinGroup() != ProteinGroup.NONE) {
                    anyProtein = true;
                    mainProteins.merge(recipe.proteinGroup(), 1, Integer::sum);
                    if (!seenToday.add(recipe.proteinGroup())) {
                        penalty += P_SAME_PROTEIN_DAY;
                    }
                }
            }
            if (!anyProtein) {
                daysWithoutProtein++;
                penalty += P_NO_PROTEIN_DAY;
            }
            if (vegetables < MIN_DAILY_VEGETABLE_GRAMS) {
                penalty += P_LOW_VEGETABLE_DAY;
            }
        }
        penalty += sameDay * P_SAME_DAY;
        if (mainMeals > 0) {
            int limit = (int) Math.ceil(mainMeals * MAX_PROTEIN_SHARE);
            for (int count : mainProteins.values()) {
                penalty += Math.max(0, count - limit) * P_PROTEIN_OVERUSE;
            }
        }

        // Breakfast type diversity: avoid repeating same breakfast "type" too much.
        penalty += breakfastTypePenalty(meals);
        // Mild cuisine diversity for main meals (avoid long monotone streaks).
        penalty += cuisinePenalty(meals);

        return new Diversity(penalty, overCap, sameDay, daysWithoutProtein);
    }

    // --- diversity helpers ---------------------------------------------------------------------------------------

    private boolean similarRecipes(RecipeCandidate a, RecipeCandidate b) {
        if (a.id() == b.id()) return true;
        RecipeTraits ta=traitsByRecipe.get(a.id()),tb=traitsByRecipe.get(b.id());
        String sa = ta.name();
        String sb = tb.name();
        if (!sa.isBlank() && sa.equals(sb)) return true;
        // same base dish name (e.g. "tajine-poulet-..." variants) - conservative
        String ba = ta.base();
        String bb = tb.base();
        if (!ba.isBlank() && ba.equals(bb) && a.proteinGroup() == b.proteinGroup()) return true;
        // ingredient overlap (Jaccard) for very similar dishes
        Set<Long> ia = a.perServing().keySet();
        Set<Long> ib = b.perServing().keySet();
        if (ia.isEmpty() || ib.isEmpty()) return false;
        int inter = 0;
        for (Long x : ia) if (ib.contains(x)) inter++;
        double union = ia.size() + ib.size() - inter;
        double jaccard = union == 0 ? 0 : inter / union;
        return jaccard >= 0.85 && a.proteinGroup() == b.proteinGroup();
    }

    private static String normalizeName(String s) {
        return s == null ? "" : s.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static String baseDish(String normalized) {
        // keep first two tokens as a coarse family (e.g. "tajine poulet", "couscous poulet")
        if (normalized.isBlank()) return "";
        String[] parts = normalized.split("\\s+");
        if (parts.length == 0) return "";
        if (parts.length == 1) return parts[0];
        return parts[0] + " " + parts[1];
    }

    private int breakfastTypePenalty(List<MealAssignment> meals) {
        int penalty = 0;
        Map<String, Integer> typeUses = new HashMap<>();
        for (MealAssignment meal : meals) {
            if (!"BREAKFAST".equals(meal.slot())) continue;
            RecipeCandidate r = catalog.recipes().get(meal.recipeId());
            if (r == null) continue;
            String type = traitsByRecipe.get(r.id()).breakfast();
            int count = typeUses.merge(type, 1, Integer::sum);
            if (count > 2) {
                penalty += P_BREAKFAST_REPEAT_TYPE * (count - 2);
            }
        }
        return penalty;
    }

    private static String breakfastType(RecipeCandidate r) {
        String s = (r.slug() + " " + r.name()).toLowerCase(java.util.Locale.ROOT);
        if (s.contains("egg") || s.contains("oeuf") || s.contains("omelet") || s.contains("shak")) return "eggs";
        if (s.contains("msemen") || s.contains("baghrir") || s.contains("harcha") || s.contains("meloui") || s.contains("rghaif") || s.contains("pancake") || s.contains("crepe")) return "pancake";
        if (s.contains("yaourt") || s.contains("yogurt") || s.contains("fruit") || s.contains("smoothie")) return "dairy-fruit";
        if (s.contains("soupe") || s.contains("harira") || s.contains("bissara") || s.contains("porridge") || s.contains("assida") || s.contains("hssoua") || s.contains("oat")) return "porridge-soup";
        if (s.contains("sandwich") || s.contains("toast") || s.contains("tartine") || s.contains("khobz") || s.contains("batbout")) return "bread";
        if (r.proteinGroup() == EngineModels.ProteinGroup.EGG) return "eggs";
        if (r.proteinGroup() == EngineModels.ProteinGroup.DAIRY) return "dairy-fruit";
        return "other";
    }

    private int cuisinePenalty(List<MealAssignment> meals) {
        int penalty = 0;
        // penalize long same-cuisine streaks for lunch/dinner sequence
        String last = null;
        int streak = 0;
        for (MealAssignment meal : meals) {
            if (!("LUNCH".equals(meal.slot()) || "DINNER".equals(meal.slot()))) continue;
            RecipeCandidate r = catalog.recipes().get(meal.recipeId());
            if (r == null) continue;
            String c = r.cuisine() == null ? "UNKNOWN" : r.cuisine();
            if (c.equals(last)) {
                streak++;
                if (streak >= 3) penalty += P_SAME_CUISINE_STREAK; // mild
            } else {
                last = c;
                streak = 1;
            }
        }
        return penalty;
    }

    // --- helpers --------------------------------------------------------------------------------------------------

    private int seasonal(long recipeId) {
        return seasonalByRecipe.getOrDefault(recipeId, 0);
    }

    private int seasonalScore(List<MealAssignment> meals) {
        int score = 0;
        for (MealAssignment meal : meals) {
            score += seasonal(meal.recipeId());
        }
        return score;
    }

    private static int usage(List<MealAssignment> meals, long recipeId) {
        int count = 0;
        for (MealAssignment meal : meals) {
            if (meal.recipeId() == recipeId) {
                count++;
            }
        }
        return count;
    }

    private List<String> codes(Set<Long> ingredientIds) {
        return ingredientIds.stream()
                .map(id -> Objects.requireNonNullElse(catalog.ingredientCodes().get(id), "#" + id))
                .sorted()
                .toList();
    }

    private static int slotOrder(String slot) {
        return switch (slot) {
            case "BREAKFAST" -> 0;
            case "LUNCH" -> 1;
            case "DINNER" -> 2;
            case "SNACK" -> 3;
            default -> 4;
        };
    }

    private static String slotLabel(String slot) {
        return switch (slot) {
            case "BREAKFAST" -> "petits-dejeuners";
            case "LUNCH" -> "dejeuners";
            case "DINNER" -> "diners";
            case "SNACK" -> "gouters";
            default -> slot.toLowerCase(java.util.Locale.ROOT) + "(s)";
        };
    }

    private static long tieBreak(long seed, long recipeId, LocalDate day, String slot, int position) {
        // Deterministic per-seed tie breaker: same seed => same plan, different seed => different tie choices.
        long x = seed ^ (recipeId * 0x9E3779B97F4A7C15L) ^ ((long) position * 0xBF58476D1CE4E5B9L);
        x ^= (long) day.toEpochDay() * 0x94D049BB133111EBL;
        x ^= (long) slot.hashCode() * 0xD6E8FEB86659FD93L;
        x ^= (x >>> 33);
        x *= 0xff51afd7ed558ccdL;
        x ^= (x >>> 33);
        x *= 0xc4ceb9fe1a85ec53L;
        x ^= (x >>> 33);
        return x;
    }

    private static String key(LocalDate date, String slot) {
        return date + "|" + slot;
    }
}
