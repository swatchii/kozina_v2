package ma.kouzina.api.optimization;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.optimization.CostModel.Costing;
import ma.kouzina.api.optimization.EngineModels.Catalog;
import ma.kouzina.api.optimization.EngineModels.Feasibility;
import ma.kouzina.api.optimization.EngineModels.IneligibleRecipeException;
import ma.kouzina.api.optimization.EngineModels.MealAssignment;
import ma.kouzina.api.optimization.EngineModels.NoCandidatesException;
import ma.kouzina.api.optimization.EngineModels.PlanRequest;
import ma.kouzina.api.optimization.EngineModels.PlanResult;
import ma.kouzina.api.optimization.EngineModels.RecipeCandidate;
import ma.kouzina.api.optimization.EngineModels.Warning;

/**
 * Deterministic planner v1 (docs/BUDGET-ENGINE.md §6, steps 1-3 and 5).
 *
 * <ol>
 *   <li>Candidates: hard filters (slot, cook time, diet, exclusions, priceability). Never relaxed.</li>
 *   <li>Seed plan: greedy, each slot takes the recipe with the lowest marginal basket cost.</li>
 *   <li>Local search: best strictly-improving single swap until none is left (bounded).</li>
 *   <li>Feasibility report against {@code budget - reserve}.</li>
 * </ol>
 *
 * <p>No randomness: identical inputs give identical output. Ties break on recipe id. The {@code seed} is recorded
 * for forward compatibility (Phase 4) but v1 does not need it. Substitutions (step 4) arrive in Phase 4.</p>
 */
public final class OptimizationEngine {

    public static final int MAX_ITER = 200;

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
    private final int varietyCap;
    private boolean varietyRelaxed;

    public OptimizationEngine(Catalog catalog, PlanRequest request, List<Warning> contextWarnings) {
        this.catalog = catalog;
        this.request = request;
        this.contextWarnings = contextWarnings == null ? List.of() : List.copyOf(contextWarnings);
        this.costModel = new CostModel(catalog, request.pantry(), request.start());
        this.varietyCap = Math.max(1, (int) Math.ceil(request.durationDays() / 3.0));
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
        for (LocalDate day = request.start(); !day.isAfter(request.end()); day = day.plusDays(1)) {
            for (String slot : request.slots()) {
                MealAssignment fixed = lockedByKey.get(key(day, slot));
                if (fixed != null) {
                    meals.add(fixed);
                    continue;
                }
                long current = costModel.total(meals);
                RecipeCandidate best = null;
                long bestDelta = Long.MAX_VALUE;
                boolean bestOverCap = true;
                for (RecipeCandidate candidate : candidatesBySlot.get(slot)) {
                    boolean overCap = usage(meals, candidate.id()) >= varietyCap;
                    List<MealAssignment> trial = new ArrayList<>(meals);
                    trial.add(new MealAssignment(day, slot, candidate.id(), request.servings(), false));
                    long delta = costModel.total(trial) - current;
                    if (best == null
                            || (bestOverCap && !overCap)
                            || (bestOverCap == overCap && delta < bestDelta)) {
                        best = candidate;
                        bestDelta = delta;
                        bestOverCap = overCap;
                    }
                }
                if (bestOverCap) {
                    varietyRelaxed = true;
                }
                meals.add(new MealAssignment(day, slot, best.id(), request.servings(), false));
            }
        }
        return finish(localSearch(meals));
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
        long bestTotal = Long.MAX_VALUE;
        boolean bestOverCap = true;
        for (RecipeCandidate candidate : pool) {
            List<MealAssignment> trial = new ArrayList<>(meals);
            trial.set(index, target.withRecipe(candidate.id()));
            boolean overCap = usage(trial, candidate.id()) > varietyCap;
            long total = costModel.total(trial);
            if (best == null || (bestOverCap && !overCap) || (bestOverCap == overCap && total < bestTotal)) {
                best = trial;
                bestTotal = total;
                bestOverCap = overCap;
            }
        }
        if (bestOverCap) {
            varietyRelaxed = true;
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

    private List<MealAssignment> localSearch(List<MealAssignment> start) {
        List<MealAssignment> meals = new ArrayList<>(start);
        long current = costModel.total(meals);
        for (int iteration = 0; iteration < MAX_ITER; iteration++) {
            int bestIndex = -1;
            long bestRecipe = -1;
            long bestTotal = current;
            for (int i = 0; i < meals.size(); i++) {
                MealAssignment meal = meals.get(i);
                if (meal.locked()) {
                    continue;
                }
                for (RecipeCandidate candidate : candidatesFor(meal.slot())) {
                    if (candidate.id() == meal.recipeId()) {
                        continue;
                    }
                    List<MealAssignment> trial = new ArrayList<>(meals);
                    trial.set(i, meal.withRecipe(candidate.id()));
                    if (!varietyRelaxed && usage(trial, candidate.id()) > varietyCap) {
                        continue;
                    }
                    long total = costModel.total(trial);
                    if (total < bestTotal) {
                        bestTotal = total;
                        bestIndex = i;
                        bestRecipe = candidate.id();
                    }
                }
            }
            if (bestIndex < 0) {
                break;
            }
            meals.set(bestIndex, meals.get(bestIndex).withRecipe(bestRecipe));
            current = bestTotal;
        }
        return meals;
    }

    private PlanResult finish(List<MealAssignment> meals) {
        Costing costing = costModel.cost(meals);
        long reserve = BigDecimal.valueOf(request.budgetCentimes())
                .multiply(request.reservePercent() == null ? BigDecimal.ZERO : request.reservePercent())
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.CEILING)
                .longValueExact();
        long available = request.budgetCentimes() - reserve;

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
        if (varietyRelaxed) {
            warnings.add(new Warning("VARIETY_RELAXED",
                    "Pas assez de recettes eligibles : certaines recettes reviennent plus de "
                            + varietyCap + " fois."));
        }

        Feasibility feasibility;
        if (!costing.unpricedIngredientIds().isEmpty()) {
            feasibility = Feasibility.INFEASIBLE;
        } else if (costing.totalCentimes() > available) {
            feasibility = Feasibility.INFEASIBLE;
            warnings.add(new Warning("BUDGET_SHORTFALL",
                    "Il manque " + Money.of(costing.totalCentimes() - available).display()
                            + " (plan " + Money.of(costing.totalCentimes()).display()
                            + ", disponible " + Money.of(available).display() + ")."));
        } else {
            feasibility = warnings.isEmpty() ? Feasibility.FEASIBLE : Feasibility.FEASIBLE_WITH_WARNINGS;
        }

        return new PlanResult(List.copyOf(meals), costing.mealCostsCentimes(), costing.lines(),
                costing.totalCentimes(), reserve, available, feasibility, List.copyOf(warnings), request.seed());
    }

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

    private static String key(LocalDate date, String slot) {
        return date + "|" + slot;
    }
}
