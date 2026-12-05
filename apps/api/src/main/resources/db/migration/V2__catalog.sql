-- Phase 2: catalog, pricing and user ingredient exclusions.

create table ingredients (
    id               bigserial primary key,
    code             varchar(60) not null,
    category         varchar(30) not null check (category in ('VEGETABLE','FRUIT','LEGUME','GRAIN','PROTEIN','DAIRY','OIL','SPICE','OTHER')),
    base_unit        varchar(8)  not null check (base_unit in ('G','ML','PIECE')),
    shelf_life_days  smallint,
    storage          varchar(20) check (storage in ('AMBIENT','FRIDGE','FREEZER')),
    is_staple        boolean     not null default false,
    created_at       timestamptz not null default now(),
    updated_at       timestamptz not null default now()
);

create unique index ux_ingredients_code on ingredients (code);
create index ix_ingredients_category on ingredients (category);

create trigger trg_ingredients_updated_at
before update on ingredients
for each row execute function set_updated_at();

create table ingredient_translations (
    ingredient_id bigint      not null references ingredients (id) on delete cascade,
    locale        varchar(5) not null,
    name          varchar(120) not null,
    primary key (ingredient_id, locale)
);

create table ingredient_allergens (
    ingredient_id bigint      not null references ingredients (id) on delete cascade,
    allergen      varchar(30) not null,
    primary key (ingredient_id, allergen)
);

create table seasonal_availability (
    ingredient_id bigint      not null references ingredients (id) on delete cascade,
    month         smallint   not null check (month between 1 and 12),
    level         varchar(10) not null check (level in ('ABUNDANT','AVAILABLE','IMPORTED')),
    primary key (ingredient_id, month)
);

create table stores (
    id            bigserial primary key,
    name         varchar(80)  not null,
    chain_code   varchar(30),
    city         varchar(80)  not null,
    country_code varchar(2)   not null default 'MA',
    type         varchar(20) check (type in ('SUPERMARKET','HYPERMARKET','DISCOUNT','LOCAL_MARKET','ONLINE'))
);

create index ix_stores_country_city on stores (country_code, city);

create table products (
    id             bigserial primary key,
    ingredient_id bigint      not null references ingredients (id) on delete cascade,
    store_id      bigint      references stores (id) on delete set null,
    name          varchar(120) not null,
    brand         varchar(80),
    pack_size     numeric(12,3) not null check (pack_size > 0),
    pack_unit     varchar(8)   not null check (pack_unit in ('G','ML','PIECE')),
    barcode       varchar(32),
    is_loose      boolean     not null default false,
    active        boolean     not null default true
);

create index ix_products_ingredient_store on products (ingredient_id, store_id);
create unique index ux_products_store_barcode on products (store_id, barcode) where barcode is not null;

create table product_prices (
    id              bigserial primary key,
    product_id     bigint      not null references products (id) on delete cascade,
    store_id       bigint      not null references stores (id),
    price_centimes bigint      not null check (price_centimes > 0),
    currency       varchar(3)  not null default 'MAD',
    observed_on    date        not null,
    source         varchar(20) not null check (source in ('MANUAL','COMMUNITY','ADMIN','IMPORT')),
    verification   varchar(20) not null default 'UNVERIFIED' check (verification in ('VERIFIED','UNVERIFIED','ESTIMATED')),
    status         varchar(20) not null default 'PENDING' check (status in ('PENDING','APPROVED','REJECTED')),
    submitted_by   bigint references users (id) on delete set null,
    note           varchar(255),
    created_at     timestamptz not null default now(),
    updated_at     timestamptz not null default now()
);

create unique index ux_product_prices_identity
    on product_prices (product_id, store_id, observed_on, source, submitted_by);

create index ix_product_prices_product_observed on product_prices (product_id, observed_on desc);
create index ix_product_prices_status_observed on product_prices (status, observed_on);

create trigger trg_product_prices_updated_at
before update on product_prices
for each row execute function set_updated_at();

create table user_excluded_ingredients (
    user_id       bigint      not null references users (id) on delete cascade,
    ingredient_id bigint     not null references ingredients (id) on delete cascade,
    primary key (user_id, ingredient_id)
);

create index ix_user_excluded_user on user_excluded_ingredients (user_id);
