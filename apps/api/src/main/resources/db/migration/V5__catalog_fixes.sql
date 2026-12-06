-- Phase 3 prerequisite: corrections to the Phase 2 seed catalog.
-- Still no prices: only pack sizes, products (purchase options), allergens and translations.

-- 1. Pack sizes were stored in kg / L while pack_unit is G / ML (e.g. "Riz 1 kg" = 1 G).
--    The pack itself is unchanged, only the number is corrected to base units.
update products
set pack_size = pack_size * 1000
where pack_unit in ('G', 'ML') and pack_size < 10;

-- 2. Wheat products were missing their gluten allergen.
insert into ingredient_allergens (ingredient_id, allergen)
select id, 'GLUTEN' from ingredients where code in ('couscous', 'pasta')
on conflict do nothing;

-- 3. Wrong Arabic translations.
update ingredient_translations t set name = v.name
from ingredients i, (values
    ('cauliflower', 'قرنبيط'),
    ('scallion',    'بصل أخضر'),
    ('leek',        'كراث'),
    ('turnip',      'لفت'),
    ('broad_bean',  'فول'),
    ('pasta',       'معكرونة'),
    ('ginger',      'زنجبيل'),
    ('peanuts',     'فول سوداني')
) as v(code, name)
where t.ingredient_id = i.id and i.code = v.code and t.locale = 'ar';

-- 4. Everyday ingredients the recipes need.
insert into ingredients (code, category, base_unit, shelf_life_days, storage, is_staple) values
    ('garlic',        'VEGETABLE', 'G',     60,  'AMBIENT', true),
    ('parsley',       'VEGETABLE', 'G',      5,  'FRIDGE',  false),
    ('coriander',     'VEGETABLE', 'G',      5,  'FRIDGE',  false),
    ('mint',          'VEGETABLE', 'G',      5,  'FRIDGE',  false),
    ('salt',          'SPICE',     'G',   1095,  'AMBIENT', true),
    ('black_pepper',  'SPICE',     'G',   1095,  'AMBIENT', true),
    ('vegetable_oil', 'OIL',       'ML',   365,  'AMBIENT', true),
    ('sugar',         'OTHER',     'G',   1095,  'AMBIENT', true),
    ('green_tea',     'OTHER',     'G',    365,  'AMBIENT', true),
    ('bread',         'GRAIN',     'PIECE',  2,  'AMBIENT', false);

insert into ingredient_translations (ingredient_id, locale, name)
select i.id, v.locale, v.name
from ingredients i
join (values
    ('garlic', 'fr', 'Ail'), ('garlic', 'ar', 'ثوم'), ('garlic', 'en', 'Garlic'),
    ('parsley', 'fr', 'Persil'), ('parsley', 'ar', 'معدنوس'), ('parsley', 'en', 'Parsley'),
    ('coriander', 'fr', 'Coriandre'), ('coriander', 'ar', 'قزبر'), ('coriander', 'en', 'Coriander'),
    ('mint', 'fr', 'Menthe'), ('mint', 'ar', 'نعناع'), ('mint', 'en', 'Mint'),
    ('salt', 'fr', 'Sel'), ('salt', 'ar', 'ملح'), ('salt', 'en', 'Salt'),
    ('black_pepper', 'fr', 'Poivre noir'), ('black_pepper', 'ar', 'إبزار'), ('black_pepper', 'en', 'Black pepper'),
    ('vegetable_oil', 'fr', 'Huile de table'), ('vegetable_oil', 'ar', 'زيت المائدة'), ('vegetable_oil', 'en', 'Vegetable oil'),
    ('sugar', 'fr', 'Sucre'), ('sugar', 'ar', 'سكر'), ('sugar', 'en', 'Sugar'),
    ('green_tea', 'fr', 'The vert'), ('green_tea', 'ar', 'أتاي'), ('green_tea', 'en', 'Green tea'),
    ('bread', 'fr', 'Pain (khobz)'), ('bread', 'ar', 'خبز'), ('bread', 'en', 'Bread (khobz)')
) as v(code, locale, name) on i.code = v.code;

