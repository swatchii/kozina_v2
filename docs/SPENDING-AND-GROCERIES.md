# Actual spending and meal-linked groceries

This change combines upstream `f08df367b3d48bdc3b94c3533abc878226384a7e` with the local PWA, community challenges, security upgrades and sandbox marketplace. Upstream migrations V13–V16 remain unchanged. The previously unpublished local migrations move to V17–V19; V20 introduces actual spending and plan-linked baskets. Run a clean Maven build after renaming resources so old compiled migration names cannot remain in `target/classes`.

## Actual spending

`SpendingController → SpendingService → SpendingRepository` records actual, explicitly confirmed purchases. The input includes total paid in integer centimes, quantity in the item's base unit, purchase date and a UUID idempotency key. Currency, household and origin are resolved on the server. Shopping and dining estimates, shopping checkboxes, and sandbox payment approvals never create actual spending by themselves.

The append-only purchase ledger survives plan regeneration, portion changes and deletion of generated shopping rows. Shopping sources use the stable shopping-list/ingredient pair, with custom-item IDs for extras. Dining sources use plan/date/slot/position. Multiple partial purchases sum quantities and actual amounts. A repeated identical request returns the same receipt; conflicting key reuse is rejected. Corrections void a receipt without destroying the original record. Retrying a voided receipt does not reactivate it.

Budget summaries aggregate non-voided expenses for that household, matching currency and inclusive budget dates. Purchase dates use the server’s Africa/Casablanca calendar and future dates are rejected. The purchase dialog retrieves its default and maximum date from `/api/v1/spending-context`, preventing browser timezone databases from shifting purchases across budget boundaries. Actual overspending remains visible as a negative remaining balance. Existing checkboxes with no recorded amount are reported as `unconfirmedPurchases`; they are never valued at an invented actual cost.

Shopping lists expose the actual paid total, purchased quantities, outstanding quantities and active receipts in addition to the original whole-basket estimate. Purchased quantities are credited against what the meals actually require, not against unused pack remainders. The original pack-rounded estimate remains visible separately; pantry inventory remains separately managed. Recording a purchase is not a card payment or an order to a merchant.

## Groceries follow the meal plan

`POST /api/v1/grocery-baskets/generate` now requires `mealPlanId`. Membership is checked, and a locked create-or-reuse operation creates one basket view per user and plan. A linked basket reads its current contents from the canonical shopping list: required per-serving quantities × actual meal servings, minus usable pantry, rounded to purchasable packs. It does not fill unused budget with unrelated products.

Changing meal portions or recipes refreshes the same basket on its next read. Restaurant slots do not contribute home-cooking ingredients. The response includes dates/days, home meal count, total home portions, ingredient-to-meal references and actual recorded spending. Missing prices remain explicit, so a partial total cannot establish budget feasibility. The grocery allowance excludes the plan's reserve and estimated dining-out allocation.

Required ingredients cannot be removed or manually reduced independently of the meal plan. Change meals/portions in the planner, or add true extra items in the shopping list. Legacy standalone baskets remain readable through the API, while all new generation requires a plan. Mixed home/restaurant plans support portion changes and regeneration without dereferencing a missing restaurant recipe. Combined grocery/dining totals are checked against the plan allowance.

## Local validation and data

The combined application is reviewed in a separate Docker Compose project/database. Existing review database volumes are preserved; no applied migration history is rewritten. Never point the renumbered local changes at the old review schema without a deliberate data migration.

Start the isolated preview with `docker compose --env-file infra/review.env -p kouzina-combined-review -f infra/docker-compose.yml up -d --build --wait`. Web: `http://localhost:4201`; API: `http://localhost:8081`. Register a new local account. New usable meal estimates require real approved price observations; the test fixture is not a live price feed.

The backend suite uses rolled-back test-only prices. Browser tests require `apps/web/e2e/fixtures/prices.sql` in an isolated, disposable database; CI loads it explicitly. Those rows are tagged `SYNTHETIC_E2E_COMBINED_ONLY` and must not be imported into a production catalog. After local browser validation, remove those tagged price rows. The application does not seed fabricated approved retailer prices during normal startup.

New validation covers exact meal quantities, portion changes, basket reuse, household isolation, integer amount validation, purchase-date boundaries, idempotency, partial purchases, corrections, retained spending after regeneration, unconfirmed legacy purchases, and mixed dining plans. Browser checks cover the linked basket, manual actual-purchase dialog, budget update and correction in desktop Chromium, Android emulation and iPhone WebKit emulation.

The optimizer precomputes immutable recipe-name, base-dish and breakfast-type features once per solve. Trial scoring reuses them without changing objectives or golden outputs; the existing warm-JVM 300 ms gate remains unchanged. Planner links also preserve the selected plan ID when navigating from its grocery basket.
