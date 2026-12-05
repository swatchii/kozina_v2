-- Phase 2: seed catalog (~60 Moroccan ingredients, ~8 stores, 2-3 packs per core ingredient).
-- No product prices are seeded: observations come from community reports + admin verification only.

insert into ingredients (code, category, base_unit, shelf_life_days, storage, is_staple) values
    ('tomato',         'VEGETABLE', 'G',  5,  'FRIDGE', false),
    ('onion',          'VEGETABLE', 'G', 30,  'AMBIENT', true),
    ('potato',         'VEGETABLE', 'G', 30,  'FRIDGE', false),
    ('carrot',         'VEGETABLE', 'G', 20,  'FRIDGE', false),
    ('zucchini',       'VEGETABLE', 'G',  5,  'FRIDGE', false),
    ('eggplant',       'VEGETABLE', 'G',  7,  'FRIDGE', false),
    ('bell_pepper',    'VEGETABLE', 'G',  5,  'FRIDGE', false),
    ('spinach',        'VEGETABLE', 'G',  3,  'FRIDGE', false),
    ('cabbage',        'VEGETABLE', 'G', 30,  'FRIDGE', false),
    ('cauliflower',    'VEGETABLE', 'G',  7,  'FRIDGE', false),
    ('broccoli',       'VEGETABLE', 'G',  5,  'FRIDGE', false),
    ('scallion',       'VEGETABLE', 'G',  5,  'FRIDGE', false),
    ('leek',           'VEGETABLE', 'G', 30,  'FRIDGE', false),
    ('celery',         'VEGETABLE', 'G', 30,  'FRIDGE', false),
    ('turnip',         'VEGETABLE', 'G', 30,  'FRIDGE', false),
    ('canned_tomato',  'VEGETABLE', 'G',1095,  'AMBIENT', false),
    ('lemon',          'FRUIT',     'ML', 12,  'FRIDGE', false),
    ('dates',          'FRUIT',     'G',365,  'AMBIENT', true),
    ('chickpea',       'LEGUME',    'G',1080, 'AMBIENT', true),
    ('lentil',         'LEGUME',    'G',1080, 'AMBIENT', true),
    ('broad_bean',     'LEGUME',    'G',1080, 'AMBIENT', false),
    ('rice',           'GRAIN',     'G',1095, 'AMBIENT', true),
    ('couscous',       'GRAIN',     'G',365,  'AMBIENT', true),
    ('semolina',       'GRAIN',     'G',365,  'AMBIENT', true),
    ('pasta',          'GRAIN',     'G',365,  'AMBIENT', true),
    ('flour',          'GRAIN',     'G',365,  'AMBIENT', true),
    ('chicken_whole', 'PROTEIN',   'PIECE',365,'FREEZER', true),
    ('chicken_breast','PROTEIN',   'G', 365,  'FREEZER', false),
    ('chicken_liver', 'PROTEIN',   'G',180,  'FREEZER', false),
    ('beef',           'PROTEIN',   'G', 365,  'FREEZER', false),
    ('lamb',           'PROTEIN',   'G', 365,  'FREEZER', false),
    ('salmon',         'PROTEIN',   'G', 365,  'FREEZER', false),
    ('sardines',       'PROTEIN',   'G', 365,  'FRIDGE', false),
    ('shrimp',         'PROTEIN',   'G', 365,  'FREEZER', false),
    ('tuna',           'PROTEIN',   'G', 365,  'AMBIENT', false),
    ('eggs',           'PROTEIN',   'PIECE',28, 'FRIDGE', true),
    ('tofu',           'PROTEIN',   'G', 365,  'FRIDGE', false),
    ('milk',           'DAIRY',     'ML',  7,  'FRIDGE', false),
    ('yogurt',         'DAIRY',     'G', 14,  'FRIDGE', false),
    ('cheese',         'DAIRY',     'G',180,  'FRIDGE', false),
    ('butter',         'DAIRY',     'G',180,  'FRIDGE', false),
    ('olive_oil',      'OIL',       'ML',730, 'AMBIENT', true),
    ('argan_oil',      'OIL',       'ML',730, 'AMBIENT', true),
    ('cumin',          'SPICE',     'G',1095, 'AMBIENT', true),
    ('paprika',        'SPICE',     'G',1095, 'AMBIENT', true),
    ('turmeric',       'SPICE',     'G',1095, 'AMBIENT', true),
    ('cinnamon',       'SPICE',     'G',1095, 'AMBIENT', true),
    ('harissa',        'SPICE',     'G',365,  'AMBIENT', false),
    ('ginger',         'SPICE',     'G',1095, 'AMBIENT', true),
    ('sumac',          'SPICE',     'G',365,  'AMBIENT', false),
    ('honey',          'OTHER',     'G',730,  'AMBIENT', true),
    ('peanuts',        'OTHER',     'G',365,  'AMBIENT', false),
    ('sesame',         'OTHER',     'G',365,  'AMBIENT', false),
    ('olive',          'OTHER',     'G',365,  'AMBIENT', false),
    ('preserved_lemon','OTHER',    'PIECE',365,'AMBIENT', false);

