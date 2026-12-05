# Budget optimization engine

Pure Java, no Spring, no JPA. Deterministic given `(inputs, seed)`. Unit-tested with property-based invariants.

## 1. Inputs

```java
record PlanRequest(
    long budgetCentimes,
    Currency currency,
    LocalDate start, LocalDate end,      // inclusive → durationDays
    int householdSize,
    List<MealSlot> slots,                // e.g. BREAKFAST, LUNCH, DINNER
    int maxCookMinutes,
    Set<DietaryTag> dietaryTags,
    Set<Long> excludedIngredientIds,     // allergies + dislikes
    Set<Equipment> equipment,
    Set<Long> preferredCuisineIds,
    Map<Long, BigDecimal> pantryQuantities, // ingredientId → available qty (base unit)
    boolean singleStore,                 // one-store basket vs cheapest-per-item
    BigDecimal reservePercent            // e.g. 8.00
)
```

## 2. Output

```java
record PlanResult(
    List<PlannedMeal> meals,
    ShoppingPlan shopping,
    Money estimatedTotal,
    Money reserve,
    Money remaining,
    Feasibility feasibility,             // FEASIBLE | FEASIBLE_WITH_WARNINGS | INFEASIBLE
    List<Warning> warnings,              // e.g. allergen risk, missing price, budget shortfall
    long seed
)
```

`ShoppingPlan` lines carry: required qty, pantry deduction, purchase qty (pack-rounded), chosen product (store, pack size, price), line cost, and the reasoning tag (`REUSED`, `CHEAPEST`, `SUBSTITUTED`).

## 3. Invariants (must always hold)

| # | Invariant |
|---|---|
| I1 | No meal violates dietary tags, allergens/exclusions, or cook time |
| I2 | Every included recipe has at least one usable price for every non-pantry ingredient, or the plan is marked `INFEASIBLE` with explicit missing-price warnings |
| I3 | `estimatedTotal ≤ budget − reserve` for `FEASIBLE*` |
| I4 | `purchaseQty = ceil((required − pantry) / packSize) × packSize` (0 if fully covered by pantry) |
| I5 | Totals use integer centimes; `sum(lines) == total` exactly |
| I6 | Same inputs + seed ⇒ identical output |
| I7 | Locked meals are never replaced |

## 4. Cost model

For each ingredient `i` and candidate product set `P(i)`:

```
cost(i, storeMode) = min over p ∈ P(i) of packs(required_i − pantry_i, p.packSize) × p.latestApprovedPrice
```

- With `singleStore=true`, the store is chosen first (minimizing total basket cost across candidate stores), then all products come from it.
- Pack rounding per ingredient (not per recipe) is what makes reuse pay off: buying 1 kg of lentils once is cheaper than 3 × 250 g.
- Prices older than `MAX_PRICE_AGE_DAYS` (default 45) are accepted but flagged `STALE`; if no price exists at all the ingredient is unpriceable → excluded from candidates.

## 5. Objective (lexicographic, not a single score)

1. **Feasibility** — total ≤ budget − reserve.
2. **Waste** — minimize purchased-but-unused quantity (grams/ml equivalents; pieces by count).
3. **Cost** — lower total.
4. **Variety** — penalize repeating a recipe more than `ceil(days / 3)` times.
5. **Preference fit** — cuisine match, dislikes already excluded.
6. **Effort** — total cook minutes above the cap is forbidden; below it, mild preference for faster meals.

Ties break deterministically by `(recipeId, ingredientId)` ordering.

## 6. Algorithm

### Step 1 — Candidate recipes
Filter the recipe pool by hard constraints (diet, allergens, exclusions, cook time, equipment, priceability). If fewer candidates than slots, relax in fixed order and emit warnings: (a) drop cuisine preference, (b) allow `MEDIUM` difficulty, (c) allow 1.2× cook time. Never relax dietary/allergen constraints.

### Step 2 — Seed plan
Weighted greedy: for each day/slot choose the recipe maximizing
`score = reuseBonus(ingredients already bought) + seasonalBonus + preferenceBonus − marginalCost`.
`reuseBonus` is what pushes shared staples (onion, tomato, oil) onto the list once.

### Step 3 — Local search (bounded)
```
for iteration in 1..MAX_ITER (default 200):
    if feasible and no improving move: break
    best = null
    for each unlocked meal:
        for each candidate recipe:
            delta = totalCost(plan with swap) - totalCost(plan)
            if delta < -EPS: keep best (delta, meal, recipe)
    if best == null: break            // local optimum
    apply best swap
    tabu.add(move)                    // prevents A→B→A cycling
```
Complexity: `O(MAX_ITER × meals × candidates × costEval)`. `costEval` is cached per `(ingredient, qty)` bucket; full basket cost is recomputed only for changed ingredients.

### Step 4 — Substitutions (when still infeasible)
A curated substitution graph (`ProteinSubstitution`, etc.) with cost ratios:
`chicken ↔ sardines ↔ eggs ↔ lentils/chickpeas`, `fresh tomato ↔ canned concentrate` (in recipes where acceptable), seasonal vegetable swaps.
Each substitution is accepted only if: diet/allergen safe, cost strictly lower, recipe still valid. At most `MAX_SUBSTITUTIONS` (default 3) per meal; each is surfaced to the user, never silent.

### Step 5 — Feasibility report
If after steps 3–4 the total still exceeds the cap, return `INFEASIBLE` with an explicit gap:

```
Shortfall: 60 DH (plan 560 DH, budget 500 DH)
Options:
  - remove 2 dinners (saves ~64 DH)
  - swap chicken → sardines on Thu (saves ~38 DH)
  - increase budget by 60 DH
```

No silent shrinking of portions.

## 7. Reserve buffer

`available = budget × (1 − reservePercent/100)`. Default 8%. The reserve is never spent by the engine but is shown as "marge imprévus" and can be consumed in shopping mode when actual prices rise.

## 8. Pantry handling

1. Required quantities are aggregated across all meals.
2. Pantry quantities are subtracted per ingredient (base unit), clamped at 0.
3. Pantry items past their expiry date are ignored (warning emitted).
4. Pantry contributions reduce both the shopping list and the estimated cost.

## 9. Edge cases

| Case | Behaviour |
|---|---|
| Budget too low for any single day | `INFEASIBLE` with the minimum viable budget for the selected constraints |
| No price for a required ingredient | marked unpriceable; recipe excluded; warning lists it |
| Duplicate meal slots on the same day | allowed only with distinct `position`; UI prevents by default |
| 1 person vs 8 people | quantities scale linearly; pack rounding absorbs small sizes |
| Zero-duration / zero-budget | validation error at the API boundary, not in the engine |
| All recipes excluded by diet | explicit error + suggestion to relax one constraint |

## 10. Test plan (critical)

- Unit: pack rounding, pantry clamping, reserve math, integer totals, substitution acceptance rules.
- Property-based: for random valid inputs, I1–I7 hold; `estimatedTotal ≤ available` whenever `FEASIBLE*`.
- Golden files: fixed seed + fixture catalog ⇒ byte-identical `PlanResult` JSON.
- Regression: the example from the brief (1000 MAD, 7 days, 2 adults, 3 meals, ≤45 min) must be feasible and reproducible.
- Performance: 7 days × 3 meals, 200-recipe pool under 300 ms on a laptop-class CPU.
