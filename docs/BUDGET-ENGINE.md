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
    List<Long> mealCostsCentimes,        // value consumed by each meal (does not sum to the basket)
    List<ShoppingLine> shopping,         // required, pantry, purchase, packs, product, store, unit/total, priced
    long estimatedTotalCentimes,
    long reserveCentimes,
    long availableCentimes,
    Feasibility feasibility,             // FEASIBLE | FEASIBLE_WITH_WARNINGS | INFEASIBLE
    List<Warning> warnings,              // e.g. stale price, single-store fallback, substitution, shortfall
    long seed,
    long wasteCentimes,                  // purchased-but-unused value (pack rounding)
    int wastePercent,                    // waste / estimatedTotal, rounded
    int seasonalScore,                   // ABUNDANT = 2, AVAILABLE = 1 per recipe ingredient
    Long storeId,                        // chosen single store, or null
    List<Substitution> substitutions,    // date, slot, from/to ingredient + code, saved
    Shortfall shortfall                  // gap, plan, available, <= 6 deterministic options
)
```

`ShoppingLine` carries: required qty, pantry deduction, purchase qty (pack-rounded), chosen product (store, pack size, price), line cost, and `priced`.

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

- With `singleStore=true`, the engine first tries each store that can supply **every** needed ingredient and keeps the one with the lowest pack-rounded basket total (ties by store id), then all lines come from it. If no store covers the whole basket, it falls back to the cheapest product per ingredient, returns no store and emits `SINGLE_STORE_UNAVAILABLE`; it never drops an ingredient silently.
- Pack rounding per ingredient (not per recipe) is what makes reuse pay off: buying 1 kg of lentils once is cheaper than 3 × 250 g.
- `waste = Σ lineTotal × (purchaseQty − netQty) / purchaseQty`, i.e. the money paid for food the plan will not consume. `wastePercent = round(waste / total × 100)`.
- Prices older than `MAX_PRICE_AGE_DAYS` (default 45) are accepted but flagged `STALE`; if no price exists at all the ingredient is unpriceable → excluded from candidates.

## 5. Objective (lexicographic, not a single score)

1. **Feasibility** — total ≤ budget − reserve (hard for `FEASIBLE*`).
2. **Cost** — lower pack-rounded basket total.
3. **Waste** — among equal totals, less purchased-but-unused value.
4. **Seasonality** — among equal cost and waste, prefer recipes built from in-season ingredients (`ABUNDANT` 2, `AVAILABLE` 1).
5. **Variety** — penalize repeating a recipe more than `ceil(days / 3)` times; relaxed with a warning only when it makes a slot impossible.
6. **Preference fit** — cuisine match; dislikes are already hard exclusions.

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
A curated, same-base-unit substitution graph (`Substitutions.java`) is tried: `chicken_breast ↔ sardines`, `lentil ↔ chickpea`, `rice ↔ pasta`, `tomato ↔ tomato_concentrate`, and similar.
Each substitution is accepted only if: it respects diet and allergen constraints (`GLUTEN_FREE`, `LACTOSE_FREE`, `LOW_CARB`, vegetarian/vegan), the resulting basket cost is **strictly lower**, and the recipe is still valid. At most `MAX_SUBSTITUTIONS_PER_MEAL` (3) per meal and `MAX_SUBSTITUTIONS` (12) per plan. Locked meals are never touched. Every applied swap is returned in `substitutions` and named in a `SUBSTITUTION` warning — never silent.

### Step 5 — Feasibility report
If after steps 3–4 the total still exceeds the cap, return `INFEASIBLE` with an explicit, structured gap; nothing is shrunk silently:

```json
{
  "gap": "60,00 MAD", "plan": "560,00 MAD", "available": "500,00 MAD",
  "options": [
    { "code": "INCREASE_BUDGET", "saves": "60,00 MAD" },
    { "code": "REMOVE_MEALS", "slot": "DINNER", "mealCount": 2, "saves": "64,00 MAD" },
    { "code": "SUBSTITUTE", "fromCode": "chicken_breast", "toCode": "sardines", "saves": "38,00 MAD" }
  ]
}
```

Options are recomputed by removing meals or applying one more substitution and measuring the real basket delta, sorted by saving, capped at 6. `INCREASE_BUDGET` always comes first and equals the gap. The same information is also emitted as a French `BUDGET_SHORTFALL` warning; the web client renders the structured option codes in the user's locale.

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

- Unit (`OptimizationEngineTest`, `CostModelTest`): pack rounding, pantry clamping, reserve math, integer totals, substitution acceptance rules and diet safety, single-store basket and fallback, waste, shortfall options.
- Property-based (`OptimizationEnginePropertiesTest`, deterministic random seed): generated catalogs/requests, I1–I7 hold; `estimatedTotal ≤ available` whenever `FEASIBLE*`.
- Golden file (`OptimizationEngineGoldenTest`): a fixed catalog produces the reviewed snapshot in `src/test/resources/golden/plan-7x3.snapshot`; regenerate with `-DwriteGolden=true` and review the diff.
- Regression (`PlanApiIntegrationTest`): the brief's example (1000 MAD, 7 days, 2 adults, 3 meals, ≤45 min) is feasible and reproducible; budget intelligence survives persistence.
- Performance (`OptimizationEnginePerformanceTest`): 7 days × 3 meals, 200-recipe pool under 300 ms after warm-up.
