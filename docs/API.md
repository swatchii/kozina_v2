# REST API

Base path: `/api/v1`. JSON only. Auth: `Authorization: Bearer <accessToken>` unless marked public.

## Conventions

- **Errors** (RFC 7807-inspired, stable shape):
```json
{
  "code": "BUDGET_EXCEEDED",
  "message": "Le plan dépasse le budget de 60,00 DH.",
  "details": [{ "field": "budget", "issue": "shortfall", "amount": 6000 }],
  "traceId": "b0f2c1"
}
```
- **Money** in responses: `{ "amount": 100000, "currency": "MAD", "display": "1 000,00 DH" }` (amount = centimes).
- **Pagination**: `?page=0&size=20&sort=name,asc` → `{ content, page, size, totalElements, totalPages }`.
- **Idempotency**: `Idempotency-Key` honored on plan generation and price submission.
- **Ownership**: every household-scoped endpoint verifies membership; violations return `404` (not `403`) to avoid resource enumeration.
- **Rate limits**: `429` with `Retry-After`.

## Authentication

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/auth/register` | public | email, password, displayName, locale → user + tokens |
| POST | `/auth/login` | public | email, password → tokens |
| POST | `/auth/refresh` | refresh token | rotate refresh token → new pair |
| POST | `/auth/logout` | user | revoke current refresh token |
| GET | `/auth/me` | user | current user + role |
| POST | `/auth/password` | user | change password (requires current) |

## Users and preferences

| Method | Path | Description |
|---|---|---|
| GET/PATCH | `/me` | profile: displayName, locale |
| PUT | `/me/preferences` | maxCookMinutes, mealsPerDay, equipment, cuisines, dietary tags |
| PUT | `/me/excluded-ingredients` | replace set of excluded ingredient ids |
| DELETE | `/me` | GDPR-style account deletion (anonymizes, keeps aggregates) |

## Households

| Method | Path | Description |
|---|---|---|
| GET/POST | `/households` | list / create |
| GET/PATCH/DELETE | `/households/{id}` | read / update / delete |
| GET/POST | `/households/{id}/members` | list / add member |
| PATCH/DELETE | `/households/{id}/members/{memberId}` | update / remove |

## Budgets

| Method | Path | Description |
|---|---|---|
| GET/POST | `/households/{id}/budgets` | list / create (amount, period, dates, reserve %) |
| GET | `/households/{id}/budgets/active` | current budget |
| PATCH | `/budgets/{id}` | adjust amount/dates/reserve |
| DELETE | `/budgets/{id}` | archive |
| GET | `/budgets/{id}/summary` | spent, remaining, daily allowance, utilization |

## Catalog

| Method | Path | Description |
|---|---|---|
| GET | `/ingredients?q=&category=&page=` | search catalog (localized names) |
| GET | `/ingredients/{id}` | detail incl. allergens, seasonality, translations |
| GET | `/stores?city=` | stores for the country/city |
| GET | `/products?ingredientId=&storeId=&q=` | purchasable packs with latest approved price |
| GET | `/products/{id}/prices?from=&to=` | price history |

## Prices (community + manual)

| Method | Path | Description |
|---|---|---|
| POST | `/prices/reports` | user-submitted price → `PENDING`; rate-limited |
| GET | `/prices/reports/mine` | own submissions and status |
| PUT | `/shopping-lists/{id}/items/{itemId}/actual-price` | actual price paid (shopping mode) |

## Recipes

> **Implementation status (Phase 4):** implemented — recipe search (`q`, `tag`, `slot`, `maxMinutes`) and detail; plan generate / list / get / activate / regenerate / replace / lock / servings; `GET /plans/{id}/shopping-list` and ticking items purchased. Generation accepts `singleStore` and returns server-computed `waste`, `wastePercent`, `seasonalScore`, `storeId`/`storeName`, `substitutions` and a structured `shortfall` (deterministic options). Not yet implemented — recipe create/update/delete, favorites, suggestions, `PATCH /plans/{id}`, add/remove meal, manual shopping items, complete/comparison, actual prices. Generation returns `422 NO_ELIGIBLE_RECIPES` when no recipe can be costed (e.g. no approved prices). Meal `estimatedCost` is the value of the ingredients the meal uses; the plan `estimatedTotal` is the pack-rounded shopping-list cost, so meal costs do not sum to it. The web renders totals from these fields and never computes them.
>
> **Recipe photos:** every seeded recipe carries an `image` object — `{ url, credit, sourceUrl, license, licenseUrl }`. `url` is a locally vendored asset under `/recipes/…` (the API never hotlinks a third-party image); `credit` is the photo title plus its author, and `sourceUrl`/`licenseUrl` link to the original page and the licence deed. `image` is `null` only for a recipe without a photo. The database rejects an `image_url` without full attribution. Plan meals expose the same path as `recipe.imageUrl` for grid thumbnails. See [RECIPE-PHOTOS.md](RECIPE-PHOTOS.md).

| Method | Path | Description |
|---|---|---|
| GET | `/recipes?q=&cuisine=&tags=&maxMinutes=&page=` | search/filter |
| GET | `/recipes/{id}` | full detail incl. ingredients, steps, allergens, cost estimate |
| POST | `/recipes` | user recipe (validated ingredients) |
| PATCH/DELETE | `/recipes/{id}` | owner or admin only |
| GET/POST/DELETE | `/recipes/{id}/favorite` | favorite toggle |
| GET | `/recipes/suggestions?ingredientIds=` | cook-with-what-you-have |

## Meal plans

| Method | Path | Description |
|---|---|---|
| POST | `/households/{id}/plans` | generate a plan (deterministic + optional AI). Body: date range, slots, overrides |
| GET | `/households/{id}/plans` | plan history |
| GET | `/plans/{id}` | plan with meals + costing breakdown |
| PATCH | `/plans/{id}` | rename/archive |
| POST | `/plans/{id}/activate` | exactly one active plan per household |
| POST | `/plans/{id}/regenerate` | rebuild unlocked meals, keep locks |
| POST | `/plans/{id}/meals/{mealId}/replace` | swap one meal (body: optional recipeId, else best alternative) |
| POST | `/plans/{id}/meals/{mealId}/lock` | lock/unlock |
| PATCH | `/plans/{id}/meals/{mealId}` | change servings (recomputes costs) |
| POST | `/plans/{id}/meals` | add meal |
| DELETE | `/plans/{id}/meals/{mealId}` | remove meal |

**Generate example**

```http
POST /api/v1/households/12/plans
{
  "startsOn": "2026-12-07",
  "endsOn": "2026-12-13",
  "slots": ["BREAKFAST", "LUNCH", "DINNER"],
  "maxCookMinutes": 45,
  "singleStore": false
}
```

```json
201 Created
{
  "id": 91,
  "source": "DETERMINISTIC",
  "feasibility": "FEASIBLE_WITH_WARNINGS",
  "seed": 0,
  "singleStore": true,
  "budget": { "amount": 100000, "currency": "MAD" },
  "reserve": { "amount": 8000, "currency": "MAD" },
  "available": { "amount": 92000, "currency": "MAD" },
  "estimatedTotal": { "amount": 87000, "currency": "MAD" },
  "remaining": { "amount": 5000, "currency": "MAD" },
  "waste": { "amount": 6100, "currency": "MAD" },
  "wastePercent": 7,
  "seasonalScore": 14,
  "storeId": 3,
  "storeName": "Marjane",
  "warnings": [{ "code": "STALE_PRICE", "message": "Prix du poulet daté de 52 jours." }],
  "substitutions": [
    { "date": "2026-12-09", "slot": "DINNER", "fromIngredientId": 12, "fromCode": "chicken_breast",
      "toIngredientId": 18, "toCode": "sardines", "saved": { "amount": 3800, "currency": "MAD" } }
  ],
  "shortfall": null,
  "meals": [{ "id": 501, "date": "2026-12-07", "slot": "DINNER", "recipe": { "id": 7, "name": "Tajine de poulet", "totalMinutes": 45, "imageUrl": "/recipes/tajine-poulet-legumes.jpg" }, "servings": 2, "estimatedCost": { "amount": 4120, "currency": "MAD" }, "locked": false }]
}
```

When the plan cannot fit, `feasibility` is `INFEASIBLE` and `shortfall` is present:

```json
{
  "gap": { "amount": 6000, "currency": "MAD" },
  "plan": { "amount": 56000, "currency": "MAD" },
  "available": { "amount": 50000, "currency": "MAD" },
  "options": [
    { "code": "INCREASE_BUDGET", "saves": { "amount": 6000, "currency": "MAD" }, "slot": null, "mealCount": null },
    { "code": "REMOVE_MEALS", "saves": { "amount": 6400, "currency": "MAD" }, "slot": "DINNER", "mealCount": 2 },
    { "code": "SUBSTITUTE", "saves": { "amount": 3800, "currency": "MAD" }, "fromCode": "chicken_breast", "toCode": "sardines" }
  ]
}
```

## Shopping lists

| Method | Path | Description |
|---|---|---|
| GET | `/plans/{id}/shopping-list` | consolidated list (creates on demand) |
| POST | `/shopping-lists/{id}/items` | add manual item |
| PATCH | `/shopping-lists/{id}/items/{itemId}` | qty, product, purchased flag, actual price |
| DELETE | `/shopping-lists/{id}/items/{itemId}` | remove (soft: `removed=true`) |
| POST | `/shopping-lists/{id}/complete` | finalize; returns estimate vs actual |
| GET | `/shopping-lists/{id}/comparison` | estimate vs actual by category |

## Pantry

| Method | Path | Description |
|---|---|---|
| GET/POST | `/households/{id}/pantry` | list / add (ingredient, qty, expiry) |
| PATCH/DELETE | `/households/{id}/pantry/{itemId}` | update / remove |
| GET | `/households/{id}/pantry/expiring?days=7` | use-it-up suggestions + matching recipes |

## AI

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/ai/status` | user | enabled? provider? model? (no secrets) |
| POST | `/plans/proposals` | user, rate-limited | structured proposal for review, not persisted |
| POST | `/plans/{id}/meals/{mealId}/suggestions` | user | AI alternatives, costed server-side |
| POST | `/plans/{id}/substitutions` | user | cheaper ingredient substitutions, validated |

