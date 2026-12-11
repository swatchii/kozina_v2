# Architecture

## 1. Context

Kouzina turns a grocery budget into a feasible plan: **budget + duration + household + preferences → meal plan + consolidated shopping list**, with the total cost guaranteed not to exceed the budget.

Primary market: Morocco (MAD, French/Arabic/English, Moroccan catalog and recipes). The domain model is country-scoped so other markets can be added without schema changes.

### Goals
- Honest costing: no fabricated supermarket prices, ever.
- Deterministic budget feasibility, validated server-side.
- AI-generated plans that are schema-validated and re-costed before the user sees them.
- Mobile-first, localized UI (fr / ar-RTL / en).
- Modular, testable, deployable with Docker + PostgreSQL.

### Non-goals (v1)
- Real-time retailer integrations (no authorized API access yet).
- Payments, delivery, social features.
- Nutrition as a medical claim (only sourced values, otherwise absent).

## 2. System shape

```
┌─────────────────────────┐        HTTPS/JSON        ┌──────────────────────────┐
│  Angular 22 SPA         │ ───────────────────────► │  Spring Boot API (Java 21)│
│  signals · router ·     │ ◄─────────────────────── │  REST /api/v1 · JWT      │
│  reactive forms · i18n  │                          │  Bean Validation · DTOs  │
└─────────────────────────┘                          └───────┬───────────┬──────┘
                                                             │           │
                                              ┌──────────────▼──┐   ┌────▼─────────────┐
                                              │ PostgreSQL 17   │   │ LLM provider     │
                                              │ JPA · Flyway    │   │ (OpenAI-compatible│
                                              └─────────────────┘   │  or none)        │
                                                                    └──────────────────┘
```

- Single origin in production: the SPA is served as static assets by a reverse proxy (or Spring), API under `/api/v1`.
- Stateless auth: short-lived JWT access token + rotating refresh token.
- All money is `bigint` **centimes** (1 MAD = 100). No floating point in domain logic.

## 3. Stack decisions

| Concern | Choice | Why |
|---|---|---|
| Frontend | Angular 22, standalone components, signals | mandated; current LTS line |
| Styling | Tailwind CSS 4 + small design-token layer | speed, consistency, no CSS sprawl |
| State | Signals + typed HTTP services; no global store | app is server-driven, low client state |
| Forms | Reactive Forms | onboarding needs validation + dynamic arrays |
| i18n | Angular i18n runtime bundles (fr, ar, en) + `dir` switching | RTL support without a heavy dependency |
| Backend | Java 21, Spring Boot 4.1.3 | supported framework line; existing REST contracts retained |
| Persistence | PostgreSQL 17, Spring Data JPA, Flyway | relational budget data, migrations |
| Auth | Spring Security 7, BCrypt, JWT | stateless access tokens and rotating refresh tokens |
| Docs | springdoc-openapi (Swagger UI at `/swagger-ui`) | contract visibility |
| Tests | JUnit 6, Mockito, Spring Boot Test, PostgreSQL in Docker | real DB semantics; browser and accessibility tests in Playwright |
| Build | Maven wrapper (pinned) | reproducible, no global Maven needed |
| Runtime | Docker multi-stage images + compose | one-command local stack |

## 4. Backend module map

```
ma.kouzina.api
├── KouzinaApplication
├── common/        Money, Unit, ApiError, GlobalExceptionHandler, PageResponse, ClockConfig
├── config/        SecurityConfig, OpenApiConfig, CorsConfig, JacksonConfig, RateLimitConfig
├── security/      JwtService, JwtAuthenticationFilter, CurrentUser, Roles
├── auth/          AuthController, AuthService, RefreshToken entity/repo, DTOs
├── user/          User, UserProfile, UserPreference
├── household/     Household, HouseholdMember
├── budget/        Budget, BudgetService, BudgetCalculator
├── catalog/       Ingredient, Product, Store, ProductPrice, PriceSource, SeasonalWindow
├── recipe/        Recipe, RecipeIngredient, RecipeStep, DietaryTag, Allergen
├── plan/          MealPlan, Meal, MealSlot, PlannerService
├── shopping/      ShoppingList, ShoppingListItem, ShoppingListService
├── pantry/        PantryItem, PantryService, ExpirySuggestionService
├── optimization/  OptimizationEngine, SubstitutionGraph, CostModel, PlanValidator
├── ai/            LlmClient, OpenAiCompatibleClient, PromptRegistry, PlanProposalValidator, AiPlanService
├── analytics/     AnalyticsService (budget utilization, spend vs estimate)
└── admin/         AdminPriceController, AdminCatalogController, AdminAuditController
```

