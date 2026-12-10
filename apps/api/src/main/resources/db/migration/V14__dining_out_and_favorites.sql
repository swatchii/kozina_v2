-- V14: dining out + restaurant favorites (real OSM data; no invented restaurants)
alter table meals alter column recipe_id drop not null;
alter table meals add column if not exists meal_type varchar(20) not null default 'RECIPE';
alter table meals add column if not exists dining_out_cost_centimes bigint;
alter table meals add column if not exists restaurant_external_id varchar(120);
alter table meals add column if not exists restaurant_name varchar(255);
alter table meals add column if not exists restaurant_cuisine varchar(120);
alter table meals add column if not exists restaurant_address varchar(500);
alter table meals add column if not exists restaurant_lat double precision;
alter table meals add column if not exists restaurant_lon double precision;
alter table meals add column if not exists restaurant_url varchar(500);
alter table meals add column if not exists restaurant_source varchar(40);

create table if not exists restaurant_favorites (
    id bigserial primary key,
    user_id bigint not null references users(id) on delete cascade,
    external_id varchar(120) not null,
    source varchar(40) not null default 'OSM',
    name varchar(255) not null,
    cuisine varchar(120),
    address varchar(500),
    lat double precision,
    lon double precision,
    url varchar(500),
    created_at timestamptz not null default now(),
    unique (user_id, source, external_id)
);
