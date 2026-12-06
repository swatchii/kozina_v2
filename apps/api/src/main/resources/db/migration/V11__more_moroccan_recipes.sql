-- More Moroccan dishes so plans can vary: breakfasts, legumes, fish, poultry, red meat and slow-cooked classics.
-- Quantities are PER SERVING in base units. Long dishes keep their real cooking time: they only appear when the
-- user allows that much time. No prices are seeded.

insert into ingredients (code, category, base_unit, shelf_life_days, storage, is_staple) values
    ('white_beans',  'LEGUME',    'G', 1080, 'AMBIENT', true),
    ('peas',         'VEGETABLE', 'G',  365, 'FREEZER', false),
    ('prunes',       'FRUIT',     'G',  365, 'AMBIENT', false),
    ('raisins',      'FRUIT',     'G',  365, 'AMBIENT', false),
    ('almonds',      'OTHER',     'G',  365, 'AMBIENT', false),
    ('vermicelli',   'GRAIN',     'G',  730, 'AMBIENT', true),
    ('barley_grits', 'GRAIN',     'G',  365, 'AMBIENT', false),
    ('yeast',        'OTHER',     'G',  365, 'AMBIENT', true),
    ('white_fish',   'PROTEIN',   'G',    2, 'FRIDGE',  false),
    ('jben',         'DAIRY',     'G',    5, 'FRIDGE',  false);

insert into ingredient_translations (ingredient_id, locale, name)
select i.id, v.locale, v.name
from ingredients i
join (values
    ('white_beans', 'fr', 'Haricots blancs'), ('white_beans', 'ar', 'لوبيا'), ('white_beans', 'en', 'White beans'),
    ('peas', 'fr', 'Petits pois'), ('peas', 'ar', 'جلبانة'), ('peas', 'en', 'Peas'),
    ('prunes', 'fr', 'Pruneaux'), ('prunes', 'ar', 'برقوق مجفف'), ('prunes', 'en', 'Prunes'),
    ('raisins', 'fr', 'Raisins secs'), ('raisins', 'ar', 'زبيب'), ('raisins', 'en', 'Raisins'),
    ('almonds', 'fr', 'Amandes'), ('almonds', 'ar', 'لوز'), ('almonds', 'en', 'Almonds'),
    ('vermicelli', 'fr', 'Vermicelles'), ('vermicelli', 'ar', 'شعرية'), ('vermicelli', 'en', 'Vermicelli'),
    ('barley_grits', 'fr', 'Semoule d''orge (belboula)'), ('barley_grits', 'ar', 'بلبولة'), ('barley_grits', 'en', 'Barley grits'),
    ('yeast', 'fr', 'Levure boulangere'), ('yeast', 'ar', 'خميرة'), ('yeast', 'en', 'Yeast'),
    ('white_fish', 'fr', 'Poisson blanc (merlan)'), ('white_fish', 'ar', 'سمك أبيض (الميرلان)'), ('white_fish', 'en', 'White fish (whiting)'),
    ('jben', 'fr', 'Jben (fromage frais)'), ('jben', 'ar', 'جبن بلدي'), ('jben', 'en', 'Jben (fresh cheese)')
) as v(code, locale, name) on i.code = v.code;

insert into ingredient_allergens (ingredient_id, allergen)
select id, v.allergen from ingredients
join (values ('almonds', 'TREE_NUTS'), ('vermicelli', 'GLUTEN'), ('barley_grits', 'GLUTEN'),
             ('white_fish', 'FISH'), ('jben', 'DAIRY')) as v(code, allergen) on ingredients.code = v.code;

insert into products (ingredient_id, store_id, name, pack_size, pack_unit, is_loose)
select i.id, s.id, v.name, v.pack_size, i.base_unit, v.is_loose
from (values
    ('white_beans',  'Haricots blancs 500 g',        500, false),
    ('peas',         'Petits pois surgeles 1 kg',   1000, false),
    ('prunes',       'Pruneaux 500 g',               500, false),
    ('raisins',      'Raisins secs 250 g',           250, false),
    ('almonds',      'Amandes 250 g',                250, false),
    ('vermicelli',   'Vermicelles 500 g',            500, false),
    ('barley_grits', 'Belboula 1 kg',               1000, false),
    ('yeast',        'Levure boulangere 10 g',        10, false),
    ('white_fish',   'Merlan frais 1 kg',           1000, true),
    ('jben',         'Jben 250 g',                   250, false)
) as v(code, name, pack_size, is_loose)
join ingredients i on i.code = v.code
join stores s on s.chain_code = 'MARJANE';