insert into ingredient_translations (ingredient_id, locale, name)
select i.id, v.locale, v.name
from ingredients i
cross join (
    values
        ('tomato',   'fr', 'Tomate'), ('tomato',   'ar', 'طماطم'), ('tomato',   'en', 'Tomato'),
        ('onion',    'fr', 'Oignon'), ('onion',    'ar', 'بصلة'), ('onion',    'en', 'Onion'),
        ('potato',   'fr', 'Pomme de terre'), ('potato', 'ar', 'بطاطس'), ('potato', 'en', 'Potato'),
        ('carrot',   'fr', 'Carotte'), ('carrot',   'ar', 'جزر'), ('carrot',   'en', 'Carrot'),
        ('zucchini', 'fr', 'Courgette'), ('zucchini', 'ar', 'كوسا'), ('zucchini', 'en', 'Zucchini'),
        ('eggplant', 'fr', 'Aubergine'), ('eggplant', 'ar', 'باذنجان'), ('eggplant', 'en', 'Eggplant'),
        ('bell_pepper', 'fr', 'Poivron'), ('bell_pepper', 'ar', 'فلفل'), ('bell_pepper', 'en', 'Bell pepper'),
        ('spinach',  'fr', 'Epinards'), ('spinach',  'ar', 'سبانخ'), ('spinach',  'en', 'Spinach'),
        ('cabbage',  'fr', 'Chou'), ('cabbage',  'ar', 'كرنب'), ('cabbage',  'en', 'Cabbage'),
        ('cauliflower', 'fr', 'Chou-fleur'), ('cauliflower', 'ar', 'الكوسة'), ('cauliflower', 'en', 'Cauliflower'),
        ('broccoli', 'fr', 'Brocoli'), ('broccoli', 'ar', 'بروكلي'), ('broccoli', 'en', 'Broccoli'),
        ('scallion', 'fr', 'Ciboule'), ('scallion', 'ar', 'بصل متوسط'), ('scallion', 'en', 'Scallion'),
        ('leek',      'fr', 'Poireau'), ('leek',      'ar', 'كرفس'), ('leek',      'en', 'Leek'),
        ('celery',    'fr', 'Celeri'), ('celery',    'ar', 'كرفس'), ('celery',    'en', 'Celery'),
        ('turnip',   'fr', 'Navet'), ('turnip',   'ar', 'فلفل حلوى'), ('turnip',   'en', 'Turnip'),
        ('canned_tomato', 'fr', 'Tomate en conserve'), ('canned_tomato', 'ar', 'طماطم المعلبة'), ('canned_tomato', 'en', 'Canned tomato'),
        ('lemon',     'fr', 'Citron'), ('lemon',     'ar', 'ليمون'), ('lemon',     'en', 'Lemon'),
        ('dates',     'fr', 'Dattes'), ('dates',     'ar', 'تمر'), ('dates',     'en', 'Dates'),
        ('chickpea',  'fr', 'Pois chiche'), ('chickpea', 'ar', 'حمص'), ('chickpea', 'en', 'Chickpea'),
        ('lentil',    'fr', 'Lentille'), ('lentil',    'ar', 'عدس'), ('lentil',    'en', 'Lentil'),
        ('broad_bean','fr', 'Fave'), ('broad_bean', 'ar', 'فاصوليا'), ('broad_bean', 'en', 'Fava bean'),
        ('rice',      'fr', 'Riz'), ('rice',      'ar', 'أرز'), ('rice',      'en', 'Rice'),
        ('couscous',  'fr', 'Couscous'), ('couscous',  'ar', 'كسكس'), ('couscous',  'en', 'Couscous'),
        ('semolina',  'fr', 'Semoule'), ('semolina',  'ar', 'سميد'), ('semolina',  'en', 'Semolina'),
        ('pasta',     'fr', 'Pates'), ('pasta',     'ar', 'بستا'), ('pasta',     'en', 'Pasta'),
        ('flour',     'fr', 'Farine'), ('flour',     'ar', 'دقيق'), ('flour',     'en', 'Flour'),
        ('chicken_whole', 'fr', 'Poulet entier'), ('chicken_whole', 'ar', 'دجاجة كاملة'), ('chicken_whole', 'en', 'Whole chicken'),
        ('chicken_breast', 'fr', 'Blanc de poulet'), ('chicken_breast', 'ar', 'صدر دجاجة'), ('chicken_breast', 'en', 'Chicken breast'),
        ('chicken_liver', 'fr', 'Foie de poulet'), ('chicken_liver', 'ar', 'كبد دجاجة'), ('chicken_liver', 'en', 'Chicken liver'),
        ('beef',      'fr', 'Boeuf'), ('beef',      'ar', 'لحم بقري'), ('beef',      'en', 'Beef'),
        ('lamb',      'fr', 'Agneau'), ('lamb',      'ar', 'لحم ضأن'), ('lamb',      'en', 'Lamb'),
        ('salmon',    'fr', 'Saumon'), ('salmon',    'ar', 'سلمون'), ('salmon',    'en', 'Salmon'),
        ('sardines',  'fr', 'Sardines'), ('sardines',  'ar', 'سردين'), ('sardines',  'en', 'Sardines'),
        ('shrimp',    'fr', 'Crevettes'), ('shrimp',    'ar', 'جمبري'), ('shrimp',    'en', 'Shrimp'),
        ('tuna',      'fr', 'Thon'), ('tuna',      'ar', 'تونة'), ('tuna',      'en', 'Tuna'),
        ('eggs',      'fr', 'Oeufs'), ('eggs',      'ar', 'بيض'), ('eggs',      'en', 'Eggs'),
        ('tofu',      'fr', 'Tofu'), ('tofu',      'ar', 'توفو'), ('tofu',      'en', 'Tofu'),
        ('milk',      'fr', 'Lait'), ('milk',      'ar', 'حليب'), ('milk',      'en', 'Milk'),
        ('yogurt',    'fr', 'Yaourt'), ('yogurt',    'ar', 'لبن'), ('yogurt',    'en', 'Yogurt'),
        ('cheese',    'fr', 'Fromage'), ('cheese',    'ar', 'جبن'), ('cheese',    'en', 'Cheese'),
        ('butter',    'fr', 'Beurre'), ('butter',    'ar', 'زبدة'), ('butter',    'en', 'Butter'),
        ('olive_oil', 'fr', 'Huile d''olive'), ('olive_oil', 'ar', 'زيت زيتون'), ('olive_oil', 'en', 'Olive oil'),
        ('argan_oil', 'fr', 'Huile d''argan'), ('argan_oil', 'ar', 'زيت الأركان'), ('argan_oil', 'en', 'Argan oil'),
        ('cumin',     'fr', 'Cumin'), ('cumin',     'ar', 'كمون'), ('cumin',     'en', 'Cumin'),
        ('paprika',   'fr', 'Paprika'), ('paprika',   'ar', 'بابريكا'), ('paprika',   'en', 'Paprika'),
        ('turmeric',  'fr', 'Curcuma'), ('turmeric',  'ar', 'كركم'), ('turmeric',  'en', 'Turmeric'),
        ('cinnamon',  'fr', 'Cannelle'), ('cinnamon',  'ar', 'قرفة'), ('cinnamon',  'en', 'Cinnamon'),
        ('harissa',   'fr', 'Harissa'), ('harissa',   'ar', 'حريصة'), ('harissa',   'en', 'Harissa'),
        ('ginger',    'fr', 'Gingembre'), ('ginger',    'ar', 'جنجل'), ('ginger',    'en', 'Ginger'),
        ('sumac',     'fr', 'Sumac'), ('sumac',     'ar', 'سماق'), ('sumac',     'en', 'Sumac'),
        ('honey',     'fr', 'Miel'), ('honey',     'ar', 'عسل'), ('honey',     'en', 'Honey'),
        ('peanuts',   'fr', 'Arachides'), ('peanuts',   'ar', 'فستق حيواني'), ('peanuts',   'en', 'Peanuts'),
        ('sesame',    'fr', 'Sesame'), ('sesame',    'ar', 'سمسم'), ('sesame',    'en', 'Sesame'),
        ('olive',     'fr', 'Olives'), ('olive',     'ar', 'زيتون'), ('olive',     'en', 'Olives'),
        ('preserved_lemon', 'fr', 'Citron confit'), ('preserved_lemon', 'ar', 'ليمون مخلل'), ('preserved_lemon', 'en', 'Preserved lemon')
) as v(code, locale, name)
where i.code = v.code;

