# Kouzina — AI grocery budget & meal planner (Morocco)

Production-oriented rebuild: **Angular 22** frontend, **Spring Boot (Java 21)** API, **PostgreSQL + Flyway**, JWT auth, deterministic budget engine, and an LLM layer that can never invent prices.

The product answers one question honestly:

> "I have X dirhams and Y days for Z people — what do I buy, what do I cook, and does it actually fit?"

## Status

| Phase | Scope | State |
|---|---|---|
| 0 | Architecture, schema, API contract, engine design | ✅ designed (`docs/`) |
| 1 | Foundation: repo, Spring Boot, Angular, PostgreSQL, auth | in progress |
| 2 | Catalog: ingredients, products, stores, prices, pantry, budgets | planned |
| 3 | Meal planning: recipes, plans, grocery list | planned |
| 4 | Budget intelligence: optimizer, substitutions, waste | planned |
| 5 | AI integration: structured proposals + validation + fallback | planned |
| 6 | UI & analytics: dashboard, shopping mode, i18n/RTL | planned |
| 7 | Testing, security, deployment | planned |

## Repository layout

```
apps/
  api/      Spring Boot (Java 21, Maven) — REST, JWT, JPA, Flyway
  web/      Angular 22 + Tailwind — SPA, i18n fr/ar/en, RTL
infra/      docker-compose, Postgres, env templates
docs/       architecture, database, API, budget engine, AI strategy, roadmap
```

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Database schema](docs/DATABASE.md)
- [REST API](docs/API.md)
- [Budget optimization engine](docs/BUDGET-ENGINE.md)
- [AI strategy](docs/AI-STRATEGY.md)
- [Roadmap](docs/ROADMAP.md)

## Principles

1. **The backend is the source of truth.** Prices, quantities, totals and budget feasibility are computed server-side in integer centimes. The AI only *proposes*.
2. **No invented prices.** Every price carries a source and a verification level; unknown prices are labelled, never fabricated.
3. **Deterministic fallback.** If the LLM is unavailable, the planner still produces a valid, budget-feasible plan.
4. **Fail closed.** Ambiguous input or unparseable AI output is rejected with an explicit error, not guessed.
5. **Localized by design.** Country, currency, units and language are configuration, not hardcoded assumptions.

## Local development (target)

```bash
# 1. database + api
docker compose -f infra/docker-compose.yml up -d db
cd apps/api && ./mvnw spring-boot:run

# 2. web
cd apps/web && npm ci && npm start
```

Without Docker: point `SPRING_DATASOURCE_URL` at a local PostgreSQL 17 instance and run the same commands.
