-- Phase 2: budgets and pantry.

create table budgets (
    id                bigserial primary key,
    household_id     bigint      not null references households (id) on delete cascade,
    amount_centimes  bigint      not null check (amount_centimes > 0),
    currency         varchar(3)  not null default 'MAD',
    period_type      varchar(10) not null default 'WEEKLY' check (period_type in ('WEEKLY','MONTHLY','CUSTOM')),
    starts_on        date        not null,
    ends_on          date        not null,
    reserve_percent  numeric(4,2) not null default 8.00 check (reserve_percent between 0 and 30),
    active           boolean     not null default true,
    created_at       timestamptz not null default now(),
    updated_at       timestamptz not null default now()
);

alter table budgets add constraint ck_budgets_period_dates check (ends_on >= starts_on);

create index ix_budgets_household_starts on budgets (household_id, starts_on desc);
create unique index ux_budgets_household_active on budgets (household_id) where active;

create table pantry_items (
    id            bigserial primary key,
    household_id bigint      not null references households (id) on delete cascade,
    ingredient_id bigint     not null references ingredients (id) on delete cascade,
    quantity     numeric(12,3) not null check (quantity >= 0),
    unit         varchar(8)  not null,
    expires_on   date,
    added_at     timestamptz not null default now()
);

create index ix_pantry_household_expiry on pantry_items (household_id, expires_on);
create index ix_pantry_household_ingredient on pantry_items (household_id, ingredient_id);

create trigger trg_budgets_updated_at
before update on budgets
for each row execute function set_updated_at();
