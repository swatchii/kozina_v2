# Kouzina — AI grocery budget & meal planner (Morocco)

Production-oriented rebuild: **Angular 22** frontend, **Spring Boot 4.1.3 (Java 21)** API, **PostgreSQL + Flyway**, JWT auth, deterministic budget engine, and a planned LLM layer that can never invent prices.

The product answers one question honestly:

> "I have X dirhams and Y days for Z people — what do I buy, what do I cook, and does it actually fit?"

Free barcode lookup now adds separately attributed product nutrition and recent Moroccan MAD price observations from Open Food Facts and Open Prices, without paid accounts or API keys. Open Catalogue or follow the link from Groceries. See [Free food data](docs/FREE-FOOD-DATA.md) for limits, licensing, source labels and configuration.

For the complete contribution compared with `main`, including behavior changes, migrations, local validation and production requirements, read the [change and release guide](docs/CHANGE-SUMMARY.md).

## Status

| Phase | Scope | State |
|---|---|---|
| 0 | Architecture, schema, API contract, engine design | ✅ designed (`docs/`) |
| 1 | Foundation: repo, Spring Boot, Angular, PostgreSQL, auth, households, preferences | ✅ implemented |
| 2 | Catalog: ingredients, products, stores, prices, pantry, budgets | ✅ implemented |
| 3 | Meal planning: recipes, plans, grocery list | ✅ implemented |
| 4 | Budget intelligence: optimizer, substitutions, waste, single store, shortfall | ✅ implemented |
| 5 | AI integration: structured proposals + validation + fallback | planned |
| 6 | UI & analytics: dashboard, shopping mode, i18n/RTL | responsive PWA and purchase flows implemented; advanced analytics pending |
| 7 | Testing, security, deployment | local Docker validation and CI implemented; production release pending |

Phase 1 ships registration, login, rotating refresh tokens, logout, household bootstrap with member listing, user profile and planning preferences, a responsive shell, and full French / Arabic (RTL) / English UI plumbing.

Phase 2 ships the catalog foundations: ingredients with translations / allergens / seasonality, stores, products with pack sizes, community price reports with admin moderation, pantry CRUD with expiry suggestions, and budget CRUD with summary (spent/remaining/daily allowance).

