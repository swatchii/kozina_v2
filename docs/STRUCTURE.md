# Folder structure

## Root

```
Kozina v2/
├── apps/
│   ├── api/                     Spring Boot (Maven)
│   └── web/                     Angular 22
├── infra/
│   ├── docker-compose.yml       db + api + web
│   ├── .env.example
│   └── init/                    pg extensions, dev seed hooks
├── docs/
├── .github/workflows/           CI: api tests, web build, e2e
├── .editorconfig
└── README.md
```

## apps/api

```
apps/api/
├── pom.xml
├── mvnw / mvnw.cmd / .mvn/
└── src/
    ├── main/java/ma/kouzina/api/
    │   ├── KouzinaApplication.java
    │   ├── common/
    │   │   ├── money/Money.java, MoneyConverter.java
    │   │   ├── unit/Unit.java, UnitConverter.java
    │   │   ├── error/ApiError.java, ErrorCode.java, GlobalExceptionHandler.java
    │   │   └── web/PageResponse.java, IdempotencyService.java
    │   ├── config/
    │   │   ├── SecurityConfig.java, JwtProperties.java, CorsConfig.java
    │   │   ├── OpenApiConfig.java, RateLimitConfig.java, ClockConfig.java
    │   ├── security/
    │   │   ├── JwtService.java, JwtAuthenticationFilter.java
    │   │   ├── CurrentUser.java, Roles.java, HouseholdAccessGuard.java
    │   ├── auth/
    │   │   ├── AuthController.java, AuthService.java
    │   │   ├── RefreshToken.java (entity), RefreshTokenRepository.java
    │   │   └── dto/RegisterRequest.java, LoginRequest.java, TokenPair.java
    │   ├── user/            User, UserPreference, UserController, UserService, dto/
    │   ├── household/       Household, HouseholdMember, HouseholdController, HouseholdService
    │   ├── budget/          Budget, BudgetController, BudgetService, BudgetCalculator
    │   ├── catalog/         Ingredient, IngredientTranslation, Product, Store, ProductPrice,
    │   │                    CatalogController, PriceController, PriceService, PriceModerationService
    │   ├── recipe/          Recipe, RecipeIngredient, RecipeStep, RecipeController, RecipeService
    │   ├── plan/            MealPlan, Meal, PlanController, PlannerService, MealReplacementService
    │   ├── shopping/        ShoppingList, ShoppingListItem, ShoppingListController, ShoppingListService
    │   ├── pantry/          PantryItem, PantryController, PantryService, ExpirySuggestionService
    │   ├── optimization/    OptimizationEngine, CostModel, CandidateSelector,
    │   │                    SubstitutionGraph, PlanValidator, PlanResult, Warning
    │   ├── ai/              LlmClient, OpenAiCompatibleClient, DisabledLlmClient,
    │   │                    PromptRegistry, PlanProposalValidator, AiPlanService, AiJob
    │   ├── analytics/       AnalyticsController, AnalyticsService
    │   └── admin/           AdminPriceController, AdminCatalogController, AdminUserController
    ├── main/resources/
    │   ├── application.yml, application-dev.yml, application-prod.yml
    │   ├── db/migration/V1__baseline.sql, V2__seed_catalog.sql, ...
    │   ├── ai/plan-proposal.schema.json, prompts/*.txt
    │   └── messages/ (validation messages fr/ar/en)
    └── test/java/ma/kouzina/api/
        ├── optimization/    CostModelTest, OptimizationEnginePropertyTest, Fixtures
        ├── budget/          BudgetCalculatorTest
        ├── auth/            AuthIntegrationTest
        ├── plan/            PlanApiIntegrationTest (Testcontainers PG)
        └── catalog/         PriceModerationTest
```

## apps/web

```
apps/web/
├── angular.json, package.json, tailwind.config.ts
└── src/
    ├── main.ts, styles.css, index.html
    ├── app/
    │   ├── app.config.ts, app.routes.ts, app.component.ts
    │   ├── core/
    │   │   ├── auth/  auth.service.ts, auth.guard.ts, jwt.interceptor.ts, role.guard.ts
    │   │   ├── api/   api-client.ts, error-handler.ts, money.ts
    │   │   ├── i18n/  i18n.service.ts, translate.pipe.ts, rtl.directive.ts
    │   │   └── models/  (generated from OpenAPI)
    │   ├── shared/     ui/ button, card, field, modal, chart, empty-state, skeleton
    │   ├── features/
    │   │   ├── landing/
    │   │   ├── auth/          login, register
    │   │   ├── onboarding/    budget-wizard (multi-step reactive form)
    │   │   ├── dashboard/
    │   │   ├── planner/       week-grid, meal-card, meal-detail
    │   │   ├── recipes/       list, detail
    │   │   ├── shopping/      list, shopping-mode
    │   │   ├── pantry/
    │   │   ├── analytics/
    │   │   ├── settings/
    │   │   └── admin/
    │   └── layout/     shell, sidebar, mobile-nav
    └── assets/i18n/fr.json, ar.json, en.json
```

Feature routes are lazy-loaded; `core` is provided once; `shared` has no feature imports (dependency rule enforced by review).