insert into recipes (slug, name, cuisine, description, servings, prep_minutes, cook_minutes, difficulty, is_public, source)
values
    ('msemen',                 'Msemen (crepes feuilletees)',               'MOROCCAN', 'Crepes carrees feuilletees, servies avec du miel.',              1, 20, 20, 'MEDIUM', true, 'SEED'),
    ('baghrir',                'Baghrir (crepes mille trous)',              'MOROCCAN', 'Crepes de semoule a la levure, beurre et miel.',                 1, 10, 20, 'MEDIUM', true, 'SEED'),
    ('oeufs-cumin-khobz',      'Oeufs durs au cumin et khobz',              'MOROCCAN', 'Le petit-dejeuner simple des cafes marocains.',                  1,  5, 10, 'EASY',   true, 'SEED'),
    ('jben-olives-miel',       'Jben, olives, miel et the',                 'MOROCCAN', 'Fromage frais, olives, miel, pain et the a la menthe.',          1,  5,  5, 'EASY',   true, 'SEED'),
    ('hssoua-belboula',        'Hssoua belboula (soupe d''orge au lait)',   'MOROCCAN', 'Soupe douce de semoule d''orge au lait.',                        1,  5, 25, 'EASY',   true, 'SEED'),
    ('amlou-khobz',            'Pain a l''amlou',                           'MOROCCAN', 'Pate d''amandes, huile d''argan et miel sur du pain.',           1, 10,  0, 'EASY',   true, 'SEED'),
    ('assida',                 'Assida (bouillie de semoule)',              'MOROCCAN', 'Bouillie de semoule au lait, beurre et miel.',                   1,  5, 15, 'EASY',   true, 'SEED'),
    ('omelette-epinards',      'Omelette aux epinards',                     'MOROCCAN', 'Omelette aux epinards et oignon.',                               1,  5, 10, 'EASY',   true, 'SEED'),
    ('batbout-thon',           'Batbout farci au thon',                     'MOROCCAN', 'Petits pains a la poele garnis de thon, tomate et olives.',      1, 15, 15, 'MEDIUM', true, 'SEED'),
    ('loubia',                 'Loubia (haricots blancs a la tomate)',      'MOROCCAN', 'Haricots blancs (trempes la veille) mijotes a la tomate.',       1, 10, 35, 'EASY',   true, 'SEED'),
    ('tajine-boeuf-pruneaux',  'Tajine de boeuf aux pruneaux',              'MOROCCAN', 'Boeuf fondant, pruneaux au miel, amandes et sesame.',            1, 20, 90, 'MEDIUM', true, 'SEED'),
    ('tajine-agneau-petits-pois','Tajine d''agneau aux petits pois',        'MOROCCAN', 'Agneau mijote au curcuma et petits pois.',                       1, 20, 70, 'MEDIUM', true, 'SEED'),
    ('seffa-poulet',           'Seffa au poulet (vermicelles)',             'MOROCCAN', 'Vermicelles vapeur, poulet, cannelle et amandes.',               1, 20, 40, 'MEDIUM', true, 'SEED'),
    ('tajine-poisson-legumes', 'Tajine de poisson aux legumes',             'MOROCCAN', 'Poisson blanc a la chermoula sur lit de legumes.',               1, 20, 35, 'MEDIUM', true, 'SEED'),
    ('poisson-chermoula-four', 'Poisson a la chermoula au four',            'MOROCCAN', 'Poisson et pommes de terre rotis a la chermoula.',              1, 15, 30, 'EASY',   true, 'SEED'),
    ('sardines-farcies',       'Sardines farcies a la chermoula',           'MOROCCAN', 'Sardines farcies et frites, salade de tomates.',                 1, 20, 15, 'MEDIUM', true, 'SEED'),
    ('maakouda',               'Maakouda (beignets de pommes de terre)',    'MOROCCAN', 'Beignets de pommes de terre aux herbes, salade de tomates.',     1, 15, 20, 'EASY',   true, 'SEED'),
    ('bakoula',                'Bakoula aux epinards et olives',            'MOROCCAN', 'Epinards a l''ail, herbes, olives et citron confit.',            1, 10, 25, 'EASY',   true, 'SEED'),
    ('kefta-pommes-de-terre',  'Kefta et pommes de terre au four',          'MOROCCAN', 'Boulettes de kefta et pommes de terre en sauce tomate.',         1, 15, 30, 'EASY',   true, 'SEED'),
    ('poulet-mhamer',          'Poulet m''hammer et pommes de terre',       'MOROCCAN', 'Poulet aux epices, beurre et pommes de terre rotis.',            1, 15, 40, 'MEDIUM', true, 'SEED'),
    ('riz-poulet-legumes',     'Riz au poulet et aux legumes',              'MOROCCAN', 'Riz au curcuma, poulet, carottes et petits pois.',              1, 10, 30, 'EASY',   true, 'SEED'),
    ('chorba-poulet',          'Chorba au poulet et vermicelles',           'MOROCCAN', 'Soupe de legumes, poulet et vermicelles.',                      1, 15, 30, 'EASY',   true, 'SEED'),
    ('soupe-lentilles',        'Soupe de lentilles',                        'MOROCCAN', 'Veloute de lentilles, carottes et cumin.',                       1, 10, 30, 'EASY',   true, 'SEED'),
    ('tajine-courgettes-pois-chiches', 'Tajine de courgettes et pois chiches', 'MOROCCAN', 'Courgettes et pois chiches a la tomate et au cumin.',         1, 10, 30, 'EASY',   true, 'SEED'),
    ('salade-lentilles',       'Salade de lentilles a la marocaine',        'MOROCCAN', 'Lentilles, tomate, oignon, persil, citron et cumin.',            1, 10, 25, 'EASY',   true, 'SEED'),
    ('pates-thon',             'Pates au thon et a la tomate',              'INTERNATIONAL', 'Pates, sauce tomate, thon et olives.',                      1,  5, 15, 'EASY',   true, 'SEED'),
    ('riz-crevettes',          'Riz aux crevettes',                         'MOROCCAN', 'Riz saute aux crevettes, poivron et paprika.',                   1, 10, 20, 'EASY',   true, 'SEED'),
    ('tajine-oeufs-legumes',   'Tajine d''oeufs aux legumes',               'MOROCCAN', 'Oeufs cuits sur tomates, poivrons, oignons et olives.',          1, 10, 20, 'EASY',   true, 'SEED'),
    ('couscous-tfaya',         'Couscous tfaya',                            'MOROCCAN', 'Couscous au poulet, oignons caramelises, raisins et amandes.',   1, 20, 70, 'MEDIUM', true, 'SEED'),
    ('tanjia',                 'Tanjia marrakchia',                         'MOROCCAN', 'Boeuf confit au citron confit et au cumin, cuit tres lentement.', 1, 10, 240, 'MEDIUM', true, 'SEED'),
    ('rfissa',                 'Rfissa au poulet et lentilles',             'MOROCCAN', 'Msemen effiloche, poulet, lentilles et bouillon epice.',         1, 30, 60, 'HARD',   true, 'SEED'),
    ('pois-chiches-harissa',   'Pois chiches a la harissa',                 'MOROCCAN', 'Pois chiches epices a la harissa et a la tomate.',               1,  5, 25, 'EASY',   true, 'SEED');

