# Meal decisions and sandbox checkout

Open `/app/meals` in the installable web app. Local Docker Compose explicitly sets `MARKETPLACE_MODE=sandbox`; application configuration otherwise defaults to `disabled`. Casablanca fixtures have imaginary merchants, amounts, stock, coordinates and delivery estimates. They are isolated from `product_prices` and the weekly planner's approved price observations. No real order, payment or dispatch occurs.

## Decision model

This is a **single-meal finite discrete optimization**. The decision variable selects one recipe/fulfilment/merchant combination for the requested number of portions. Every candidate is enumerated before ranking, then hard constraints eliminate incompatible dietary tags, allergens, ingredient exclusions, protein groups, minimum vegetable grams, distance, stock, incomplete basket prices, preparation/cooking time, total time to eat and budget. Restaurant compositions must independently pass the same dietary and ingredient checks. Optional ingredients are included conservatively.

Ingredient quantities are per portion in catalog base units. For each ingredient, purchase packs are `ceil(max(0, quantity × portions − usable pantry) / pack size)`. Each grocery basket must be complete at one merchant. Only unexpired pantry entries in the matching base unit are deducted, after checking household membership. Empty delivery baskets are omitted. All totals use integer MAD centimes with checked arithmetic, including delivery and service fees. Prepared meals use menu price × portions plus fees. Restaurant stock is portions; grocery stock is packs.

For each feasible option, minimize:

`wCost × total / budget + wTime × readyMinutes / timeLimit + wSimilarity × (1 − similarity / 100) + wDistance × distance / radius`.

| Preference | Cost | Time | Similarity | Distance |
|---|---:|---:|---:|---:|
| Balanced | 40% | 30% | 25% | 5% |
| Favor cost | 75% | 10% | 10% | 5% |
| Favor speed | 10% | 75% | 10% | 5% |
| Favor proximity | 20% | 15% | 20% | 45% |

Similarity is exact recipe identity (100%), otherwise ingredient-code Jaccard overlap (65%), matching main protein group (20%) and cuisine (15%). Candidates below 50% similarity are omitted; unknown (NONE) protein groups do not count as matching protein. This is a transparent composition heuristic, **not nutritional equivalence**. Protein groups and vegetable grams use existing catalog rules; no calorie or protein-gram values are invented. The optimum is only for this catalog snapshot and these weights. The separate weekly planner remains a greedy/local-search heuristic. This separation of feasibility and objective follows standard [constraint optimization concepts](https://developers.google.com/optimization/cp/).

Pareto flags compare cost, time, similarity and distance. Ties resolve by total and stable option key. The response shows up to eight recipes, one best home-cooking option, one best ingredient-delivery option, and up to three prepared-meal alternatives per recipe: best weighted score, nearest feasible restaurant, and closest available recipe match (duplicates collapse). Selection and quote revalidation run over the full result, not just the first eight recipes. Minimum-budget feedback considers only options satisfying the other constraints.

Home cooking time excludes grocery travel. Ingredient delivery time is delivery plus recipe preparation/cooking. Some original recipes require advance soaking not reflected in their numeric cooking times; instructions and this limitation are visible. Distances are Haversine straight-line distances from a user-selected Casablanca district reference point, not live GPS or routing. Allergen metadata does not establish merchant cross-contact controls. A migration corrects the original seed's missing shrimp/crustacean association.

## Boundaries and storage

`MealDecisionController → MealDecisionService → MealDecisionEngine` separates HTTP validation, batched catalog/pantry loading and pure decision logic. Existing recipe relationships use Hibernate batch fetching (50), avoiding one query per recipe. `MerchantProvider.snapshot` batches marketplace data behind a provider interface. `SandboxMerchantProvider` is explicitly activated; the disabled adapter returns unavailable data without inventing fallback prices. Frontend uses a lazy route, OnPush, tracked lists, expandable basket details, bounded results and cancellable comparisons. API responses carry `Cache-Control: no-store`; the PWA does not cache API calls.

Checkout is `Controller → CheckoutService → CheckoutRepository` with a `PaymentGateway` boundary. Only criteria, recipe ID and option key come from the client. Prices, fees and totals are recalculated by the server. Quotes expire after five minutes; checkout locks the user's row, checks ownership and database expiry, checks single use, reloads requirements/stock/prices and rejects changed offers. Unique constraints enforce one order per quote and one request per user/idempotency key. Repeated identical requests return the persisted result, including after expiry; conflicting reuse returns 409. Payment retries in the UI preserve the exact original request. Approved and declined sandbox outcomes are recorded. Order history is private and bounded to 20 entries. Quotes have a per-user cap of 20 active records and write endpoints share the bounded rate limiter. User/expiry and user/history indexes support these lookups.

`V18` stores immutable JSON snapshots plus indexed relational ownership, expiry, status and amounts. Order snapshots preserve quote pricing. Sandbox records are disposable local test data; before a public pilot, establish retention and a scheduled purge of expired, unreferenced quotes. No PAN, CVV, real address, payment secret or merchant token is accepted or stored.

## Live integration work

Live ordering remains disabled. A production provider needs merchant agreements and verified menu composition, allergens, portion/pack stock, coordinates, timestamps, fee rules, opening hours and delivery coverage. Implement bounded batch fetching, strict response validation, short timeouts, HTTPS host allowlists, provider rate limits/circuit breaking and quote/stock reservations. A missing feed must fail closed. Do not send bearer tokens or user locations from the browser to arbitrary merchant endpoints.

Select a Moroccan payment provider and provision its sandbox account before implementing hosted/tokenized checkout. For example, [CMI's merchant offering](https://www.cmi.co.ma/fr/solutions-paiement-ecommerce) documents an e-commerce payment platform and strong cardholder authentication. Provider onboarding, credentials and current API contracts are required; no undocumented PSP API has been fabricated here. A live adapter must use server-owned idempotent payment intents, signed webhook verification with replay protection, reconciliation and a transactional outbox for merchant dispatch. Client-submitted success flags must never approve a real payment. The current DB statuses and gateway are deliberately sandbox-only and require a separate reviewed migration/state machine before live use.

## Validation

Engine unit tests exercise hard constraints, pack rounding, pantry deductions, fees, stock, missing prices, distance, deterministic ranking and unavailable feeds. Checkout integration tests exercise auth, ownership, amount tampering, expiry, repeat requests, conflicting keys, quote single use and declined payments. Checkout unit tests check stale/unavailable offers and the live-payment guard. Frontend tests check centime conversion, requirements, cancellation, exact payment retries and FR/AR/EN coverage. Playwright exercises the full Docker stack in desktop Chromium, Android emulation and iPhone WebKit emulation, including accessible forms/results, recipe instructions, both payment outcomes, persisted history and RTL.