**Layering rules**
- Controllers: HTTP only — bind/validate DTOs, call services, map to response DTOs. No entities, no business logic.
- Services: transactional use cases. Own the invariants.
- Domain: pure classes (`CostModel`, `OptimizationEngine`, `BudgetCalculator`) with no Spring or JPA dependencies.
- Repositories: persistence only; no business rules in queries beyond projections.
- Cross-module calls go through service interfaces, never into another module's repositories.

## 5. Core domain model (short version)

| Concept | Meaning | Note |
|---|---|---|
| Ingredient | canonical food ("tomato"), base unit, category, allergens | language-neutral identity |
| Product | purchasable item at a store ("Tomatoes 1 kg, Marjane") | pack size + unit + price |
| ProductPrice | observed price for a product+store+date | carries source + verification |
| Recipe | dish with servings and steps | country/cuisine tagged |
| RecipeIngredient | ingredient + qty per serving | costing resolves to products |
| Budget | amount, currency, period, reserve % | one active per household |
| MealPlan | date range plan for a household | generated or user-edited |
| Meal | one slot of a plan (date, breakfast/lunch/dinner, recipe, servings, locked) | replaceable individually |
| ShoppingList | consolidated purchase view of a plan | editable, tracks actual prices |
| PantryItem | ingredient + qty + expiry | deducted before purchase |

Full columns, constraints and indexes: [DATABASE.md](DATABASE.md).

## 6. Money, units and rounding

- `Money` = `long centimes` + ISO-4217 currency. Arithmetic is integer-only; formatting is locale-aware.
- Ingredient base units: `G`, `ML`, `PIECE`. Display conversion (`g↔kg`, `ml↔L`) is presentation-only.
- Purchase quantity = `ceil(required / packSize) * packSize`, with an epsilon to avoid `ceil(2.0000001)`.
- Estimated cost = `packs * unitPrice`. Actual cost (shopping mode) replaces the estimate per item.
- Reserve buffer: default **8%** of budget, configurable, held back from optimization so real-world price drift doesn't break the plan.

## 7. Determinism and the AI boundary

```
AI proposes ──► JSON schema validation ──► business validation ──► deterministic costing ──► feasibility check
                                                                         │
                                                            reject + retry (≤2) or fallback planner
```

- AI output never contains trusted prices; any price field in a proposal is ignored.
- The same `OptimizationEngine` serves both AI-proposed plans (validated, repaired) and the offline fallback.
- Every accepted plan is reproducible from its inputs + seed (audit column `seed`).

## 8. Security model

- Password hashing: BCrypt (cost 12). Password policy enforced server-side.
- JWT access token 15 min; refresh token 30 days, rotated on use, stored hashed, revocable.
- Roles: `USER`, `ADMIN`. Method-level `@PreAuthorize` on admin and cross-household access.
- Ownership checks at the service layer (a user may only touch their household's data).
- Bean Validation on every request body; centralized error envelope without stack traces.
- Rate limiting: auth endpoints (per IP), AI endpoints (per user), price submissions (per user/IP).
- CORS allow-list from config; Helmet-equivalent headers; no secrets in the web bundle.
- AI: API key server-side only; prompts strip unnecessary PII; outputs treated as untrusted input.

## 9. Configuration

| Variable | Purpose | Default |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev`, `test`, `prod` | `dev` |
| `SPRING_DATASOURCE_URL` | JDBC URL | `jdbc:postgresql://localhost:5432/kouzina` |
| `SPRING_DATASOURCE_USERNAME` / `_PASSWORD` | DB credentials | `kouzina` / required |
| `JWT_SECRET` | signing key (dev HS256) | required, ≥32 bytes |
| `JWT_ACCESS_TTL` / `JWT_REFRESH_TTL` | token lifetimes | `15m` / `30d` |
| `CORS_ALLOWED_ORIGINS` | web origins | `http://localhost:4200` |
| `LLM_ENABLED` | enable AI proposals | `false` |
| `LLM_BASE_URL` | OpenAI-compatible endpoint | — |
| `LLM_API_KEY` | provider key | — |
| `LLM_MODEL` | model id | — |
| `LLM_TIMEOUT_MS` | request timeout | `20000` |
| `BUDGET_RESERVE_PERCENT` | default reserve | `8` |

## 10. Deployment topology

- `docker compose` for local: `db` (PostgreSQL 17) + `api` + `web`.
- Production reference: managed PostgreSQL, API container behind TLS-terminating proxy, static SPA on CDN, `/api` reverse-proxied. Health: `/actuator/health` (liveness/readiness separated).
- Migrations run on startup in dev; in prod via a dedicated job (`spring.flyway.enabled=false` in app, run `flyway migrate` before rollout).
