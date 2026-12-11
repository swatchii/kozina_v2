# Free food data for Morocco

Kouzina reads two official public APIs without payment accounts or private API keys:

* [Open Food Facts v3.6](https://openfoodfacts.github.io/openfoodfacts-server/api/): packaged-food barcode lookup, declared ingredients, reported allergens/traces and nutrition with the provider's measurement basis, preparation, units and modifiers.
* [Open Prices](https://prices.openfoodfacts.org/api/docs): up to ten recent community observations for that exact barcode, filtered to Morocco (`ma`), Moroccan dirhams (`MAD`) and the last 90 days. No foreign-currency conversion or inferred price is substituted for missing coverage.

Open **Catalogue → Check a packaged product** or follow the link from Groceries. Type/paste an 8, 12, 13 or 14 digit barcode, preserving leading zeros. Both web and installable mobile PWA use the same authenticated API. No external request is made while typing or on page load. Changing language refreshes the selected barcode in French, Arabic or English where the source supplies it.

## Accounting and data quality

This lookup is an informational comparison. It does not import provider products into our ingredient catalogue, approve price entries, change the optimizer's estimates, link packaged products to recipes automatically, or record purchases. Our verified local ingredient/portion pipeline and explicit actual-spending ledger remain authoritative. External observations lack guaranteed current availability, pack equivalence, stock and delivery fees. Each observation shows its basis (item/kg/litre/unknown), location, date, older-than-30-days flag and any discount condition. Empty coverage is distinguished from provider failure and rate limiting.

Nutrition uses the current `nutrition.aggregated_set` structure from v3.6. Unknown values remain absent, declared zero remains zero, and values for a serving or unknown preparation are not relabelled as 100 g. Information is community-supplied; the package label remains necessary, especially for allergies. We display no product images and publish no user receipts to external services.

## Licence and attribution

The [Open Food Facts database](https://openfoodfacts.github.io/documentation/docs/Product-Opener/api/tutorials/license-be-on-the-legal-side/) and [Open Prices data](https://github.com/openfoodfacts/open-prices/blob/main/docs/guides/data.md) carry ODbL obligations, including attribution and share-alike for covered database reuse. Each result links to its source and [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Shop-location information also credits [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Individual OFF contents have the Database Contents License; product images have separate licences and are not included here.

Provider data remain a separately attributed, read-only view with a temporary in-memory cache. We do not merge them into proprietary merchant feeds or private household data. Any future persistent import, combination or redistribution must preserve provenance and meet the applicable database-licence obligations; separating tables alone is not a licence exemption. Source datasets remain available through the linked providers. Follow OFF's published app-identification/registration guidance before public launch; this local integration identifies the project using its GitHub contact URL.

## Reliability, security and cost

* No paid provider, card capture, third-party writes, scraping or user account creation is involved.
* Browser calls stay on the same origin; only the backend contacts fixed HTTPS provider hosts. No arbitrary upstream URL can be supplied. Redirects are refused. JWTs, household IDs and personal receipts are not forwarded.
* The backend sends an identifying `User-Agent`, uses a three-second connect timeout, six-second request deadline, and a 512 KiB response cap.
* Independent caches hold at most 256 entries per provider: products for 24 hours, absent products for ten minutes, prices for one hour. Concurrent identical misses are coalesced.
* Each provider has a rolling limit of **12 upstream calls/minute across all users of one instance**, below OFF's documented 15 product reads/minute. Cached reads remain available during provider throttling. Outages back off for a minute; HTTP 429/503 `Retry-After` is respected up to seven days. No automatic retry loop.
* Authenticated food-data routes additionally allow 30 requests/minute per user. Multiple API replicas need a shared limiter/cache before scaling traffic; these limits are per process.
* Free public services offer no availability SLA. Missing data and outages do not block existing meal planning or purchase recording.

## Configuration and validation

`FOOD_DATA_ENVIRONMENT=production` is the default and needs no key. `staging` uses the providers' official test hosts, adding OFF's documented public staging Basic credentials only to OFF. The UI labels staging responses. `disabled` switches off external calls. Docker Compose forwards this setting. No endpoint is user-configurable.

API routes (authentication required):

```
GET /api/v1/food-data/products/{barcode}?locale=fr
GET /api/v1/food-data/products/{barcode}/prices
```

Each returns `status`, optional `data`, `source`, `fetchedAt` when successfully fetched, and `cached`. Provider outcomes use `AVAILABLE`, `NOT_FOUND`, `UNAVAILABLE`, `RATE_LIMITED`, or `DISABLED`; request/authentication errors remain normal HTTP 4xx. Browser responses use `Cache-Control: no-store`; the bounded server cache is shared only for public data.

Backend tests use local HTTP fixtures and a mocked provider boundary, never public service capacity. They exercise the v3.6 schema, exact centimes, filtering, unknowns, input validation, request coalescing, rate windows, expiry, Retry-After, response limits, redirects and authentication. Frontend/browser fixtures are labelled synthetic and exercise rendering, missing coverage, failures, cancellation, attribution, accessibility, mobile layouts and Arabic RTL. No synthetic prices are inserted into the normal application catalogue.

The existing upstream OSM restaurant search is separate. NAPS/Payzone, Google Maps, USDA keys, merchant order APIs and Glovo partner access are not activated by this change.

### Local live-provider check

During this local review, Open Prices production responded with an empty Morocco/MAD observation list for the sample barcode `3017620422003`. Open Food Facts staging returned the current v3.6 nutrition schema, but production reads timed out from this machine for two products, including minimal-field requests and both documented URL formats. The local app consequently reports `UNAVAILABLE` for that provider while keeping price lookup and core budgeting usable. This is an external-connectivity limitation, not a claim that the production provider works from this installation. No alternative data, staging records or invented prices are silently substituted into production responses.
