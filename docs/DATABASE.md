# Database schema

PostgreSQL 17. All money is `bigint` **centimes** with an explicit `currency`. All timestamps are `timestamptz`. Every table has `created_at` (+ `updated_at` where mutable), maintained by a shared trigger.

Migrations: `apps/api/src/main/resources/db/migration/V<major>__<snake_case>.sql` (Flyway).

## 1. Relationship overview

```
users 1─* household_members *─1 households 1─* budgets
  │                                   │
  │                                   ├─* meal_plans 1─* meals *─1 recipes
  │                                   │        └─1 shopping_lists 1─* shopping_list_items
  │                                   └─* pantry_items *─1 ingredients
  │
  ├─1 user_preferences
  ├─* user_excluded_ingredients *─1 ingredients
  ├─* favorite_recipes *─1 recipes
  └─* refresh_tokens, ai_jobs

ingredients 1─* ingredient_translations
      │     1─* ingredient_allergens
      │     1─* seasonal_availability
      │     1─* recipe_ingredients *─1 recipes
      └─1─* products *─1 stores
                └─* product_prices
```

## 2. Identity and household

### users
| Column | Type | Constraints |
|---|---|---|
| id | bigserial | PK |
| email | varchar(320) | not null; unique on `lower(email)` |
| password_hash | varchar(100) | not null (BCrypt) |
| display_name | varchar(80) | not null |
| locale | varchar(5) | not null default `fr`, check in (`fr`,`ar`,`en`) |
| role | varchar(20) | not null default `USER`, check in (`USER`,`ADMIN`) |
| enabled | boolean | not null default true |
| last_login_at | timestamptz | null |

Index: `ux_users_email_lower` unique (`lower(email)`).

### refresh_tokens
`id`, `user_id` → users (on delete cascade), `token_hash` varchar(64) unique, `expires_at`, `revoked_at` null, `replaced_by_id` → refresh_tokens null, `user_agent` varchar(255).
Index: (`user_id`), (`expires_at`).

### households
`id`, `owner_user_id` → users, `name` varchar(80), `country_code` char(2) default `MA`, `currency` char(3) default `MAD`, `locale` varchar(5), `created_at`, `updated_at`.

### household_members
`id`, `household_id` → households (cascade), `user_id` → users null (members without an account), `display_name` varchar(80), `age_group` varchar(20) check (`ADULT`,`TEEN`,`CHILD`,`INFANT`), `sex` varchar(10) null, `activity_level` varchar(20) null, `notes` varchar(255).
Constraints: unique (`household_id`,`user_id`) where `user_id` is not null; index (`household_id`).

### user_preferences
One row per user (`user_id` PK → users cascade):
`default_locale`, `max_cook_minutes` smallint check 10..180, `meals_per_day` smallint check 1..5, `equipment` text[] (e.g. `{OVEN,STOVETOP,BLENDER}`), `preferred_cuisines` text[], `updated_at`.

Normalized preference tables (avoids JSON blobs and keeps referential integrity):
- `user_dietary_preferences(user_id, tag)` PK(`user_id`,`tag`), tag check in (`VEGETARIAN`,`VEGAN`,`HALAL`,`GLUTEN_FREE`,`LACTOSE_FREE`,`LOW_CARB`).
- `user_excluded_ingredients(user_id, ingredient_id)` PK, both FKs.

### favorite_recipes
PK (`user_id`,`recipe_id`), `created_at`. Both FKs cascade.

## 3. Catalog and pricing

### ingredients
| Column | Type | Notes |
|---|---|---|
| id | bigserial | PK |
| code | varchar(60) | unique, stable key (`tomato`, `chicken_whole`) |
| category | varchar(30) | check (`VEGETABLE`,`FRUIT`,`LEGUME`,`GRAIN`,`PROTEIN`,`DAIRY`,`OIL`,`SPICE`,`OTHER`) |
| base_unit | varchar(8) | check (`G`,`ML`,`PIECE`) — all quantities stored in this unit |
| shelf_life_days | smallint | null = unknown |
| storage | varchar(20) | check (`AMBIENT`,`FRIDGE`,`FREEZER`) |
| is_staple | boolean | default false |

Index: (`category`), (`code`).