insert into ingredient_allergens (ingredient_id, allergen)
select id, 'GLUTEN' from ingredients where code = 'flour';

insert into ingredient_allergens (ingredient_id, allergen)
select id, 'GLUTEN' from ingredients where code = 'semolina';

insert into ingredient_allergens (ingredient_id, allergen)
select id, 'EGG' from ingredients where code = 'eggs';

insert into ingredient_allergens (ingredient_id, allergen)
select id, 'DAIRY' from ingredients
where code in ('milk', 'yogurt', 'cheese', 'butter');

insert into ingredient_allergens (ingredient_id, allergen)
select id, 'FISH' from ingredients
where code in ('sardines', 'tuna', 'salmon');

insert into ingredient_allergens (ingredient_id, allergen)
select id, 'SOY' from ingredients where code = 'tofu';

insert into ingredient_allergens (ingredient_id, allergen)
select id, 'PEANUTS' from ingredients where code = 'peanuts';

insert into ingredient_allergens (ingredient_id, allergen)
select id, 'SESAME' from ingredients where code = 'sesame';

insert into seasonal_availability (ingredient_id, month, level)
select id, 5, 'AVAILABLE' from ingredients where code = 'tomato';

insert into seasonal_availability (ingredient_id, month, level)
select id, 6, 'ABUNDANT' from ingredients where code = 'tomato';

