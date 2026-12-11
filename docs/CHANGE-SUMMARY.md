# Contribution and release guide

This branch extends `main` at **`f08df367b3d48bdc3b94c3533abc878226384a7e`** (`feat: improve Kozina grocery planning and meal budgeting`). The remote main was fetched again before preparing the contribution. Its restaurant search, student planning, grocery/catalogue assets, shopping extras, and published migrations V1–V16 are preserved.

The practical change is that a household can choose meals within its criteria, see the exact groceries for its portions, and track what it actually paid. The same responsive web app is installable on desktop, Android and iPhone. Community challenges and clearly labelled sandbox meal comparisons support discovery; paid orders and payment processing are not live.

## Changes compared with main

| Area | Previous behavior on main | Behavior on this branch |
|---|---|---|
| Actual budget spending | Actual spending remained a stub; checked items could not establish the amount paid. | Explicit purchase receipts update the household budget in integer MAD centimes. Partial purchases, identical-request retries and auditable corrections are supported. |
| Grocery baskets | Standalone budget baskets could include products unrelated to selected meals. | New baskets require a meal plan and project its canonical shopping list, actual portions, pantry deductions and pack rounding. One basket is reused per user/plan. |
| Portion/recipe edits | A separate basket could become disconnected from the plan; mixed dining slots could lack a recipe. | The same linked basket reflects meal changes on read. Mixed home/restaurant plans regenerate and change portions safely. Restaurant slots do not add home-cooking ingredients. |
| Grocery completion | Rounded package quantities and checkbox state were insufficient evidence of a real purchase. | Bought quantities count toward net meal requirements. Estimates remain separate from actual paid totals, and legacy checked purchases without amounts are flagged. |
| Meal decision flow | Weekly planning and restaurant discovery existed as separate features. | A new single-meal comparison ranks feasible cook/ingredient-delivery/prepared-meal choices by budget, portions, time, dietary constraints, distance and composition similarity. Casablanca merchants, delivery and checkout are explicit test fixtures. |
| Community | No community recipe challenge flow. | Users publish recipes with ingredients, steps and optional allowlisted video links. Other cooks submit/update one rating and actual cooking-cost report per challenge. Owner/admin removal and household/user access checks are enforced. |
| Web/mobile UX | Responsive Angular screens without the new installation and community flows. | Updated landing, dashboard and navigation; PWA installation guidance; offline app shell; French/Arabic/English labels and RTL; accessible purchase forms and responsive comparison screens. |
| Food data | No read-only packaged-food comparison widget. | Barcode lookup uses Open Food Facts v3.6; Open Prices observations are filtered to Morocco, MAD and the last 90 days. Sources, licences, dates, units, conditions, unknowns and outages are visible. |
| Runtime/security | Spring Boot 3.5-era dependencies and older container/runtime defaults. | Spring Boot 4.1.3/Java 21, Springdoc 3.1.1, updated pinned dependency resolution, Node 22 tooling, bounded authenticated writes/reads, same-origin token forwarding, CSP/security headers and non-root/read-only containers. |
| Verification | Existing unit/integration coverage. | Additional domain, API authorization, amount/quantity/date/idempotency, provider-contract, frontend, mobile/browser and accessibility checks; Docker test database; dependency/OS scanning in CI. |

### Important behavior boundaries

* Only an explicit actual-purchase entry creates an expense. Estimated basket/menu prices, shopping checkboxes, community cooking-cost reports and sandbox payment approvals do not become actual spending automatically.
* The receipt ledger uses stable origin keys rather than generated row IDs, so spending survives regeneration. Identical idempotency keys return the same result; conflicting reuse is rejected. A correction voids the receipt and retains the history.
* Grocery requirements are recipe quantity per serving × selected portions, minus usable matching-unit pantry stock, then rounded to purchasable packs. Missing prices are explicit; a partial total is not proof that a plan fits its budget. Meal ingredients are changed through the plan, while shopping extras remain separate.
* Purchase dates use the server's Africa/Casablanca calendar through `/api/v1/spending-context`. Future dates are rejected; budget totals include matching household/currency/date-range expenses. Overspending remains visible.
* Meal comparison is finite enumeration and weighted ranking over the available catalogue snapshot. The weekly planner remains a deterministic greedy/local-search heuristic. Similarity is a composition heuristic, not nutritional equivalence or a global optimum over all real-world meals. Recipe soaking and merchant cross-contact limitations remain documented.

## Architecture and migrations

New modules keep HTTP validation, transactional application services, persistence and domain policy separate. Community writes use parameterized SQL and batched recipe lines; receipt and checkout writes enforce ownership, idempotency and database constraints. Recipe/pantry reads are batched. The frontend uses typed clients, lazy routes, OnPush components, tracked lists and cancellable requests. Private API responses are excluded from service-worker caching.

The optimizer caches immutable recipe-name/base-dish/breakfast features per solve to avoid repeated normalization during trial scoring. Objectives, deterministic tie-breaking and golden outputs are unchanged.

Published migrations **V1–V16 are unchanged**. This branch adds:

| Migration | Purpose |
|---|---|
| V17 | Community recipes, ingredient lines, trial reports, constraints and search/feed indexes. |
| V18 | Private sandbox quotes/orders, immutable snapshots and indexed ownership/expiry/idempotency. |
| V19 | Correct the shrimp/crustacean allergen seed association. |
| V20 | Durable actual-expense ledger and meal-plan linkage/uniqueness for grocery baskets. |

The formerly unpublished local V13–V15 migrations were renumbered to V17–V19 to preserve upstream history. A database that already applied those earlier local versions needs a deliberate migration plan or a separate fresh review database. Do not rewrite an applied migration's checksum or delete application data to bypass Flyway validation. A clean Maven build removes stale compiled migration resources after renaming.