insert into recipe_ingredients (recipe_id, ingredient_id, quantity)
select r.id, i.id, v.qty
from (values
    ('msemen', 'flour', 60), ('msemen', 'semolina', 40), ('msemen', 'vegetable_oil', 10), ('msemen', 'butter', 10),
    ('msemen', 'salt', 1), ('msemen', 'honey', 15),
    ('baghrir', 'semolina', 70), ('baghrir', 'flour', 20), ('baghrir', 'yeast', 2), ('baghrir', 'milk', 50),
    ('baghrir', 'butter', 10), ('baghrir', 'honey', 15), ('baghrir', 'salt', 1),
    ('oeufs-cumin-khobz', 'eggs', 2), ('oeufs-cumin-khobz', 'cumin', 1), ('oeufs-cumin-khobz', 'salt', 1),
    ('oeufs-cumin-khobz', 'bread', 0.5), ('oeufs-cumin-khobz', 'olive_oil', 5),
    ('jben-olives-miel', 'jben', 60), ('jben-olives-miel', 'olive', 20), ('jben-olives-miel', 'honey', 10),
    ('jben-olives-miel', 'bread', 0.5), ('jben-olives-miel', 'green_tea', 3), ('jben-olives-miel', 'mint', 5),
    ('jben-olives-miel', 'sugar', 10),
    ('hssoua-belboula', 'barley_grits', 50), ('hssoua-belboula', 'milk', 150), ('hssoua-belboula', 'butter', 5),
    ('hssoua-belboula', 'salt', 1),
    ('amlou-khobz', 'almonds', 25), ('amlou-khobz', 'argan_oil', 10), ('amlou-khobz', 'honey', 15), ('amlou-khobz', 'bread', 0.5),
    ('assida', 'semolina', 60), ('assida', 'milk', 150), ('assida', 'butter', 10), ('assida', 'honey', 15),
    ('omelette-epinards', 'eggs', 2), ('omelette-epinards', 'spinach', 80), ('omelette-epinards', 'onion', 20),
    ('omelette-epinards', 'olive_oil', 5), ('omelette-epinards', 'salt', 1), ('omelette-epinards', 'bread', 0.5),
    ('batbout-thon', 'flour', 60), ('batbout-thon', 'semolina', 20), ('batbout-thon', 'yeast', 2), ('batbout-thon', 'tuna', 40),
    ('batbout-thon', 'tomato', 40), ('batbout-thon', 'olive', 10), ('batbout-thon', 'salt', 1),
    ('loubia', 'white_beans', 80), ('loubia', 'tomato', 80), ('loubia', 'onion', 30), ('loubia', 'garlic', 5),
    ('loubia', 'olive_oil', 10), ('loubia', 'cumin', 1), ('loubia', 'paprika', 1), ('loubia', 'coriander', 5),
    ('loubia', 'salt', 2), ('loubia', 'bread', 0.5),
    ('tajine-boeuf-pruneaux', 'beef', 150), ('tajine-boeuf-pruneaux', 'prunes', 40), ('tajine-boeuf-pruneaux', 'onion', 60),
    ('tajine-boeuf-pruneaux', 'honey', 10), ('tajine-boeuf-pruneaux', 'cinnamon', 1), ('tajine-boeuf-pruneaux', 'ginger', 1),
    ('tajine-boeuf-pruneaux', 'sesame', 3), ('tajine-boeuf-pruneaux', 'almonds', 10), ('tajine-boeuf-pruneaux', 'olive_oil', 10),
    ('tajine-boeuf-pruneaux', 'salt', 1),
    ('tajine-agneau-petits-pois', 'lamb', 150), ('tajine-agneau-petits-pois', 'peas', 120), ('tajine-agneau-petits-pois', 'onion', 50),
    ('tajine-agneau-petits-pois', 'garlic', 5), ('tajine-agneau-petits-pois', 'olive_oil', 10), ('tajine-agneau-petits-pois', 'turmeric', 1),
    ('tajine-agneau-petits-pois', 'ginger', 1), ('tajine-agneau-petits-pois', 'coriander', 5), ('tajine-agneau-petits-pois', 'salt', 1),
    ('seffa-poulet', 'vermicelli', 90), ('seffa-poulet', 'chicken_breast', 120), ('seffa-poulet', 'onion', 40),
    ('seffa-poulet', 'butter', 10), ('seffa-poulet', 'cinnamon', 1), ('seffa-poulet', 'sugar', 10), ('seffa-poulet', 'almonds', 15),
    ('seffa-poulet', 'ginger', 1), ('seffa-poulet', 'salt', 1),
    ('tajine-poisson-legumes', 'white_fish', 160), ('tajine-poisson-legumes', 'potato', 120), ('tajine-poisson-legumes', 'tomato', 80),
    ('tajine-poisson-legumes', 'bell_pepper', 50), ('tajine-poisson-legumes', 'carrot', 40), ('tajine-poisson-legumes', 'garlic', 5),
    ('tajine-poisson-legumes', 'parsley', 5), ('tajine-poisson-legumes', 'coriander', 5), ('tajine-poisson-legumes', 'cumin', 1),
    ('tajine-poisson-legumes', 'paprika', 1), ('tajine-poisson-legumes', 'lemon', 10), ('tajine-poisson-legumes', 'olive_oil', 10),
    ('tajine-poisson-legumes', 'salt', 1),
    ('poisson-chermoula-four', 'white_fish', 170), ('poisson-chermoula-four', 'potato', 150), ('poisson-chermoula-four', 'garlic', 5),
    ('poisson-chermoula-four', 'coriander', 5), ('poisson-chermoula-four', 'parsley', 5), ('poisson-chermoula-four', 'cumin', 1),
    ('poisson-chermoula-four', 'paprika', 1), ('poisson-chermoula-four', 'lemon', 15), ('poisson-chermoula-four', 'olive_oil', 10),
    ('poisson-chermoula-four', 'salt', 1),
    ('sardines-farcies', 'sardines', 150), ('sardines-farcies', 'flour', 15), ('sardines-farcies', 'garlic', 5),
    ('sardines-farcies', 'parsley', 5), ('sardines-farcies', 'coriander', 5), ('sardines-farcies', 'cumin', 1),
    ('sardines-farcies', 'paprika', 1), ('sardines-farcies', 'lemon', 10), ('sardines-farcies', 'vegetable_oil', 15),
    ('sardines-farcies', 'salt', 1), ('sardines-farcies', 'tomato', 80),
    ('maakouda', 'potato', 200), ('maakouda', 'eggs', 1), ('maakouda', 'garlic', 5), ('maakouda', 'parsley', 5),
    ('maakouda', 'turmeric', 1), ('maakouda', 'flour', 10), ('maakouda', 'vegetable_oil', 15), ('maakouda', 'salt', 1),
    ('maakouda', 'tomato', 80),
    ('bakoula', 'spinach', 200), ('bakoula', 'garlic', 5), ('bakoula', 'parsley', 5), ('bakoula', 'coriander', 5),
    ('bakoula', 'olive', 20), ('bakoula', 'preserved_lemon', 0.1), ('bakoula', 'olive_oil', 15), ('bakoula', 'cumin', 1),
    ('bakoula', 'paprika', 1), ('bakoula', 'salt', 1), ('bakoula', 'bread', 0.5),
    ('kefta-pommes-de-terre', 'beef', 110), ('kefta-pommes-de-terre', 'potato', 180), ('kefta-pommes-de-terre', 'onion', 30),
    ('kefta-pommes-de-terre', 'tomato', 60), ('kefta-pommes-de-terre', 'parsley', 5), ('kefta-pommes-de-terre', 'cumin', 1),
    ('kefta-pommes-de-terre', 'paprika', 1), ('kefta-pommes-de-terre', 'olive_oil', 10), ('kefta-pommes-de-terre', 'salt', 1),
    ('poulet-mhamer', 'chicken_breast', 180), ('poulet-mhamer', 'potato', 150), ('poulet-mhamer', 'garlic', 5),
    ('poulet-mhamer', 'butter', 10), ('poulet-mhamer', 'paprika', 1), ('poulet-mhamer', 'cumin', 1), ('poulet-mhamer', 'turmeric', 1),
    ('poulet-mhamer', 'coriander', 5), ('poulet-mhamer', 'salt', 1),
    ('riz-poulet-legumes', 'rice', 80), ('riz-poulet-legumes', 'chicken_breast', 120), ('riz-poulet-legumes', 'carrot', 50),
    ('riz-poulet-legumes', 'peas', 50), ('riz-poulet-legumes', 'onion', 30), ('riz-poulet-legumes', 'turmeric', 1),
    ('riz-poulet-legumes', 'olive_oil', 10), ('riz-poulet-legumes', 'salt', 1),
    ('chorba-poulet', 'chicken_breast', 80), ('chorba-poulet', 'vermicelli', 30), ('chorba-poulet', 'tomato', 60),
    ('chorba-poulet', 'carrot', 40), ('chorba-poulet', 'zucchini', 40), ('chorba-poulet', 'onion', 30), ('chorba-poulet', 'celery', 15),
    ('chorba-poulet', 'coriander', 5), ('chorba-poulet', 'turmeric', 1), ('chorba-poulet', 'olive_oil', 5), ('chorba-poulet', 'salt', 1),
    ('soupe-lentilles', 'lentil', 70), ('soupe-lentilles', 'carrot', 50), ('soupe-lentilles', 'onion', 30),
    ('soupe-lentilles', 'potato', 50), ('soupe-lentilles', 'cumin', 1), ('soupe-lentilles', 'olive_oil', 5),
    ('soupe-lentilles', 'salt', 1), ('soupe-lentilles', 'lemon', 5), ('soupe-lentilles', 'bread', 0.5),
    ('tajine-courgettes-pois-chiches', 'zucchini', 150), ('tajine-courgettes-pois-chiches', 'chickpea', 50),
    ('tajine-courgettes-pois-chiches', 'tomato', 80), ('tajine-courgettes-pois-chiches', 'onion', 30),
    ('tajine-courgettes-pois-chiches', 'garlic', 5), ('tajine-courgettes-pois-chiches', 'olive_oil', 10),
    ('tajine-courgettes-pois-chiches', 'cumin', 1), ('tajine-courgettes-pois-chiches', 'paprika', 1),
    ('tajine-courgettes-pois-chiches', 'coriander', 5), ('tajine-courgettes-pois-chiches', 'salt', 1),
    ('salade-lentilles', 'lentil', 70), ('salade-lentilles', 'tomato', 60), ('salade-lentilles', 'onion', 20),
    ('salade-lentilles', 'parsley', 5), ('salade-lentilles', 'olive_oil', 10), ('salade-lentilles', 'lemon', 10),
    ('salade-lentilles', 'cumin', 1), ('salade-lentilles', 'salt', 1),
    ('pates-thon', 'pasta', 100), ('pates-thon', 'tuna', 60), ('pates-thon', 'canned_tomato', 80), ('pates-thon', 'garlic', 5),
    ('pates-thon', 'olive_oil', 10), ('pates-thon', 'olive', 15), ('pates-thon', 'salt', 1),
    ('riz-crevettes', 'rice', 80), ('riz-crevettes', 'shrimp', 100), ('riz-crevettes', 'garlic', 5),
    ('riz-crevettes', 'bell_pepper', 50), ('riz-crevettes', 'onion', 30), ('riz-crevettes', 'olive_oil', 10),
    ('riz-crevettes', 'paprika', 1), ('riz-crevettes', 'salt', 1),
    ('tajine-oeufs-legumes', 'eggs', 2), ('tajine-oeufs-legumes', 'tomato', 100), ('tajine-oeufs-legumes', 'bell_pepper', 60),
    ('tajine-oeufs-legumes', 'onion', 40), ('tajine-oeufs-legumes', 'olive', 15), ('tajine-oeufs-legumes', 'cumin', 1),
    ('tajine-oeufs-legumes', 'paprika', 1), ('tajine-oeufs-legumes', 'olive_oil', 10), ('tajine-oeufs-legumes', 'parsley', 5),
    ('tajine-oeufs-legumes', 'salt', 1), ('tajine-oeufs-legumes', 'bread', 0.5),
    ('couscous-tfaya', 'couscous', 100), ('couscous-tfaya', 'chicken_breast', 130), ('couscous-tfaya', 'onion', 120),
    ('couscous-tfaya', 'raisins', 25), ('couscous-tfaya', 'cinnamon', 1), ('couscous-tfaya', 'honey', 10),
    ('couscous-tfaya', 'butter', 10), ('couscous-tfaya', 'almonds', 10), ('couscous-tfaya', 'ginger', 1), ('couscous-tfaya', 'salt', 1),
    ('tanjia', 'beef', 200), ('tanjia', 'garlic', 8), ('tanjia', 'preserved_lemon', 0.25), ('tanjia', 'cumin', 1),
    ('tanjia', 'olive_oil', 10), ('tanjia', 'butter', 5), ('tanjia', 'salt', 1), ('tanjia', 'bread', 0.5),
    ('rfissa', 'chicken_breast', 150), ('rfissa', 'lentil', 40), ('rfissa', 'onion', 60), ('rfissa', 'flour', 60),
    ('rfissa', 'butter', 15), ('rfissa', 'ginger', 1), ('rfissa', 'turmeric', 1), ('rfissa', 'salt', 1),
    ('pois-chiches-harissa', 'chickpea', 90), ('pois-chiches-harissa', 'canned_tomato', 80), ('pois-chiches-harissa', 'harissa', 8),
    ('pois-chiches-harissa', 'garlic', 5), ('pois-chiches-harissa', 'olive_oil', 10), ('pois-chiches-harissa', 'cumin', 1),
    ('pois-chiches-harissa', 'salt', 1), ('pois-chiches-harissa', 'bread', 0.5)
) as v(slug, code, qty)
join recipes r on r.slug = v.slug
join ingredients i on i.code = v.code;