insert into seasonal_availability (ingredient_id, month, level)
select id, 7, 'ABUNDANT' from ingredients where code = 'tomato';

insert into seasonal_availability (ingredient_id, month, level)
select id, 8, 'AVAILABLE' from ingredients where code = 'tomato';

insert into seasonal_availability (ingredient_id, month, level)
select i.id, v.m, 'AVAILABLE'
from ingredients i
cross join (values (1),(2),(3),(4),(5),(6),(7),(8),(9),(10),(11),(12)) as v(m)
where i.code = 'rice';

insert into seasonal_availability (ingredient_id, month, level)
select i.id, v.m, 'AVAILABLE'
from ingredients i
cross join (values (1),(2),(3),(4),(5),(6),(7),(8),(9),(10),(11),(12)) as v(m)
where i.code = 'lemon';

insert into stores (name, chain_code, city, country_code, type) values
    ('Marjane Casablanca', 'MARJANE', 'Casablanca', 'MA', 'SUPERMARKET'),
    ('Carrefour Casablanca', 'CARREFOUR', 'Casablanca', 'MA', 'SUPERMARKET'),
    ('B.I.M. Rabat', 'BIM', 'Rabat', 'MA', 'HYPERMARKET'),
    ('Netto Casablanca', 'NETTO', 'Casablanca', 'MA', 'DISCOUNT'),
    ('Souk El Had Marrakech', 'LOCAL', 'Marrakech', 'MA', 'LOCAL_MARKET'),
    ('Kouzina Fresh', 'KOZINA', 'Casablanca', 'MA', 'ONLINE'),
    ('Hyper Maroc Agadir', 'HYPERMAROC', 'Agadir', 'MA', 'HYPERMARKET'),
    ('Marche de Fes', 'LOCAL', 'Fes', 'MA', 'LOCAL_MARKET');

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Riz 1 kg', 1, 'G', false
from ingredients i cross join stores s
where i.code = 'rice' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Riz 2 kg', 2, 'G', false
from ingredients i cross join stores s
where i.code = 'rice' and s.chain_code = 'CARREFOUR';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Couscous 500 g', 0.5, 'G', false
from ingredients i cross join stores s
where i.code = 'couscous' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Couscous 1 kg', 1, 'G', false
from ingredients i cross join stores s
where i.code = 'couscous' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Semoule 500 g', 0.5, 'G', false
from ingredients i cross join stores s
where i.code = 'semolina' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Semoule 1 kg', 1, 'G', false
from ingredients i cross join stores s
where i.code = 'semolina' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Pates 500 g', 0.5, 'G', false
from ingredients i cross join stores s
where i.code = 'pasta' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Pates 1 kg', 1, 'G', false
from ingredients i cross join stores s
where i.code = 'pasta' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Farine 1 kg', 1, 'G', false
from ingredients i cross join stores s
where i.code = 'flour' and s.chain_code = 'CARREFOUR';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Farine 2 kg', 2, 'G', false
from ingredients i cross join stores s
where i.code = 'flour' and s.chain_code = 'CARREFOUR';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Lentille 250 g', 0.25, 'G', false
from ingredients i cross join stores s
where i.code = 'lentil' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Lentille 500 g', 0.5, 'G', false
from ingredients i cross join stores s
where i.code = 'lentil' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Pois chiche 250 g', 0.25, 'G', false
from ingredients i cross join stores s
where i.code = 'chickpea' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Pois chiche 500 g', 0.5, 'G', false
from ingredients i cross join stores s
where i.code = 'chickpea' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Huile d''olive 1 L', 1, 'ML', false
from ingredients i cross join stores s
where i.code = 'olive_oil' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Huile d''olive 2 L', 2, 'ML', false
from ingredients i cross join stores s
where i.code = 'olive_oil' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Huile d''argan 100 ml', 100, 'ML', false
from ingredients i cross join stores s
where i.code = 'argan_oil' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Oeufs 12 pcs', 12, 'PIECE', false
from ingredients i cross join stores s
where i.code = 'eggs' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Oeufs 24 pcs', 24, 'PIECE', false
from ingredients i cross join stores s
where i.code = 'eggs' and s.chain_code = 'CARREFOUR';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Lait 1 L', 1, 'ML', false
from ingredients i cross join stores s
where i.code = 'milk' and s.chain_code = 'CARREFOUR';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Lait 2 L', 2, 'ML', false
from ingredients i cross join stores s
where i.code = 'milk' and s.chain_code = 'CARREFOUR';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Beurre 250 g', 250, 'G', false
from ingredients i cross join stores s
where i.code = 'butter' and s.chain_code = 'MARJANE';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Beurre 500 g', 500, 'G', false
from ingredients i cross join stores s
where i.code = 'butter' and s.chain_code = 'CARREFOUR';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Fromage 250 g', 250, 'G', false
from ingredients i cross join stores s
where i.code = 'cheese' and s.chain_code = 'CARREFOUR';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Fromage 500 g', 500, 'G', false
from ingredients i cross join stores s
where i.code = 'cheese' and s.chain_code = 'BIM';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Blanc de poulet 500 g', 500, 'G', false
from ingredients i cross join stores s
where i.code = 'chicken_breast' and s.chain_code = 'BIM';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Blanc de poulet 1 kg', 1000, 'G', false
from ingredients i cross join stores s
where i.code = 'chicken_breast' and s.chain_code = 'CARREFOUR';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Boeuf 500 g', 500, 'G', false
from ingredients i cross join stores s
where i.code = 'beef' and s.chain_code = 'BIM';

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, 'Foie de poulet 200 g', 200, 'G', false
from ingredients i cross join stores s
where i.code = 'chicken_liver' and s.chain_code = 'BIM';