Detailed module documentation: [community/PWA/security](COMMUNITY.md), [meal decisions and sandbox checkout](MEAL-DECISIONS.md), [actual spending and linked groceries](SPENDING-AND-GROCERIES.md), [free food data](FREE-FOOD-DATA.md).

## Local review

From the repository root, with Docker Desktop's Linux engine running:

```sh
docker compose --env-file infra/review.env -p kouzina-combined-review -f infra/docker-compose.yml up -d --build --wait
```

Open `http://localhost:4201` (API `http://localhost:8081`). The separate project/volume preserves an existing default preview. Register or use a local account. Normal startup intentionally supplies **no fabricated approved prices**; useful priced plans require genuine reported and approved observations.

`FOOD_DATA_ENVIRONMENT=production` enables the two read-only, keyless public sources. `staging` labels test-host responses; `disabled` prevents those calls. Each provider has a bounded cache, a shared per-instance rolling budget of 12 upstream requests/minute, timeouts, a 512 KiB body cap and backoff. Browser JWTs, household information and receipts are not forwarded to providers. External observations stay outside approved prices and actual expenses.

Docker Compose explicitly opts into `MARKETPLACE_MODE=sandbox` for local review. The application's unconfigured mode is disabled. A sandbox approval never charges a card, orders food or dispatches a courier.

## Validation

The following results are recorded from the local Docker review before publication; the final publication edits only improve documentation, ignore generated test output and correct CI image lookup.

| Check | Result and scope |
|---|---|
| Backend functional tests | **129 passed**, including 18 food-data tests, against Java 21/PostgreSQL 17. |
| Optimizer performance | The unchanged 300 ms gate measured **465 ms** in the full run, then passed below 300 ms in an isolated run with the two local previews paused. Previews were resumed. Threshold and warmup count were not changed. This is a known sensitivity to load. |
| Frontend | **27 tests passed** and the production Angular build passed. |
| Browser/device checks | **15 checks verified**: 12 existing regressions, plus three new lookup tests after fixing service-worker interception and opening the mobile language menu. Desktop Chromium, Pixel 7 emulation and iPhone WebKit emulation; includes exercised-screen axe checks, PWA/offline shell, RTL, recipe reports, sandbox checkout, portions, spending and corrections. |
| Docker | API, web and PostgreSQL images built; all three preview services healthy. |
| Known-advisory baseline | Resolved Java manifest and API/web OS scans had zero HIGH/CRITICAL findings; npm audit had zero known findings at that scan. The subsequent food API change added no dependencies. This is not a full penetration test or an evergreen security guarantee. |
| Live external reads | Open Prices production responded with no recent Moroccan MAD prices for sample barcode `3017620422003`. Open Food Facts staging returned v3.6 nutrition; production reads from this machine timed out for multiple products/formats, and the UI reports unavailable. Production food lookup has not been verified working from this installation. |
| Test data | 85 tagged temporary browser price rows were removed; zero remain. User-created data and existing preview volumes were preserved. Generated screenshots/traces remain outside the source commit. |

The complete backend run initially reported one timing failure; final results combine that functional run with the isolated timing check. Browser results likewise include targeted reruns of corrected test setup. Do not describe either as a single flawless full-suite run.

Useful repeat commands (Node 22 for web commands):

```sh
docker compose -p kouzina-review-tests -f infra/docker-compose.test.yml run --rm api-tests
```

From `apps/web`:

```sh
npm ci
npm run build
npm test -- --watch=false
npx playwright install chromium webkit
npm run test:e2e
```

Planner browser tests need `apps/web/e2e/fixtures/prices.sql` **only in a disposable test database**, with its tagged rows removed afterward. CI loads this fixture explicitly. The food-data browser test blocks service workers only in its own test context so synthetic response interception is reliable; other tests exercise the real PWA worker. CI names its Compose project explicitly and scans built image tags before containers exist. Hosting defaults, credentials and real merchant configuration are not published by CI.

## Required before a production launch

1. **Reliable Casablanca data:** obtain approved local ingredient/pack prices and merchant menu composition, allergens, stock, timestamps, fees, opening hours and delivery coverage through agreements. Free community observations are informative and cannot establish a live offer or checkout availability.
2. **Real ordering and payments:** onboard a provider that supports a Moroccan business and the intended multi-merchant model. Implement tokenized/hosted payment, signed replay-protected webhooks, refunds, reconciliation, stock reservation and an outbox/dispatch state machine. Replace the sandbox adapter only after those flows are reviewed and tested.
3. **Deployment controls:** supply real secrets outside Git, HTTPS, appropriate allowed origins, monitoring, backups, migration rehearsal, and retention/purge rules for quotes, receipts and user content. Validate account recovery and operational support before charging users.
4. **Public-service terms and scaling:** complete Open Food Facts app-identification/registration guidance, resolve the observed production connectivity issue, retain ODbL/source attribution and review obligations before any persistent database combination. Introduce shared caches/limiters before multiple API replicas. Review the inherited OSM/Nominatim integration's separate quota and privacy requirements before broad traffic; food-data limits do not cover it.
5. **Release assurance:** migrate the deprecated Jackson 2 compatibility bridge to Jackson 3 in a separate compatibility change, profile the planner under representative concurrent load, test physical Android/iPhone installation, and establish community abuse-report/moderation procedures. Automated checks cover the exercised flows; they do not certify every legacy endpoint or accessibility scenario.

AI-generated meal proposals, advanced analytics, production merchant fulfillment, live payment processing and native app-store packages remain future work. The current installable web app and deterministic planner do not require an LLM or a paid external API.