### ingredient_translations
`ingredient_id` → ingredients cascade, `locale` varchar(5), `name` varchar(120). PK (`ingredient_id`,`locale`).

### ingredient_allergens
`ingredient_id`, `allergen` varchar(30) check in (`GLUTEN`,`DAIRY`,`EGG`,`FISH`,`SHELLFISH`,`NUTS`,`PEANUTS`,`SOY`,`SESAME`). PK (`ingredient_id`,`allergen`).

### seasonal_availability
`ingredient_id`, `month` smallint check 1..12, `level` varchar(10) check (`ABUNDANT`,`AVAILABLE`,`IMPORTED`). PK (`ingredient_id`,`month`).

### stores
`id`, `name` varchar(80), `chain_code` varchar(30) null (`MARJANE`,`CARREFOUR`,`BIM`,`LOCAL`), `city` varchar(80), `country_code` char(2), `type` varchar(20) check (`SUPERMARKET`,`HYPERMARKET`,`DISCOUNT`,`LOCAL_MARKET`,`ONLINE`).
Index: (`country_code`,`city`).

### products
| Column | Type | Notes |
|---|---|---|
| id | bigserial | PK |
| ingredient_id | bigint | → ingredients, not null |
| store_id | bigint | → stores, null = generic pack valid at any store |
| name | varchar(120) | e.g. "Tomates en vrac" |
| brand | varchar(80) | null |
| pack_size | numeric(12,3) | > 0, expressed in `pack_unit` |
| pack_unit | varchar(8) | check (`G`,`ML`,`PIECE`); must equal ingredient.base_unit |
| barcode | varchar(32) | null |
| is_loose | boolean | default false |
| active | boolean | default true |

Index: (`ingredient_id`,`store_id`), unique (`store_id`,`barcode`) where barcode is not null.
Constraint: `pack_unit` matches the ingredient's base unit (enforced in service + validated by test).

### product_prices
| Column | Type | Notes |
|---|---|---|
| id | bigserial | PK |
| product_id | bigint | → products cascade |
| store_id | bigint | → stores |
| price_centimes | bigint | check > 0 |
| currency | char(3) | default `MAD`, check = store country currency |
| observed_on | date | not null |
| source | varchar(20) | check (`MANUAL`,`COMMUNITY`,`ADMIN`,`IMPORT`) |
| verification | varchar(20) | check (`VERIFIED`,`UNVERIFIED`,`ESTIMATED`) |
| status | varchar(20) | check (`PENDING`,`APPROVED`,`REJECTED`) default `PENDING` |
| submitted_by | bigint | → users null |
| note | varchar(255) | null |

Constraints: unique (`product_id`,`store_id`,`observed_on`,`source`,`submitted_by`).
Index: (`product_id`,`observed_on` desc), (`status`,`observed_on`).
Only `status='APPROVED'` rows are used for costing; `APPROVED` + `VERIFIED` is the only tier the UI may call "verified".

## 4. Recipes

### recipes
`id`, `slug` varchar(120) unique, `name` varchar(120), `country_code` char(2), `cuisine` varchar(40), `description` text, `servings` smallint check > 0, `prep_minutes` smallint, `cook_minutes` smallint, `difficulty` varchar(10) check (`EASY`,`MEDIUM`,`HARD`), `image_url` varchar(500) null, `image_credit` varchar(320) null, `image_source_url` varchar(500) null, `image_license` varchar(60) null, `image_license_url` varchar(500) null, `created_by` → users null, `is_public` boolean default false, `source` varchar(30) check (`SEED`,`USER`,`AI`). A check constraint requires every non-null `image_url` to carry a credit, source URL, licence and licence URL: no unattributed photos.

### recipe_ingredients
`id`, `recipe_id` → recipes cascade, `ingredient_id` → ingredients, `quantity` numeric(12,3) check > 0 (per serving, in base unit), `optional` boolean, `group_label` varchar(40) null, `note` varchar(255) null.
Unique (`recipe_id`,`ingredient_id`,`group_label`).
Index: (`ingredient_id`) — required for "what can I cook with this?" queries.

### recipe_steps
`id`, `recipe_id` cascade, `position` smallint check > 0, `instruction` text. Unique (`recipe_id`,`position`).

### recipe_dietary_tags
`recipe_id`, `tag` (same enum as preferences). PK.

