# Community kitchen and mobile web

## Product and inspiration

Kouzina remains a Morocco-first grocery budget planner. The new community kitchen lets authenticated cooks publish a recipe challenge, then try another cook's recipe and report a rating, actual total cost, number of servings, notes and an optional video link.

Inspiration reviewed on 2026-12-10:

- [Cookpad](https://blog.cookpad.com/uk/getting-started-on-cookpad/): cook another person's recipe and share the outcome.
- [Samsung Food](https://app.samsungfood.com/): recipe discovery, community sections and planning entry points.
- [SideChef](https://www.sidechef.com/): a guided recipe-to-cooking flow.

The interface and artwork are original. No competitor recipes, photos, ratings or prices are copied. Home recipe photography uses the existing local assets and displays their source and licence.

## Boundaries and contracts

- Controller: authenticated principal, validated request DTOs and HTTP semantics.
- Service: transaction boundary, author/admin removal and prevention of self-rating.
- Repository: parameterized SQL, projection reads, bounded paging and batched recipe line inserts.
- Domain policy: plain text and allowlisted HTTPS video links. Videos are links, never server-fetched or embedded.
- Frontend: typed API service and models; separate feed, editor and detail pages; reusable card; cancellable search; OnPush rendering and stable list keys.

`GET /api/v1/challenges` accepts `q` (up to 80 characters), `page` (0–1000), `size` (1–24) and optional `maxCostPerServingCentimes`.
`POST /api/v1/challenges` publishes a recipe. `GET /{id}` loads its instructions, summary, first 12 reports and the caller's report.
`GET /{id}/trials` pages through further reports. `PUT /{id}/trial` atomically inserts or updates the caller's single report. `DELETE /{id}` hides a challenge for its owner or an admin.

Money is integer MAD centimes. Targets are author estimates; report costs are self-reported. Neither enters `product_prices` or affects the deterministic planner. Average cost per serving is calculated by the database from each report's total and serving count. No reports is `null`, distinct from a reported zero cost.

Flyway V17 adds normalized recipe lines and reports, foreign keys, database range checks, one report per cook/challenge, feed indexes and a PostgreSQL GIN text-search index. Feed scores are aggregated for the selected page without loading entity graphs. Database constraints and an atomic PostgreSQL upsert prevent duplicate reports under concurrent requests.

## Security and deployment

Review references: [OWASP REST Security](https://cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html) and [Angular service workers](https://angular.dev/ecosystem/service-workers/getting-started).

JWTs are attached only to relative `/api/v1/` calls. A failed business request after successful token refresh no longer clears the session. Rich HTML is not accepted; Angular interpolation escapes community content. External video links require HTTPS, an explicit YouTube/Vimeo host and no credentials, fragment or custom port. Links use `noopener noreferrer nofollow`.

New write endpoints have a 20/minute per-user limiter; auth writes have a 60/minute per-address limiter. The limiter is bounded to 8192 active keys and fails closed when full. **It is per instance**: use a shared limiter/gateway before deploying multiple API replicas. The reverse proxy overwrites forwarded client addresses. Container ports bind to localhost for local development.

Nginx enforces a 128 KiB request body limit (enough for the bounded DTO in UTF-8), a same-origin content security policy and security headers. Angular currently requires inline component styles, so `style-src 'unsafe-inline'` is retained; scripts remain same-origin. Critical-CSS inlining is disabled so stylesheet loading does not require inline JavaScript. TLS termination remains a production deployment requirement. The Nginx image is updated from 1.27 to 1.30.9. API and web containers run without root, with dropped capabilities, a read-only filesystem and writable temporary storage. Runtime package upgrades apply available Alpine security patches during image builds.

The dependency audit found vulnerable inherited Jackson, Tomcat, PostgreSQL JDBC and Spring versions. The API is upgraded from Spring Boot 3.5.16 to 4.1.3 with Springdoc 3.1.1 and the modular MVC/Flyway/test starters. Jackson 2.21.7 is temporarily retained through Boot's official Jackson 2 compatibility module and preferred HTTP converter so stored planner JSON and existing response formats remain compatible. **This bridge is deprecated upstream**; migrate to Jackson 3 before removing it in a later change. `spring.jackson2` owns its explicit configuration. Framework and security components use the supported 7.x generation.

Security verification uses `npm audit`, abuse/authorization regression tests, a CycloneDX manifest of Maven's resolved runtime dependencies and Trivy scans of that manifest plus container OS packages. The scanner's Java artifact-index download is not required for the explicit Maven manifest. OS and Java dependency coverage are reported separately. Scans are evidence about known issues at scan time, not a penetration-test certification.

Community content is published immediately. Owners and admins can remove it. Automated content moderation, abuse reporting, image uploads, receipts, social profiles and native app-store packaging are outside this increment. Do not describe the checks as a complete penetration test or a guarantee that the entire legacy application has no vulnerabilities.

## PWA

Desktop, Android and iPhone share the responsive Angular app, safe-area navigation and French/Arabic/English translations. Android/desktop installation is offered when supported; the menu explains iPhone's Add to Home Screen flow. HTTPS is required outside localhost.

The service worker caches the app shell and lazily caches local recipe images. **API responses, tokens and user data are never cached by the worker.** Offline writes are not queued or replayed. Reconnect to fetch private data or save changes. Installability and browser emulation do not replace testing on physical iOS/Android devices before release.

## Verification commands

```sh
# Node 22.22.3+ on the supported Node 22 line; Java 21 for native backend builds.
cd apps/web
npm ci
npm run build
npm test -- --watch=false
npm run audit:dependencies

# From repository root: isolated, disposable PostgreSQL test database.
docker compose -p kouzina-review-tests -f infra/docker-compose.test.yml run --rm api-tests

# Local application, isolated from any existing default stack.
docker compose -p kouzina-review -f infra/docker-compose.yml up --build -d --wait

cd apps/web
npx playwright install chromium webkit
npm run test:e2e
```

Backend tests include URL and plain-text policies, paging limits, batched reads, self-rating/ownership, concurrent-safe report replacement, SQL-injection-shaped searches, JWT rejection, invalid JSON amounts and media types. Browser tests cover real two-account publishing/rating, responsive overflow, Arabic RTL, WCAG automated checks and PWA metadata on Chromium desktop/Android and WebKit iPhone emulation.

Use `docker compose -p kouzina-review-tests -f infra/docker-compose.test.yml down` to stop the isolated test database. Production data volumes are not touched. Browser tests create accounts and challenges only in the local review database; they do not contact GitHub or publish any changes.
