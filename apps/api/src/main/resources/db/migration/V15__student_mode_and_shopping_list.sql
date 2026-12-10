-- V15: student planning mode + shopping list interactivity
alter table meal_plans add column if not exists planning_mode varchar(20) not null default 'STANDARD';

alter table shopping_list_items add column if not exists custom_name varchar(160);
alter table shopping_list_items add column if not exists is_custom boolean not null default false;
alter table shopping_list_items alter column ingredient_id drop not null;
