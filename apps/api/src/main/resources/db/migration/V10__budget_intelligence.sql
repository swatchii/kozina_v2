-- Phase 4: budget intelligence.
--
-- Plans now remember the options they were generated with and the diagnostics the engine returned:
-- single-store mode, purchased-but-unused value (waste), seasonal score, surfaced substitutions and the
-- structured shortfall report. All of it is server-computed; the web app only displays it.

alter table meal_plans
    add column single_store boolean not null default false;

alter table meal_plans
    add column waste_centimes bigint not null default 0;

alter table meal_plans
    add column waste_percent integer not null default 0;

alter table meal_plans
    add column seasonal_score integer not null default 0;

alter table meal_plans
    add column substitutions text not null default '[]';

alter table meal_plans
    add column shortfall text;

alter table meal_plans
    add column store_id bigint references stores (id) on delete set null;

-- Seasonal availability of Moroccan produce, used as a deterministic preference (never a price).
insert into seasonal_availability (ingredient_id, month, level)
select i.id, v.m, v.level
from ingredients i
join (values
    ('tomato', 5, 'AVAILABLE'), ('tomato', 6, 'ABUNDANT'), ('tomato', 7, 'ABUNDANT'), ('tomato', 8, 'AVAILABLE'),
    ('zucchini', 4, 'AVAILABLE'), ('zucchini', 5, 'ABUNDANT'), ('zucchini', 6, 'ABUNDANT'),
    ('zucchini', 7, 'ABUNDANT'), ('zucchini', 8, 'ABUNDANT'), ('zucchini', 9, 'AVAILABLE'),
    ('eggplant', 5, 'AVAILABLE'), ('eggplant', 6, 'ABUNDANT'), ('eggplant', 7, 'ABUNDANT'),
    ('eggplant', 8, 'ABUNDANT'), ('eggplant', 9, 'AVAILABLE'),
    ('bell_pepper', 6, 'ABUNDANT'), ('bell_pepper', 7, 'ABUNDANT'),
    ('bell_pepper', 8, 'ABUNDANT'), ('bell_pepper', 9, 'AVAILABLE'),
    ('cauliflower', 11, 'ABUNDANT'), ('cauliflower', 12, 'ABUNDANT'),
    ('cauliflower', 1, 'ABUNDANT'), ('cauliflower', 2, 'ABUNDANT'),
    ('cabbage', 11, 'ABUNDANT'), ('cabbage', 12, 'ABUNDANT'),
    ('cabbage', 1, 'ABUNDANT'), ('cabbage', 2, 'ABUNDANT'), ('cabbage', 3, 'AVAILABLE'),
    ('turnip', 10, 'ABUNDANT'), ('turnip', 11, 'ABUNDANT'), ('turnip', 12, 'ABUNDANT'),
    ('turnip', 1, 'ABUNDANT'), ('turnip', 2, 'AVAILABLE'),
    ('spinach', 10, 'AVAILABLE'), ('spinach', 11, 'AVAILABLE'), ('spinach', 12, 'AVAILABLE'),
    ('spinach', 1, 'AVAILABLE'), ('spinach', 2, 'AVAILABLE'), ('spinach', 3, 'AVAILABLE'),
    ('broad_bean', 3, 'ABUNDANT'), ('broad_bean', 4, 'ABUNDANT'), ('broad_bean', 5, 'AVAILABLE'),
    ('dates', 9, 'ABUNDANT'), ('dates', 10, 'ABUNDANT'), ('dates', 11, 'AVAILABLE'),
    ('mint', 3, 'AVAILABLE'), ('mint', 4, 'ABUNDANT'), ('mint', 5, 'ABUNDANT'),
    ('mint', 6, 'ABUNDANT'), ('mint', 7, 'ABUNDANT'), ('mint', 8, 'AVAILABLE'),
    ('parsley', 3, 'AVAILABLE'), ('parsley', 4, 'ABUNDANT'), ('parsley', 5, 'ABUNDANT'),
    ('parsley', 6, 'AVAILABLE'), ('coriander', 3, 'AVAILABLE'), ('coriander', 4, 'ABUNDANT'),
    ('coriander', 5, 'ABUNDANT'), ('coriander', 6, 'AVAILABLE')
) as v(code, m, level) on i.code = v.code
on conflict (ingredient_id, month) do update set level = excluded.level;
