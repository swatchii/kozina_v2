-- Phase 1: identity, households and preferences.
-- All timestamps are UTC. Money is introduced in Phase 2 as bigint centimes.

create table users (
    id            bigserial primary key,
    email         varchar(320) not null,
    password_hash varchar(100) not null,
    display_name  varchar(80)  not null,
    locale        varchar(5)   not null default 'fr' check (locale in ('fr', 'ar', 'en')),
    role          varchar(20)  not null default 'USER' check (role in ('USER', 'ADMIN')),
    enabled       boolean      not null default true,
    last_login_at timestamptz,
    created_at    timestamptz  not null default now(),
    updated_at    timestamptz  not null default now()
);
create unique index ux_users_email_lower on users (lower(email));

create table refresh_tokens (
    id             bigserial primary key,
    user_id        bigint       not null references users (id) on delete cascade,
    token_hash     varchar(64)  not null unique,
    expires_at     timestamptz  not null,
    revoked_at     timestamptz,
    replaced_by_id bigint references refresh_tokens (id) on delete set null,
    user_agent     varchar(255),
    created_at     timestamptz  not null default now()
);
create index ix_refresh_tokens_user on refresh_tokens (user_id);
create index ix_refresh_tokens_expiry on refresh_tokens (expires_at);

create table households (
    id            bigserial primary key,
    owner_user_id bigint       not null references users (id),
    name          varchar(80)  not null,
    country_code  varchar(2)   not null default 'MA',
    currency      varchar(3)   not null default 'MAD',
    locale        varchar(5)   not null default 'fr' check (locale in ('fr', 'ar', 'en')),
    created_at    timestamptz  not null default now(),
    updated_at    timestamptz  not null default now()
);
create index ix_households_owner on households (owner_user_id);

create table household_members (
    id            bigserial primary key,
    household_id  bigint      not null references households (id) on delete cascade,
    user_id       bigint references users (id) on delete set null,
    display_name  varchar(80) not null,
    age_group     varchar(20) not null default 'ADULT' check (age_group in ('ADULT', 'TEEN', 'CHILD', 'INFANT')),
    sex           varchar(10) check (sex in ('F', 'M', 'OTHER')),
    activity_level varchar(20),
    notes         varchar(255),
    created_at    timestamptz not null default now()
);
create index ix_household_members_household on household_members (household_id);
create unique index ux_household_members_user on household_members (household_id, user_id)
    where user_id is not null;

create table user_preferences (
    user_id            bigint primary key references users (id) on delete cascade,
    default_locale     varchar(5) not null default 'fr' check (default_locale in ('fr', 'ar', 'en')),
    max_cook_minutes   smallint   not null default 45 check (max_cook_minutes between 10 and 180),
    meals_per_day      smallint   not null default 3 check (meals_per_day between 1 and 5),
    equipment          text[]     not null default '{}',
    preferred_cuisines text[]     not null default '{}',
    updated_at         timestamptz not null default now()
);

create table user_dietary_preferences (
    user_id bigint      not null references users (id) on delete cascade,
    tag     varchar(30) not null check (tag in ('VEGETARIAN', 'VEGAN', 'HALAL', 'GLUTEN_FREE', 'LACTOSE_FREE', 'LOW_CARB')),
    primary key (user_id, tag)
);

create function set_updated_at()
returns trigger
language plpgsql
as $$
begin
    new.updated_at = now();
    return new;
end;
$$;

create trigger trg_users_updated_at
before update on users
for each row execute function set_updated_at();

create trigger trg_households_updated_at
before update on households
for each row execute function set_updated_at();

create trigger trg_user_preferences_updated_at
before update on user_preferences
for each row execute function set_updated_at();