insert into ingredient_allergens (ingredient_id, allergen)
select id, 'GLUTEN' from ingredients where code = 'bread';

-- 5. Purchase options (pack sizes) for every ingredient that had none.
--    Loose produce is modelled as the unit it is usually priced in (500 g or 1 kg).
insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, v.name, v.pack_size, i.base_unit, v.is_loose
from (values
    ('tomato',          'Tomates (vrac) 1 kg',          1000, true),
    ('onion',           'Oignons (vrac) 1 kg',          1000, true),
    ('potato',          'Pommes de terre (vrac) 1 kg',  1000, true),
    ('carrot',          'Carottes (vrac) 1 kg',         1000, true),
    ('zucchini',        'Courgettes (vrac) 1 kg',       1000, true),
    ('eggplant',        'Aubergines (vrac) 1 kg',       1000, true),
    ('bell_pepper',     'Poivrons (vrac) 1 kg',         1000, true),
    ('spinach',         'Epinards botte 500 g',          500, true),
    ('cabbage',         'Chou (piece ~1 kg)',           1000, true),
    ('cauliflower',     'Chou-fleur (piece ~1 kg)',     1000, true),
    ('broccoli',        'Brocoli 500 g',                 500, true),
    ('scallion',        'Ciboule botte 100 g',           100, true),
    ('leek',            'Poireaux (vrac) 1 kg',         1000, true),
    ('celery',          'Celeri botte 500 g',            500, true),
    ('turnip',          'Navets (vrac) 1 kg',           1000, true),
    ('canned_tomato',   'Tomate concassee 400 g',        400, false),
    ('lemon',           'Citrons 1 kg (~400 ml jus)',    400, true),
    ('dates',           'Dattes 500 g',                  500, false),
    ('broad_bean',      'Feves seches 500 g',            500, false),
    ('chicken_liver',   'Foie de poulet 500 g',          500, false),
    ('lamb',            'Agneau 1 kg',                  1000, false),
    ('salmon',          'Saumon 500 g',                  500, false),
    ('sardines',        'Sardines fraiches 1 kg',       1000, true),
    ('shrimp',          'Crevettes 500 g',               500, false),
    ('tuna',            'Thon en conserve 160 g',        160, false),
    ('tofu',            'Tofu 400 g',                    400, false),
    ('yogurt',          'Yaourt nature 4 x 110 g',       440, false),
    ('cumin',           'Cumin moulu 100 g',             100, false),
    ('paprika',         'Paprika 100 g',                 100, false),
    ('turmeric',        'Curcuma 100 g',                 100, false),
    ('cinnamon',        'Cannelle 100 g',                100, false),
    ('harissa',         'Harissa 135 g',                 135, false),
    ('ginger',          'Gingembre moulu 100 g',         100, false),
    ('honey',           'Miel 500 g',                    500, false),
    ('olive',           'Olives 500 g',                  500, true),
    ('preserved_lemon', 'Citrons confits (piece)',         1, true),
    ('garlic',          'Ail 250 g',                     250, true),
    ('parsley',         'Persil botte 100 g',            100, true),
    ('coriander',       'Coriandre botte 100 g',         100, true),
    ('mint',            'Menthe botte 100 g',            100, true),
    ('salt',            'Sel 1 kg',                     1000, false),
    ('black_pepper',    'Poivre noir 100 g',             100, false),
    ('vegetable_oil',   'Huile de table 1 L',           1000, false),
    ('sugar',           'Sucre 1 kg',                   1000, false),
    ('green_tea',       'The vert 200 g',                200, false),
    ('bread',           'Pain rond (khobz)',               1, true)
) as v(code, name, pack_size, is_loose)
join ingredients i on i.code = v.code
join stores s on s.chain_code = 'MARJANE';