insert into recipe_steps (recipe_id, position, instruction)
select r.id, v.pos, v.txt
from (values
    ('msemen', 1, 'Petrir farine, semoule, sel et eau ; laisser reposer 10 min.'),
    ('msemen', 2, 'Etaler finement avec huile et beurre, plier en carre.'),
    ('msemen', 3, 'Cuire a la poele des deux cotes ; servir avec le miel.'),
    ('baghrir', 1, 'Mixer semoule, farine, levure, sel, lait et eau ; laisser lever 20 min.'),
    ('baghrir', 2, 'Cuire d''un seul cote a la poele jusqu''a ce que les trous apparaissent.'),
    ('baghrir', 3, 'Napper de beurre fondu et de miel.'),
    ('oeufs-cumin-khobz', 1, 'Cuire les oeufs 9 min, les ecaler.'),
    ('oeufs-cumin-khobz', 2, 'Servir avec cumin, sel, un filet d''huile et du pain.'),
    ('jben-olives-miel', 1, 'Preparer le the a la menthe.'),
    ('jben-olives-miel', 2, 'Servir le jben avec olives, miel et pain.'),
    ('hssoua-belboula', 1, 'Cuire la belboula dans l''eau salee 15 min.'),
    ('hssoua-belboula', 2, 'Ajouter le lait et cuire 10 min ; finir avec le beurre.'),
    ('amlou-khobz', 1, 'Mixer les amandes grillees avec l''huile d''argan et le miel.'),
    ('amlou-khobz', 2, 'Tartiner sur le pain.'),
    ('assida', 1, 'Verser la semoule en pluie dans le lait chaud en remuant.'),
    ('assida', 2, 'Cuire 10 min ; servir avec beurre et miel.'),
    ('omelette-epinards', 1, 'Faire tomber les epinards avec l''oignon dans l''huile.'),
    ('omelette-epinards', 2, 'Ajouter les oeufs battus et cuire 5 min.'),
    ('batbout-thon', 1, 'Petrir farine, semoule, levure, sel et eau ; laisser lever.'),
    ('batbout-thon', 2, 'Cuire les petits pains a la poele, les ouvrir.'),
    ('batbout-thon', 3, 'Garnir de thon, tomate et olives.'),
    ('loubia', 1, 'Utiliser des haricots trempes la veille.'),
    ('loubia', 2, 'Mijoter avec tomate, oignon, ail, epices et huile 35 min.'),
    ('loubia', 3, 'Parsemer de coriandre.'),
    ('tajine-boeuf-pruneaux', 1, 'Faire revenir le boeuf avec oignon et epices, couvrir d''eau, cuire 75 min.'),
    ('tajine-boeuf-pruneaux', 2, 'Cuire les pruneaux avec miel et cannelle 10 min.'),
    ('tajine-boeuf-pruneaux', 3, 'Servir avec amandes grillees et sesame.'),
    ('tajine-agneau-petits-pois', 1, 'Faire revenir l''agneau avec oignon, ail et epices.'),
    ('tajine-agneau-petits-pois', 2, 'Couvrir d''eau et cuire 60 min, ajouter les petits pois 10 min avant la fin.'),
    ('seffa-poulet', 1, 'Cuire le poulet avec oignon, beurre et epices 30 min.'),
    ('seffa-poulet', 2, 'Cuire les vermicelles a la vapeur.'),
    ('seffa-poulet', 3, 'Servir en dome, saupoudre de cannelle, sucre et amandes.'),
    ('tajine-poisson-legumes', 1, 'Mariner le poisson dans la chermoula.'),
    ('tajine-poisson-legumes', 2, 'Disposer pommes de terre, carottes, tomates et poivrons, puis le poisson.'),
    ('tajine-poisson-legumes', 3, 'Cuire a couvert 35 min.'),
    ('poisson-chermoula-four', 1, 'Mariner le poisson dans la chermoula.'),
    ('poisson-chermoula-four', 2, 'Rotir avec les pommes de terre 30 min a 200 degres.'),
    ('sardines-farcies', 1, 'Farcir les sardines ouvertes de chermoula, les refermer deux par deux.'),
    ('sardines-farcies', 2, 'Fariner et frire ; servir avec une salade de tomates.'),
    ('maakouda', 1, 'Ecraser les pommes de terre cuites avec ail, persil, curcuma et oeuf.'),
    ('maakouda', 2, 'Former des galettes, fariner et frire ; servir avec une salade de tomates.'),
    ('bakoula', 1, 'Cuire les epinards a la vapeur et les hacher.'),
    ('bakoula', 2, 'Mijoter avec ail, herbes, epices et huile ; finir avec olives et citron confit.'),
    ('kefta-pommes-de-terre', 1, 'Former des boulettes de kefta aux epices.'),
    ('kefta-pommes-de-terre', 2, 'Disposer avec les pommes de terre et la sauce tomate ; cuire au four 30 min.'),
    ('poulet-mhamer', 1, 'Mariner le poulet avec ail, beurre et epices.'),
    ('poulet-mhamer', 2, 'Cuire a couvert 25 min puis rotir avec les pommes de terre 15 min.'),
    ('riz-poulet-legumes', 1, 'Faire revenir le poulet et l''oignon au curcuma.'),
    ('riz-poulet-legumes', 2, 'Ajouter riz, carottes, petits pois et eau ; cuire 20 min.'),
    ('chorba-poulet', 1, 'Cuire le poulet avec les legumes et les epices 25 min.'),
    ('chorba-poulet', 2, 'Ajouter les vermicelles et cuire 5 min.'),
    ('soupe-lentilles', 1, 'Cuire lentilles, carottes, pommes de terre et oignon 30 min.'),
    ('soupe-lentilles', 2, 'Mixer, ajouter cumin, huile et citron.'),
    ('tajine-courgettes-pois-chiches', 1, 'Faire revenir oignon et ail, ajouter tomate et epices.'),
    ('tajine-courgettes-pois-chiches', 2, 'Ajouter courgettes et pois chiches cuits, mijoter 20 min.'),
    ('salade-lentilles', 1, 'Cuire les lentilles 20 min, les egoutter.'),
    ('salade-lentilles', 2, 'Melanger avec tomate, oignon, persil, citron, huile et cumin.'),
    ('pates-thon', 1, 'Cuire les pates.'),
    ('pates-thon', 2, 'Chauffer la tomate a l''ail, ajouter thon et olives.'),
    ('riz-crevettes', 1, 'Faire sauter crevettes, ail, oignon et poivron au paprika.'),
    ('riz-crevettes', 2, 'Ajouter le riz cuit et melanger.'),
    ('tajine-oeufs-legumes', 1, 'Faire compoter tomates, poivrons et oignons aux epices.'),
    ('tajine-oeufs-legumes', 2, 'Casser les oeufs dessus, ajouter les olives, cuire a couvert 5 min.'),
    ('couscous-tfaya', 1, 'Cuire le poulet en bouillon avec gingembre et sel.'),
    ('couscous-tfaya', 2, 'Caramelliser les oignons avec raisins, miel, cannelle et beurre.'),
    ('couscous-tfaya', 3, 'Cuire le couscous a la vapeur ; servir avec la tfaya et les amandes.'),
    ('tanjia', 1, 'Melanger le boeuf avec ail, citron confit, cumin, huile et beurre dans la jarre.'),
    ('tanjia', 2, 'Cuire tres lentement 4 heures au four doux.'),
    ('rfissa', 1, 'Cuire le poulet avec oignons, lentilles et epices 50 min.'),
    ('rfissa', 2, 'Preparer et effilocher des msemen.'),
    ('rfissa', 3, 'Napper de bouillon, de lentilles et de poulet.'),
    ('pois-chiches-harissa', 1, 'Faire revenir l''ail, ajouter tomate, harissa, cumin et pois chiches cuits.'),
    ('pois-chiches-harissa', 2, 'Mijoter 20 min.')
) as v(slug, pos, txt)
join recipes r on r.slug = v.slug;