AI responses always include the server-computed cost and a `validated: true` flag. If the provider is down, these endpoints return `503` with `fallbackAvailable: true`; the deterministic endpoints keep working.

## Analytics

| Method | Path | Description |
|---|---|---|
| GET | `/households/{id}/analytics/dashboard` | budget, spent, remaining, days left, daily allowance, utilization series |
| GET | `/households/{id}/analytics/spending?from=&to=` | estimated vs actual by week/category/store |
| GET | `/households/{id}/analytics/waste` | purchased vs consumed (from completed lists + plan) |

## Administration (role ADMIN)

| Method | Path | Description |
|---|---|---|
| GET | `/admin/prices?status=PENDING` | moderation queue |
| POST | `/admin/prices/{id}/approve` / `/reject` | decision + audit note |
| POST | `/admin/products` / PATCH `/admin/products/{id}` | catalog management |
| POST | `/admin/recipes/import` | bulk seed import (validated) |
| GET | `/admin/users?q=` | user lookup (no passwords) |
| GET | `/admin/ai-jobs` | AI usage audit |

## Operations

| Path | Description |
|---|---|
| `GET /actuator/health/liveness` | container liveness |
| `GET /actuator/health/readiness` | DB + migrations ready |
| `GET /v3/api-docs`, `/swagger-ui` | OpenAPI contract (non-prod) |

## Status codes

| Code | Used for |
|---|---|
| 200/201/204 | success |
| 400 | validation error (`VALIDATION_FAILED`) |
| 401 | missing/expired token |
| 403 | role/permission denied |
| 404 | not found or not owned |
| 409 | conflict (e.g. active plan exists) |
| 422 | domain rule violated (`BUDGET_INFEASIBLE` returns 201 with warnings instead) |
| 429 | rate limited |
| 503 | LLM or upstream unavailable (with fallback flag) |
