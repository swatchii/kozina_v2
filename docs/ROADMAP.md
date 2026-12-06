# Roadmap

Each phase ends with a verification gate. No phase starts before the previous gate is green.

## Phase 0 — Design (complete)

Deliverables: architecture, schema, API contract, budget engine spec, AI strategy, structure, journeys.

**Gate:** documents reviewed; decisions recorded (see [ARCHITECTURE.md](ARCHITECTURE.md) §3).

## Phase 1 — Foundation

- [x] Monorepo scaffold (`apps/api`, `apps/web`, `infra`, `.github`), `.gitignore`, `.editorconfig`
- [x] Spring Boot project: web, security, data-jpa, validation, flyway, postgres, actuator, springdoc
- [x] `V1__identity.sql`: `users`, `refresh_tokens`, `households`, `household_members`, `user_preferences`, `user_dietary_preferences`
- [x] JWT auth: register / login / refresh / logout / me, BCrypt, roles, refresh rotation
- [x] Central `ApiError` handler + validation messages (fr/ar/en)
- [x] Angular workspace: Tailwind, router, `core/auth` (service, guard, interceptor), shell layout
- [x] Auth screens (login, register) + locale switcher + RTL plumbing
- [x] `infra/docker-compose.yml` (PostgreSQL 17 + api + web), `.env.example`
- [x] Tests: `AuthIntegrationTest` (register → login → me → refresh → logout), `HouseholdAccessTest`

**Gate:**
```bash
cd apps/api && ./mvnw verify                 # unit + integration green
cd apps/web && npm ci && npm run build       # production build green
docker compose -f infra/docker-compose.yml up --build   # register/login works in browser
```

**Status:** `./mvnw verify` and `npm run build` / `npm test` are green locally. Compose stack and image builds are validated by the CI `docker` job; PostgreSQL 17, Flyway `V1`, and the full register → login → refresh → logout flow were exercised against a real database.

## Phase 2 — Catalog, prices, pantry, budgets

- [x] Migrations: `ingredients`, translations, allergens, seasonality, `stores`, `products`, `product_prices`, `user_excluded_ingredients` (Flyway V2–V4)
- [x] Seed catalog: ~60 Moroccan ingredients, ~8 stores, 2–3 packs per ingredient, **no invented prices** (seed prices only where a real, dated observation exists; otherwise empty + labelled)
- [x] Endpoints: catalog search, product prices, price reports + moderation queue
- [x] Pantry CRUD + expiry suggestions
- [x] Budget CRUD + summary (spent/remaining/daily allowance)
- [x] Admin: price approval workflow with audit
- [x] Angular: catalog/pantry/budget pages + services + i18n keys

**Gate:** moderation round-trip test; cost of a fixture basket computed identically in Java and asserted with golden values.

**Status:** gate green — `./mvnw verify` passes (basket golden values, catalog, pantry/budget, price moderation round-trip); web `npm run build` + `npm test` green; Phase 2 endpoints registered (prices reports + mine, pantry CRUD + expiring, budget CRUD + summary, user excluded ingredients).

## Phase 3 — Recipes, plans, grocery list

- [x] Migrations: `recipes`, `recipe_ingredients`, `recipe_steps`, tags/allergens, `recipe_meal_slots`, `meal_plans`, `meals`, `shopping_lists`, `shopping_list_items` (Flyway V6)
- [x] Seed 27 recipes (Moroccan classics + international), per-serving quantities in base units; allergens and GLUTEN_FREE / LACTOSE_FREE derived from ingredients (V7)
- [x] Deterministic planner v1 (greedy seed plan + best-improvement local search) — no AI yet (`optimization/`)
- [x] Plan endpoints: generate, list, get, activate, regenerate (keeps locks), meal replace / lock / servings
- [x] Consolidated grocery list with pack rounding and pantry deduction, rewritten on every plan change; purchased ticks survive
- [x] Recipe search + detail with cost per serving (null when any price is missing)
- [x] Angular: planner (generator, totals, warnings, week grid, meal actions, recipe detail), shopping list
- [x] Seed fixes (V5): pack sizes stored in kg/L under a G/ML unit, missing gluten allergens, wrong Arabic names, purchase options for every recipe ingredient