insert into recipe_meal_slots (recipe_id, slot)
select r.id, v.slot
from (values
    ('msemen', 'BREAKFAST'), ('msemen', 'SNACK'),
    ('baghrir', 'BREAKFAST'), ('baghrir', 'SNACK'),
    ('oeufs-cumin-khobz', 'BREAKFAST'),
    ('jben-olives-miel', 'BREAKFAST'),
    ('hssoua-belboula', 'BREAKFAST'), ('hssoua-belboula', 'DINNER'),
    ('amlou-khobz', 'BREAKFAST'), ('amlou-khobz', 'SNACK'),
    ('assida', 'BREAKFAST'),
    ('omelette-epinards', 'BREAKFAST'), ('omelette-epinards', 'LUNCH'), ('omelette-epinards', 'DINNER'),
    ('batbout-thon', 'LUNCH'), ('batbout-thon', 'DINNER')
) as v(slug, slot)
join recipes r on r.slug = v.slug;

insert into recipe_meal_slots (recipe_id, slot)
select r.id, s.slot
from recipes r
cross join (values ('LUNCH'), ('DINNER')) as s(slot)
where r.slug in ('loubia', 'tajine-boeuf-pruneaux', 'tajine-agneau-petits-pois', 'seffa-poulet', 'tajine-poisson-legumes',
                 'poisson-chermoula-four', 'sardines-farcies', 'maakouda', 'bakoula', 'kefta-pommes-de-terre',
                 'poulet-mhamer', 'riz-poulet-legumes', 'chorba-poulet', 'soupe-lentilles',
                 'tajine-courgettes-pois-chiches', 'salade-lentilles', 'pates-thon', 'riz-crevettes',
                 'tajine-oeufs-legumes', 'couscous-tfaya', 'tanjia', 'rfissa', 'pois-chiches-harissa');

