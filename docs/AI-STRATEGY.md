# AI integration strategy

## 1. Principle

> The LLM proposes **structure** (which dish, what ingredients, how to cook it). The backend owns **truth** (quantities, prices, totals, feasibility).

The AI never returns prices that reach the client, never writes to the database, and never bypasses validation.

## 2. Provider abstraction

```java
public interface LlmClient {
    LlmResult complete(LlmRequest request);      // JSON-mode completion
    boolean available();
    String modelId();
}
```

- `OpenAiCompatibleClient` — works with OpenAI, Azure OpenAI, OpenRouter, Groq, Mistral, or a local Ollama/vLLM endpoint via `LLM_BASE_URL`.
- `DisabledLlmClient` — active when `LLM_ENABLED=false` or no key; `available()` returns false.
- Selection by Spring profile/property; no vendor SDK dependency (plain `RestClient` + typed DTOs).

Configuration: `LLM_ENABLED`, `LLM_BASE_URL`, `LLM_API_KEY`, `LLM_MODEL`, `LLM_TIMEOUT_MS`, `LLM_MAX_RETRIES`, `LLM_DAILY_BUDGET_CENTS`.

## 3. Request flow

```
PlannerService
   ├─ deterministic candidate set (filtered by diet/allergen/time/equipment)
   ├─ prompt = system + JSON schema + compact catalog slice
   ├─ LlmClient.complete()
   ├─ PlanProposalValidator
   │    1. JSON Schema validation
   │    2. referential validation (recipe/ingredient ids exist)
   │    3. business rules (diet, allergens, exclusions, cook time, servings)
   │    4. deterministic costing + feasibility
   ├─ accepted → persist MealPlan(source=AI, seed)
   └─ rejected → repair retry (≤2, with structured error feedback) → fallback planner
```

## 4. Structured output contract

The model must answer with exactly this shape (schema published under `apps/api/src/main/resources/ai/plan-proposal.schema.json`):

```json
{
  "meals": [
    {
      "date": "2026-12-07",
      "slot": "DINNER",
      "recipe": {
        "title": "Tajine de poulet aux olives",
        "servings": 2,
        "prepMinutes": 15,
        "cookMinutes": 40,
        "difficulty": "EASY",
        "cuisine": "MOROCCAN",
        "ingredients": [
          { "ingredientCode": "chicken_whole", "quantity": 400, "unit": "G" },
          { "ingredientCode": "onion", "quantity": 120, "unit": "G" }
        ],
        "steps": ["..."]
      },
      "rationale": "Réutilise les oignons déjà achetés."
    }
  ]
}
```

Rules:
- `ingredientCode` must exist in the catalog; unknown codes fail validation (no free-text ingredients in v1 — avoids hallucinations entering costing).
- Units must be the ingredient's base unit; the validator converts only within the same dimension (g↔kg) and rejects cross-dimension guesses.
- `servings` must match the requested slot size.
- No `price`, `cost`, or `total` fields are accepted; if present they are stripped and logged.
- `additionalProperties: false`.

## 5. Validation and repair

| Step | Failure → action |
|---|---|
| Schema | retry once with the schema error text appended; then fallback |
| Unknown ingredient code | retry with the list of valid codes for the requested meal; then drop that meal and fill deterministically |
| Diet/allergen violation | reject meal, retry; never relax allergies |
| Over budget | keep structure, run the deterministic optimizer on it (swaps + substitutions); if still infeasible → return warnings, not a lie |
| Timeout / 5xx / rate limit | immediate fallback, `ai_jobs.status = FALLBACK` |

Fallback = the same `OptimizationEngine` used without AI, so the user always gets a complete plan.

## 6. Prompt management

- Templates stored as resources, versioned (`prompt_version` recorded in `ai_jobs`).
- System prompt: role, market (Morocco), currency-agnostic, honesty rules, JSON-only output.
- User prompt: compact constraints + a **capped catalog slice** (top candidate recipes per slot, ingredient codes, seasonal notes) — never the whole database.
- Localization: the model writes titles/steps in the user's locale; identifiers stay canonical.
- No user email/name in prompts; only household size and preferences.

## 7. Cost, rate limits, resilience

- Per-user limits: 10 AI plan generations/day, 20 meal replacements/hour (configurable).
- Global daily token budget (`LLM_DAILY_BUDGET_CENTS`) checked before each call; exceeded → fallback.
- Timeouts (default 20 s) + at most 2 retries, exponential backoff, no retry on 4xx.
- Circuit breaker: after N consecutive failures, `available()` is false for a cooldown window.
- Response caching keyed by `(household profile hash, date range, slots, model, prompt_version)` for 24 h.

## 8. Substitutions

`POST /plans/{id}/substitutions` asks for candidate swaps, but the server only accepts a substitution when:
1. both ingredients exist in the catalog;
2. the recipe remains diet/allergen safe;
3. deterministic cost strictly decreases;
4. the replacement is in the curated substitution graph (the AI may propose edges, admins approve them).

## 9. Evaluation

- **Golden set**: 40 prompts across diets, budgets (200–1500 MAD), household sizes (1–8), seasons.
- Metrics: schema pass rate, business-rule pass rate, cost accuracy (must be 100% — recomputed), feasibility rate, diversity, latency, cost per plan.
- CI runs the validator against recorded fixtures; live model calls are a manual job (never on PRs).

## 10. Failure modes and guarantees

| Failure | User sees |
|---|---|
| No API key | AI toggle disabled; deterministic planning works |
| Provider down | Plan generated deterministically + banner "suggestions IA indisponibles" |
| Invalid JSON twice | fallback plan + `ai_jobs(INVALID)` for observability |
| Unsafe/hallucinated ingredient | meal rejected, deterministic replacement slotted in |
| Budget impossible | explicit shortfall + options, never fabricated feasibility |
