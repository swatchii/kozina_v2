-- Phase 3: recipes, meal plans and shopping lists.

create table recipes (
    id            bigserial primary key,
    slug          varchar(120) not null,
    name          varchar(120) not null,
    country_code  varchar(2)   not null default 'MA',
    cuisine       varchar(40)  not null,
    description   text,
    servings      integer      not null default 1 check (servings > 0),
    prep_minutes  integer      not null check (prep_minutes >= 0),
    cook_minutes  integer      not null check (cook_minutes >= 0),
    difficulty    varchar(10)  not null default 'EASY' check (difficulty in ('EASY','MEDIUM','HARD')),
    image_url     varchar(500),
    created_by    bigint references users (id) on delete set null,
    is_public     boolean      not null default false,
    source        varchar(30)  not null check (source in ('SEED','USER','AI')),
    created_at    timestamptz  not null default now()
);

create unique index ux_recipes_slug on recipes (slug);

create table recipe_ingredients (
    id            bigserial primary key,
    recipe_id     bigint        not null references recipes (id) on delete cascade,
    ingredient_id bigint        not null references ingredients (id),
    quantity      numeric(12,3) not null check (quantity > 0),
    optional      boolean       not null default false,
    note          varchar(255)
);

create unique index ux_recipe_ingredients on recipe_ingredients (recipe_id, ingredient_id);
create index ix_recipe_ingredients_ingredient on recipe_ingredients (ingredient_id);

create table recipe_steps (
    id          bigserial primary key,
    recipe_id   bigint  not null references recipes (id) on delete cascade,
    position    integer not null check (position > 0),
    instruction text    not null
);

create unique index ux_recipe_steps_position on recipe_steps (recipe_id, position);

create table recipe_dietary_tags (
    recipe_id bigint      not null references recipes (id) on delete cascade,
    tag       varchar(30) not null check (tag in ('VEGETARIAN','VEGAN','HALAL','GLUTEN_FREE','LACTOSE_FREE','LOW_CARB')),
    primary key (recipe_id, tag)
);

create table recipe_allergens (
    recipe_id bigint      not null references recipes (id) on delete cascade,
    allergen  varchar(30) not null,
    primary key (recipe_id, allergen)
);

-- Which meal slots a recipe is suitable for (a tajine is not a breakfast).
create table recipe_meal_slots (
    recipe_id bigint      not null references recipes (id) on delete cascade,
    slot      varchar(10) not null check (slot in ('BREAKFAST','LUNCH','DINNER','SNACK')),
    primary key (recipe_id, slot)
);

create table meal_plans (
    id                       bigserial primary key,
    household_id             bigint       not null references households (id) on delete cascade,
    budget_id                bigint       references budgets (id) on delete set null,
    name                     varchar(100) not null,
    starts_on                date         not null,
    ends_on                  date         not null,
    status                   varchar(10)  not null default 'DRAFT' check (status in ('DRAFT','ACTIVE','ARCHIVED')),
    source                   varchar(15)  not null check (source in ('AI','DETERMINISTIC','USER')),
    seed                     bigint       not null default 0,
    budget_centimes          bigint       not null check (budget_centimes > 0),
    currency                 varchar(3)   not null default 'MAD',
    reserve_percent          numeric(4,2) not null default 8.00 check (reserve_percent between 0 and 30),
    reserve_centimes         bigint       not null default 0,
    estimated_total_centimes bigint       not null default 0,
    feasibility              varchar(30)  not null check (feasibility in ('FEASIBLE','FEASIBLE_WITH_WARNINGS','INFEASIBLE')),
    warnings                 text         not null default '[]',
    slots                    varchar(60)  not null,
    max_cook_minutes         integer      not null,
    servings                 integer      not null check (servings > 0),
    created_at               timestamptz  not null default now(),
    updated_at               timestamptz  not null default now(),
    constraint ck_meal_plans_dates check (ends_on >= starts_on)
);

create index ix_meal_plans_household_starts on meal_plans (household_id, starts_on desc);
create unique index ux_meal_plans_household_active on meal_plans (household_id) where status = 'ACTIVE';

create trigger trg_meal_plans_updated_at
before update on meal_plans
for each row execute function set_updated_at();

create table meals (
    id                      bigserial primary key,
    meal_plan_id            bigint      not null references meal_plans (id) on delete cascade,
    meal_date               date        not null,
    slot                    varchar(10) not null check (slot in ('BREAKFAST','LUNCH','DINNER','SNACK')),
    recipe_id               bigint      not null references recipes (id),
    servings                integer     not null check (servings > 0),
    locked                  boolean     not null default false,
    estimated_cost_centimes bigint      not null default 0,
    position                integer     not null default 0
);

create unique index ux_meals_slot on meals (meal_plan_id, meal_date, slot, position);
create index ix_meals_plan_date on meals (meal_plan_id, meal_date);

create table shopping_lists (
    id                       bigserial primary key,
    meal_plan_id             bigint      not null references meal_plans (id) on delete cascade,
    household_id             bigint      not null references households (id) on delete cascade,
    status                   varchar(12) not null default 'DRAFT' check (status in ('DRAFT','ACTIVE','COMPLETED')),
    estimated_total_centimes bigint      not null default 0,
    actual_total_centimes    bigint,
    created_at               timestamptz not null default now()
);

create unique index ux_shopping_lists_plan on shopping_lists (meal_plan_id);

create table shopping_list_items (
    id                            bigserial primary key,
    shopping_list_id              bigint        not null references shopping_lists (id) on delete cascade,
    ingredient_id                 bigint        not null references ingredients (id),
    product_id                    bigint        references products (id) on delete set null,
    required_qty                  numeric(12,3) not null,
    pantry_qty                    numeric(12,3) not null default 0,
    purchase_qty                  numeric(12,3) not null default 0,
    pack_count                    integer       not null default 0,
    unit                          varchar(8)    not null,
    estimated_unit_price_centimes bigint,
    estimated_total_centimes      bigint        not null default 0,
    actual_total_centimes         bigint,
    priced                        boolean       not null default false,
    purchased                     boolean       not null default false,
    removed                       boolean       not null default false,
    sort_order                    integer       not null default 0
);

create unique index ux_shopping_list_items on shopping_list_items (shopping_list_id, ingredient_id);