-- Tags and allergens for the new recipes only (same rules as V7).
create temporary table new_recipes on commit drop as
select id from recipes where slug in (
    'msemen', 'baghrir', 'oeufs-cumin-khobz', 'jben-olives-miel', 'hssoua-belboula', 'amlou-khobz', 'assida',
    'omelette-epinards', 'batbout-thon', 'loubia', 'tajine-boeuf-pruneaux', 'tajine-agneau-petits-pois', 'seffa-poulet',
    'tajine-poisson-legumes', 'poisson-chermoula-four', 'sardines-farcies', 'maakouda', 'bakoula',
    'kefta-pommes-de-terre', 'poulet-mhamer', 'riz-poulet-legumes', 'chorba-poulet', 'soupe-lentilles',
    'tajine-courgettes-pois-chiches', 'salade-lentilles', 'pates-thon', 'riz-crevettes', 'tajine-oeufs-legumes',
    'couscous-tfaya', 'tanjia', 'rfissa', 'pois-chiches-harissa');

insert into recipe_dietary_tags (recipe_id, tag)
select id, 'HALAL' from new_recipes;

insert into recipe_dietary_tags (recipe_id, tag)
select r.id, 'VEGETARIAN' from recipes r
where r.slug in ('msemen', 'baghrir', 'oeufs-cumin-khobz', 'jben-olives-miel', 'hssoua-belboula', 'amlou-khobz',
                 'assida', 'omelette-epinards', 'loubia', 'maakouda', 'bakoula', 'soupe-lentilles',
                 'tajine-courgettes-pois-chiches', 'salade-lentilles', 'tajine-oeufs-legumes', 'pois-chiches-harissa');

insert into recipe_dietary_tags (recipe_id, tag)
select r.id, 'VEGAN' from recipes r
where r.slug in ('loubia', 'bakoula', 'soupe-lentilles', 'tajine-courgettes-pois-chiches', 'salade-lentilles',
                 'pois-chiches-harissa');

insert into recipe_allergens (recipe_id, allergen)
select distinct ri.recipe_id, ia.allergen
from recipe_ingredients ri
join ingredient_allergens ia on ia.ingredient_id = ri.ingredient_id
where ri.recipe_id in (select id from new_recipes);

insert into recipe_dietary_tags (recipe_id, tag)
select n.id, 'GLUTEN_FREE' from new_recipes n
where not exists (select 1 from recipe_allergens a where a.recipe_id = n.id and a.allergen = 'GLUTEN');

insert into recipe_dietary_tags (recipe_id, tag)
select n.id, 'LACTOSE_FREE' from new_recipes n
where not exists (select 1 from recipe_allergens a where a.recipe_id = n.id and a.allergen = 'DAIRY');