**Gate:** the brief's example (1000 MAD, 7 days, 2 adults, 3 meals, ≤45 min) produces a feasible plan; replace-one-meal keeps totals consistent.

**Status:** gate green — `PlanApiIntegrationTest` runs the brief's example against PostgreSQL and asserts `FEASIBLE`, total ≤ budget − reserve, plan total == shopping-list total == sum of lines, before and after a replace; plus determinism, locks surviving regenerate, servings recompute. `OptimizationEngineTest` covers I1, I3–I7 on a fixture catalog. Web build + tests green.

Known limits, deliberately left for later phases:
- The seed catalog has **no prices** (by design). Until real prices are reported and approved, generation answers `422 NO_ELIGIBLE_RECIPES` naming the missing ingredients. The gate test uses test-only price fixtures that are rolled back.
- Substitutions, shortfall options ("remove N dinners"), waste metric, single-store mode and the `seed` parameter are Phase 4; v1 records `seed = 0` and is deterministic without it.
- Not built yet: user recipe CRUD, favorites, `/recipes/suggestions`, add/remove meal, plan rename/archive, manual shopping items, shopping completion and estimate-vs-actual (shopping mode, Phase 6), budget `spent` from completed lists.
- Diet, exclusions and pantry come from the household owner; equipment filtering is not applied (recipes have no equipment data).
- Server warning messages are in French only; the UI labels are translated.

## Phase 4 — Budget intelligence

- Substitution graph + cost deltas
- Waste metric + seasonal preference
- Shortfall explanations ("remove N dinners", "swap X→Y")
- Single-store mode
- Property-based tests for invariants I1–I7, golden-file determinism
- Performance budget: <300 ms for 7×3 with 200 recipes

**Gate:** engine invariants suite green; deterministic output across runs and JVM versions.

## Phase 5 — AI integration

- `LlmClient` abstraction + OpenAI-compatible adapter + disabled client
- JSON schema + `PlanProposalValidator` (schema → refs → business rules → costing)
- Repair retries, circuit breaker, per-user limits, daily budget, `ai_jobs` audit
- Prompt registry (versioned), catalog-slice builder
- Fallback to deterministic planner on any failure
- Angular: AI toggle, warnings, "AI unavailable" banner

**Gate:** validator suite green against 20 recorded fixtures (valid + invalid); with `LLM_ENABLED=false` every endpoint still works.

## Phase 6 — UI, analytics, i18n

- Dashboard (budget health, utilization chart, upcoming meals, shopping progress)
- Shopping mode (mobile-first, offline queue, actual prices, comparison)
- Analytics (estimate vs actual, category breakdown, waste)
- Full fr/ar/en + RTL audit, accessibility pass (labels, focus, contrast, keyboard)
- Design polish: tokens, empty/loading/error states, transitions

**Gate:** Lighthouse ≥ 90 accessibility on dashboard/planner/shopping; manual RTL review; mobile 360 px with no horizontal scroll.

## Phase 7 — Hardening and deployment

- Security review: OWASP checklist, dependency audit, secrets scan, rate-limit verification
- Integration/E2E suite (Playwright) against docker compose
- Load sanity (100 concurrent plan generations), N+1 query review, index verification
- Docker multi-stage images, healthchecks, non-root users
- Production config docs, backup/restore, Flyway rollout procedure
- README finalization

**Gate:** full CI green from a clean clone; documented one-command local start; deployment runbook reviewed.

## Working agreements

1. Every phase ships with migrations + tests + docs in the same change.
2. Never merge a red gate; never leave a TODO in a feature path.
3. Prices are data, not code: new prices are migrations or admin actions with source + date, never literals in business logic.
4. The web app may not compute totals; it displays server-computed money.
5. Any AI feature must degrade to deterministic behaviour.