### recipe_allergens
`recipe_id`, `allergen`. PK. Derived from ingredients at save time, stored for fast filtering.

## 5. Planning, shopping, pantry

### budgets
`id`, `household_id` cascade, `amount_centimes` bigint check > 0, `currency` char(3), `period_type` varchar(10) check (`WEEKLY`,`MONTHLY`,`CUSTOM`), `starts_on` date, `ends_on` date, `reserve_percent` numeric(4,2) check 0..30, `active` boolean default true, `created_at`.
Constraint: `ends_on >= starts_on`; unique (`household_id`) where `active` — one active budget.
Index: (`household_id`,`starts_on` desc).

### meal_plans
`id`, `household_id` cascade, `budget_id` → budgets, `name` varchar(100), `starts_on` date, `ends_on` date, `status` varchar(10) check (`DRAFT`,`ACTIVE`,`ARCHIVED`), `source` varchar(15) check (`AI`,`DETERMINISTIC`,`USER`), `seed` bigint not null (reproducibility), `estimated_total_centimes` bigint, `reserve_centimes` bigint, `single_store` boolean default false, `waste_centimes` bigint default 0, `waste_percent` smallint default 0, `seasonal_score` integer default 0, `store_id` → stores null (chosen single store), `substitutions` text default `'[]'` (engine JSON), `shortfall` text null (engine JSON), `created_at`, `updated_at`.
Index: (`household_id`,`starts_on` desc); unique (`household_id`) where `status='ACTIVE'`.

### meals
`id`, `meal_plan_id` cascade, `meal_date` date, `slot` varchar(10) check (`BREAKFAST`,`LUNCH`,`DINNER`,`SNACK`), `recipe_id` → recipes, `servings` smallint check > 0, `locked` boolean default false, `estimated_cost_centimes` bigint, `position` smallint default 0.
Unique (`meal_plan_id`,`meal_date`,`slot`,`position`).
Index: (`meal_plan_id`,`meal_date`).

### shopping_lists
`id`, `meal_plan_id` unique → meal_plans cascade, `household_id` → households, `status` varchar(12) check (`DRAFT`,`ACTIVE`,`COMPLETED`), `estimated_total_centimes` bigint, `actual_total_centimes` bigint null, `created_at`.

### shopping_list_items
`id`, `shopping_list_id` cascade, `ingredient_id` → ingredients, `product_id` → products null (chosen purchase option), `required_qty` numeric(12,3), `purchase_qty` numeric(12,3), `unit` varchar(8), `estimated_unit_price_centimes` bigint, `estimated_total_centimes` bigint, `actual_total_centimes` bigint null, `purchased` boolean, `removed` boolean, `sort_order` smallint.
Unique (`shopping_list_id`,`ingredient_id`,`removed`).

### pantry_items
`id`, `household_id` cascade, `ingredient_id` → ingredients, `quantity` numeric(12,3) check >= 0, `unit` varchar(8), `expires_on` date null, `added_at`.
Index: (`household_id`,`expires_on`), (`household_id`,`ingredient_id`).

## 6. AI audit

### ai_jobs
`id`, `user_id` → users null, `kind` varchar(30) (`PLAN_PROPOSAL`,`MEAL_REPLACEMENT`,`SUBSTITUTIONS`), `status` varchar(12) (`OK`,`INVALID`,`FAILED`,`FALLBACK`), `prompt_version` varchar(20), `model` varchar(80), `latency_ms` int, `input_tokens` int, `output_tokens` int, `error_code` varchar(40) null, `created_at`.
No prompt/response bodies stored by default (PII); a `debug` profile may persist them to a local-only table.

## 7. Integrity rules (enforced in services + tests)

1. A product's `pack_unit` equals its ingredient's `base_unit`.
2. `recipe_ingredients.quantity` is per serving; plan quantities = `qty × servings`.
3. Only `APPROVED` prices participate in costing; costing uses the most recent approved price per (product, store) as of the plan date.
4. Pantry quantities are deducted from required quantities before purchase rounding.
5. A plan's `estimated_total_centimes` is always recomputed server-side on mutation; client-sent totals are ignored.
6. Deleting a household cascades to budgets, plans, meals, lists, pantry — users are never deleted by cascade.