Phase 3 ships 59 seed recipes (Moroccan classics + international), a deterministic planner (cost-minimizing, constraint-safe, reports shortfalls instead of hiding them), plan editing (replace / lock / servings / regenerate) and a consolidated, pack-rounded shopping list that always matches the plan total. Every recipe carries a real, openly licensed photo vendored with the app and shown with its attribution (see [RECIPE-PHOTOS.md](docs/RECIPE-PHOTOS.md)). **The catalog ships without prices on purpose:** plans can only be generated once real prices have been reported and approved; until then the API explains which ingredients are missing a price. See [ROADMAP.md](docs/ROADMAP.md#phase-3--recipes-plans-grocery-list) for what is deferred.

Phase 4 adds budget intelligence on top of the planner: diet-safe, strictly cheaper ingredient substitutions (always surfaced), a waste metric and Moroccan seasonal preference, single-store shopping with an explicit fallback, and structured shortfall options (increase budget, remove N meals of a slot, swap X→Y) computed from real basket deltas. The engine is pure Java, property-tested for invariants I1–I7 and golden-file tested, with an unchanged warm-JVM 300 ms gate for 7×3 meals over 200 recipes. Local timing is sensitive to concurrent load; see the [validation record](docs/CHANGE-SUMMARY.md#validation) and [engine design](docs/BUDGET-ENGINE.md).

## Repository layout

The responsive web app is also installable as a PWA on desktop, Android and iPhone. The community kitchen adds recipe challenges with ingredients, instructions, optional video links, ratings and actual cooking-cost reports. Community costs remain separate from verified planner prices. See [Community and mobile web](docs/COMMUNITY.md) for architecture, security boundaries and local verification.

```
apps/
  api/      Spring Boot (Java 21, Maven) — REST, JWT, JPA, Flyway
  web/      Angular 22 + Tailwind — SPA, i18n fr/ar/en, RTL
infra/      docker-compose, env template
docs/       architecture, database, API, budget engine, AI strategy, roadmap
.github/    CI (API verify, web build/test, Docker images)
```

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Database schema](docs/DATABASE.md)
- [REST API](docs/API.md)
- [Budget optimization engine](docs/BUDGET-ENGINE.md)
- [Recipe photos and attribution](docs/RECIPE-PHOTOS.md)
- [AI strategy](docs/AI-STRATEGY.md)
- [Roadmap](docs/ROADMAP.md)
- [Community challenges, PWA and security verification](docs/COMMUNITY.md)

## Quick start with Docker

Requires Docker with the Compose plugin.

```bash
cp infra/.env.example infra/.env   # review the values, set a real JWT_SECRET
docker compose -f infra/docker-compose.yml up --build
```

Open <http://localhost:4200>. The API is exposed on <http://localhost:8080> and its OpenAPI UI on <http://localhost:8080/swagger-ui.html>.

The compose stack runs PostgreSQL 17, the API (non-root, health-checked, migrations on boot) and nginx serving the built SPA with `/api` reverse-proxied to the API. Data persists in the `kouzina-db` volume; remove it with `docker compose -f infra/docker-compose.yml down -v`.

## Local development without Docker

Requirements: JDK 21, Maven 3.9+ (or the bundled `mvnw`), Node.js 22, PostgreSQL 17.

```bash
# 1. create the database and point the API at it
#    default: jdbc:postgresql://localhost:5432/kouzina (kouzina / kouzina_dev_password)
cd apps/api
./mvnw spring-boot:run

# 2. in another terminal
cd apps/web
npm ci
npm start
```

The dev server proxies `/api` to `http://localhost:8080` (`apps/web/proxy.conf.json`). Open <http://localhost:4200>.

Useful environment variables for the API:

| Variable | Default | Notes |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/kouzina` | |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | `kouzina` / `kouzina_dev_password` | |
| `JWT_SECRET` | dev-only value | **must** be overridden outside local dev |
| `JWT_ACCESS_TTL` / `JWT_REFRESH_TTL` | `PT15M` / `P30D` | ISO-8601 durations |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:4200` | comma-separated |
| `BCRYPT_STRENGTH` | `12` | |

## Verification

```bash
# API: unit + integration tests against real PostgreSQL (kouzina_test)
cd apps/api && ./mvnw verify

# Web: production build + unit tests
cd apps/web && npm ci && npm run build && npm test -- --watch=false
```

Integration tests expect a test database with the default credentials above. Create it once with `createdb -U kouzina kouzina_test`, or override `TEST_DB_URL`, `TEST_DB_USERNAME` and `TEST_DB_PASSWORD`.

## API surface (Phase 1)

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/auth/register` | create account + default household |
| POST | `/api/v1/auth/login` | access + rotating refresh token |
| POST | `/api/v1/auth/refresh` | rotate refresh token |
| POST | `/api/v1/auth/logout` | revoke refresh token(s) |
| GET | `/api/v1/auth/me` | current user |
| POST | `/api/v1/auth/password` | change password (revokes sessions) |
| GET/PATCH | `/api/v1/me` | profile |
| GET/PUT | `/api/v1/me/preferences` | planning preferences |
| GET/POST | `/api/v1/households` | list / create |
| GET/PATCH/DELETE | `/api/v1/households/{id}` | detail / update / delete |
| GET/POST | `/api/v1/households/{id}/members` | list / add member |
| PATCH/DELETE | `/api/v1/households/{id}/members/{memberId}` | update / remove |

## Getting real prices

The planner only uses `APPROVED` rows in `product_prices`. Two admin tools (web: **Relevé des prix**, visible to `ADMIN` users) feed it honestly:

1. **Shelf prices** — `POST /api/v1/admin/pricing/shelf-prices`. An admin records what a store displays (store, date, pack size, price). Missing pack sizes are created for that store. Rows are saved as `ADMIN` / `VERIFIED` / `APPROVED`; re-entering the same pack on the same day corrects it. A checklist (`GET /api/v1/admin/pricing/checklist`) lists every recipe ingredient, unpriced first.
2. **Wholesale bulletin** — `POST /api/v1/admin/pricing/reference-prices`. The weekly Casablanca wholesale-market bulletin (Casablanca Prestations) is copied in as min–max per kg. It lives in `reference_prices`, is **never** used for costing, and only flags shelf prices below the wholesale floor or above 3× its ceiling. A bulletin with any invalid line is rejected whole.

No prices are scraped from retailer websites: automated collection from Marjane / Carrefour / Aswak Assalam needs their permission or terms that allow it.

To make a user admin locally: `update users set role = 'ADMIN' where email = '…';` then sign in again.

## API surface (Phase 3)

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/recipes?q=&tag=&slot=&maxMinutes=&page=&size=` | search recipes |
| GET | `/api/v1/recipes/{id}?locale=` | detail, steps, cost per serving (absent if any price is missing) |
| POST / GET | `/api/v1/households/{id}/plans` | generate (defaults: 7 days, 3 meals, active budget) / history |
| GET | `/api/v1/plans/{id}` | plan, meals, totals, feasibility, warnings |
| POST | `/api/v1/plans/{id}/activate` · `/regenerate` | one active plan · rebuild unlocked meals |
| POST | `/api/v1/plans/{id}/meals/{mealId}/replace` · `/lock` | swap (optional `recipeId`) · lock/unlock |
| PATCH | `/api/v1/plans/{id}/meals/{mealId}` | change servings |
| GET | `/api/v1/plans/{id}/shopping-list?locale=` | consolidated list |
| PATCH | `/api/v1/shopping-lists/{id}/items/{itemId}` | tick purchased |

Errors use a stable envelope: `{ code, message, details[], traceId, timestamp }`. Money is always an integer number of centimes in later phases; Angular never computes budget totals.

## Principles

1. **The backend is the source of truth.** Prices, quantities, totals and budget feasibility are computed server-side in integer centimes. The AI only *proposes*.
2. **No invented prices.** Every price carries a source and a verification level; unknown prices are labelled, never fabricated.
3. **Deterministic fallback.** If the LLM is unavailable, the planner still produces a valid, budget-feasible plan.
4. **Fail closed.** Ambiguous input or unparseable AI output is rejected with an explicit error, not guessed.
5. **Localized by design.** Country, currency, units and language are configuration, not hardcoded assumptions.

## Meal comparison and local sandbox ordering

Groceries now follow a selected meal plan's portions, pantry and pack sizes. Record actual purchases in the shopping list or dining-out slots to update household spending; estimated prices and sandbox payments do not count as money spent. See [actual spending and linked groceries](docs/SPENDING-AND-GROCERIES.md).

Open [Choose a meal](http://localhost:4200/app/meals) after signing in to the local Docker app. Enter a meal budget, portions, cooking/ready-time limits and dietary requirements, then compare home cooking, ingredient delivery and nearby prepared meals. Casablanca merchants and checkout are **explicitly labeled synthetic test data**. No money moves and no merchant order is sent. See [decision model, architecture and live integration requirements](docs/MEAL-DECISIONS.md).
