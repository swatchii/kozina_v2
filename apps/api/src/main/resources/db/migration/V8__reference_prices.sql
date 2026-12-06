-- Price collection support.
--
-- reference_prices holds published WHOLESALE price bands (e.g. the weekly Casablanca wholesale-market bulletin).
-- They are reference data only: kept apart from product_prices so the planner can never cost a plan with them.
-- They are used to sanity-check shelf prices and to show admins a plausible range.

create table reference_prices (
    id             bigserial primary key,
    ingredient_id  bigint       not null references ingredients (id) on delete cascade,
    market         varchar(80)  not null,
    week_of        date         not null,
    min_centimes   bigint       not null check (min_centimes > 0),
    max_centimes   bigint       not null,
    unit           varchar(8)   not null default 'KG' check (unit in ('KG')),
    source_name    varchar(120) not null,
    source_url     varchar(500),
    created_by     bigint       references users (id) on delete set null,
    created_at     timestamptz  not null default now(),
    constraint ck_reference_prices_range check (max_centimes >= min_centimes)
);

create unique index ux_reference_prices on reference_prices (ingredient_id, market, week_of);
create index ix_reference_prices_ingredient on reference_prices (ingredient_id, week_of desc);

insert into stores (name, chain_code, city, country_code, type)
values ('Aswak Assalam Casablanca', 'ASWAK_ASSALAM', 'Casablanca', 'MA', 'HYPERMARKET');
