-- Phase 3: seed recipes (Moroccan classics + a few international dishes).
-- Quantities are PER SERVING, in the ingredient's base unit (G, ML or PIECE).
-- Allergens and GLUTEN_FREE / LACTOSE_FREE tags are derived from ingredient allergens, never typed by hand.

insert into recipes (slug, name, cuisine, description, servings, prep_minutes, cook_minutes, difficulty, is_public, source)
values
    ('bissara',                  'Bissara (soupe de feves)',                     'MOROCCAN',      'Veloute de feves seches a l''huile d''olive et au cumin.', 1, 10, 30, 'EASY',   true, 'SEED'),
    ('omelette-tomates',         'Omelette aux tomates',                         'MOROCCAN',      'Oeufs cuits dans une sauce tomate epicee.',               1,  5, 10, 'EASY',   true, 'SEED'),
    ('ftour-zitoune',            'Pain, huile d''olive, olives et the',          'MOROCCAN',      'Petit-dejeuner traditionnel avec the a la menthe.',       1,  5,  5, 'EASY',   true, 'SEED'),
    ('harcha',                   'Harcha (galette de semoule)',                  'MOROCCAN',      'Galette de semoule au beurre, cuite a la poele.',         1, 10, 20, 'MEDIUM', true, 'SEED'),
    ('yaourt-dattes-miel',       'Yaourt, dattes et miel',                       'MOROCCAN',      'Petit-dejeuner rapide sans cuisson.',                     1,  5,  0, 'EASY',   true, 'SEED'),
    ('lentilles-marocaine',      'Lentilles a la marocaine',                     'MOROCCAN',      'Lentilles mijotees a la tomate et aux epices.',           1, 10, 30, 'EASY',   true, 'SEED'),
    ('pois-chiches-epinards',    'Pois chiches aux epinards',                    'MOROCCAN',      'Pois chiches (trempes la veille) et epinards a la tomate.', 1, 10, 30, 'EASY', true, 'SEED'),
    ('tajine-poulet-legumes',    'Tajine de poulet aux legumes',                 'MOROCCAN',      'Poulet, pommes de terre et carottes au curcuma.',         1, 15, 30, 'MEDIUM', true, 'SEED'),
    ('tajine-kefta',             'Tajine de kefta aux oeufs',                    'MOROCCAN',      'Boulettes de boeuf en sauce tomate, oeufs poches.',       1, 15, 25, 'MEDIUM', true, 'SEED'),
    ('couscous-legumes',         'Couscous aux sept legumes',                    'MOROCCAN',      'Couscous vapeur, bouillon de legumes et pois chiches.',   1, 20, 60, 'MEDIUM', true, 'SEED'),
    ('couscous-poulet',          'Couscous au poulet',                           'MOROCCAN',      'Couscous vapeur au poulet et aux legumes.',               1, 20, 70, 'MEDIUM', true, 'SEED'),
    ('tajine-sardines',          'Tajine de sardines',                           'MOROCCAN',      'Sardines a la chermoula en sauce tomate et poivrons.',    1, 15, 25, 'MEDIUM', true, 'SEED'),
    ('harira',                   'Harira',                                       'MOROCCAN',      'Soupe de lentilles, pois chiches, tomate et viande.',     1, 20, 60, 'MEDIUM', true, 'SEED'),
    ('zaalouk',                  'Zaalouk (caviar d''aubergines)',               'MOROCCAN',      'Aubergines et tomates ecrasees, servies avec du pain.',   1, 10, 25, 'EASY',   true, 'SEED'),
    ('taktouka',                 'Taktouka (poivrons et tomates)',               'MOROCCAN',      'Poivrons grilles et tomates mijotees.',                   1, 10, 20, 'EASY',   true, 'SEED'),
    ('tortilla-pommes-de-terre', 'Omelette aux pommes de terre',                 'INTERNATIONAL', 'Omelette epaisse aux pommes de terre et oignons.',        1, 10, 20, 'EASY',   true, 'SEED'),
    ('riz-thon-legumes',         'Riz aux legumes et thon',                      'INTERNATIONAL', 'Riz saute aux poivrons, carottes et thon.',               1, 10, 20, 'EASY',   true, 'SEED'),
    ('pates-tomate',             'Pates a la sauce tomate',                      'ITALIAN',       'Pates, sauce tomate a l''ail et fromage rape.',           1,  5, 15, 'EASY',   true, 'SEED'),
    ('salade-marocaine-oeufs',   'Salade marocaine aux oeufs durs',              'MOROCCAN',      'Tomates, oignons et poivrons au citron, oeufs durs.',     1, 15, 10, 'EASY',   true, 'SEED'),
    ('tajine-poulet-citron',     'Tajine de poulet au citron confit et olives',  'MOROCCAN',      'Le classique au citron confit et aux olives.',            1, 15, 50, 'MEDIUM', true, 'SEED'),
    ('kefta-riz',                'Brochettes de kefta et riz',                   'MOROCCAN',      'Kefta epicee grillee, riz blanc.',                        1, 15, 20, 'EASY',   true, 'SEED'),
    ('soupe-legumes',            'Soupe de legumes',                             'MOROCCAN',      'Soupe mixee de legumes de saison.',                       1, 10, 25, 'EASY',   true, 'SEED'),
    ('foie-chermoula',           'Foie de poulet a la chermoula',                'MOROCCAN',      'Foie de poulet saute a l''ail, cumin et coriandre.',      1, 10, 10, 'EASY',   true, 'SEED'),
    ('crevettes-pil-pil',        'Crevettes pil-pil',                            'MOROCCAN',      'Crevettes a l''ail et a la harissa.',                     1, 10, 10, 'EASY',   true, 'SEED'),
    ('saumon-riz-epinards',      'Saumon, riz et epinards',                      'INTERNATIONAL', 'Pave de saumon au citron, riz et epinards.',              1, 10, 20, 'EASY',   true, 'SEED'),
    ('tofu-saute-riz',           'Tofu saute aux legumes et riz',                'ASIAN',         'Tofu, brocoli et carottes sautes au gingembre.',          1, 10, 15, 'EASY',   true, 'SEED'),
    ('gratin-chou-fleur',        'Gratin de chou-fleur',                         'FRENCH',        'Chou-fleur a la bechamel et au fromage.',                 1, 15, 30, 'EASY',   true, 'SEED');

insert into recipe_ingredients (recipe_id, ingredient_id, quantity)
select r.id, i.id, v.qty
from (values
    ('bissara', 'broad_bean', 80), ('bissara', 'garlic', 5), ('bissara', 'olive_oil', 10), ('bissara', 'cumin', 1),
    ('bissara', 'paprika', 1), ('bissara', 'salt', 2), ('bissara', 'bread', 0.5),

    ('omelette-tomates', 'eggs', 2), ('omelette-tomates', 'tomato', 80), ('omelette-tomates', 'onion', 30),
    ('omelette-tomates', 'olive_oil', 5), ('omelette-tomates', 'cumin', 1), ('omelette-tomates', 'salt', 1),
    ('omelette-tomates', 'bread', 0.5),

    ('ftour-zitoune', 'bread', 0.5), ('ftour-zitoune', 'olive_oil', 15), ('ftour-zitoune', 'olive', 30),
    ('ftour-zitoune', 'green_tea', 3), ('ftour-zitoune', 'mint', 5), ('ftour-zitoune', 'sugar', 15),

    ('harcha', 'semolina', 80), ('harcha', 'butter', 10), ('harcha', 'milk', 40), ('harcha', 'sugar', 5), ('harcha', 'salt', 1),

    ('yaourt-dattes-miel', 'yogurt', 110), ('yaourt-dattes-miel', 'dates', 30), ('yaourt-dattes-miel', 'honey', 10),

    ('lentilles-marocaine', 'lentil', 80), ('lentilles-marocaine', 'tomato', 60), ('lentilles-marocaine', 'onion', 30),
    ('lentilles-marocaine', 'garlic', 5), ('lentilles-marocaine', 'olive_oil', 10), ('lentilles-marocaine', 'cumin', 1),
    ('lentilles-marocaine', 'paprika', 1), ('lentilles-marocaine', 'coriander', 5), ('lentilles-marocaine', 'salt', 2),
    ('lentilles-marocaine', 'bread', 0.5),

    ('pois-chiches-epinards', 'chickpea', 80), ('pois-chiches-epinards', 'spinach', 120), ('pois-chiches-epinards', 'tomato', 60),
    ('pois-chiches-epinards', 'onion', 30), ('pois-chiches-epinards', 'garlic', 5), ('pois-chiches-epinards', 'olive_oil', 10),
    ('pois-chiches-epinards', 'cumin', 1), ('pois-chiches-epinards', 'paprika', 1), ('pois-chiches-epinards', 'salt', 2),

    ('tajine-poulet-legumes', 'chicken_breast', 150), ('tajine-poulet-legumes', 'potato', 150), ('tajine-poulet-legumes', 'carrot', 80),
    ('tajine-poulet-legumes', 'onion', 50), ('tajine-poulet-legumes', 'tomato', 50), ('tajine-poulet-legumes', 'garlic', 5),
    ('tajine-poulet-legumes', 'olive_oil', 10), ('tajine-poulet-legumes', 'turmeric', 1), ('tajine-poulet-legumes', 'ginger', 1),
    ('tajine-poulet-legumes', 'coriander', 5), ('tajine-poulet-legumes', 'salt', 2),

    ('tajine-kefta', 'beef', 120), ('tajine-kefta', 'tomato', 150), ('tajine-kefta', 'onion', 40), ('tajine-kefta', 'eggs', 1),
    ('tajine-kefta', 'garlic', 5), ('tajine-kefta', 'cumin', 1), ('tajine-kefta', 'paprika', 1), ('tajine-kefta', 'parsley', 5),
    ('tajine-kefta', 'olive_oil', 10), ('tajine-kefta', 'salt', 2), ('tajine-kefta', 'bread', 0.5),

    ('couscous-legumes', 'couscous', 100), ('couscous-legumes', 'carrot', 80), ('couscous-legumes', 'zucchini', 80),
    ('couscous-legumes', 'turnip', 60), ('couscous-legumes', 'cabbage', 60), ('couscous-legumes', 'chickpea', 30),
    ('couscous-legumes', 'onion', 40), ('couscous-legumes', 'tomato', 40), ('couscous-legumes', 'olive_oil', 10),
    ('couscous-legumes', 'turmeric', 1), ('couscous-legumes', 'ginger', 1), ('couscous-legumes', 'coriander', 5),
    ('couscous-legumes', 'salt', 2),

    ('couscous-poulet', 'couscous', 100), ('couscous-poulet', 'chicken_breast', 150), ('couscous-poulet', 'carrot', 80),
    ('couscous-poulet', 'zucchini', 80), ('couscous-poulet', 'turnip', 60), ('couscous-poulet', 'onion', 40),
    ('couscous-poulet', 'tomato', 40), ('couscous-poulet', 'butter', 10), ('couscous-poulet', 'turmeric', 1),
    ('couscous-poulet', 'ginger', 1), ('couscous-poulet', 'salt', 2),

    ('tajine-sardines', 'sardines', 150), ('tajine-sardines', 'tomato', 100), ('tajine-sardines', 'bell_pepper', 50),
    ('tajine-sardines', 'garlic', 5), ('tajine-sardines', 'parsley', 5), ('tajine-sardines', 'coriander', 5),
    ('tajine-sardines', 'cumin', 1), ('tajine-sardines', 'paprika', 1), ('tajine-sardines', 'olive_oil', 10),
    ('tajine-sardines', 'lemon', 10), ('tajine-sardines', 'salt', 2), ('tajine-sardines', 'bread', 0.5),

    ('harira', 'lentil', 25), ('harira', 'chickpea', 25), ('harira', 'tomato', 100), ('harira', 'celery', 20),
    ('harira', 'onion', 30), ('harira', 'beef', 40), ('harira', 'flour', 10), ('harira', 'coriander', 5),
    ('harira', 'parsley', 5), ('harira', 'ginger', 1), ('harira', 'turmeric', 1), ('harira', 'cinnamon', 1),
    ('harira', 'olive_oil', 5), ('harira', 'salt', 2),

    ('zaalouk', 'eggplant', 200), ('zaalouk', 'tomato', 100), ('zaalouk', 'garlic', 5), ('zaalouk', 'cumin', 1),
    ('zaalouk', 'paprika', 1), ('zaalouk', 'olive_oil', 15), ('zaalouk', 'coriander', 5), ('zaalouk', 'salt', 2),
    ('zaalouk', 'bread', 0.5),

    ('taktouka', 'bell_pepper', 150), ('taktouka', 'tomato', 150), ('taktouka', 'garlic', 5), ('taktouka', 'paprika', 1),
    ('taktouka', 'cumin', 1), ('taktouka', 'olive_oil', 15), ('taktouka', 'parsley', 5), ('taktouka', 'salt', 2),
    ('taktouka', 'bread', 0.5),

    ('tortilla-pommes-de-terre', 'eggs', 2), ('tortilla-pommes-de-terre', 'potato', 150), ('tortilla-pommes-de-terre', 'onion', 40),
    ('tortilla-pommes-de-terre', 'olive_oil', 15), ('tortilla-pommes-de-terre', 'parsley', 5), ('tortilla-pommes-de-terre', 'salt', 2),

    ('riz-thon-legumes', 'rice', 80), ('riz-thon-legumes', 'tuna', 60), ('riz-thon-legumes', 'bell_pepper', 50),
    ('riz-thon-legumes', 'carrot', 50), ('riz-thon-legumes', 'onion', 30), ('riz-thon-legumes', 'olive_oil', 10),
    ('riz-thon-legumes', 'salt', 2),

    ('pates-tomate', 'pasta', 100), ('pates-tomate', 'canned_tomato', 100), ('pates-tomate', 'onion', 30),
    ('pates-tomate', 'garlic', 5), ('pates-tomate', 'olive_oil', 10), ('pates-tomate', 'cheese', 15), ('pates-tomate', 'salt', 2),

    ('salade-marocaine-oeufs', 'tomato', 150), ('salade-marocaine-oeufs', 'onion', 30), ('salade-marocaine-oeufs', 'bell_pepper', 50),
    ('salade-marocaine-oeufs', 'eggs', 1), ('salade-marocaine-oeufs', 'olive_oil', 10), ('salade-marocaine-oeufs', 'lemon', 10),
    ('salade-marocaine-oeufs', 'parsley', 5), ('salade-marocaine-oeufs', 'salt', 1), ('salade-marocaine-oeufs', 'bread', 0.5),

    ('tajine-poulet-citron', 'chicken_breast', 180), ('tajine-poulet-citron', 'preserved_lemon', 0.25), ('tajine-poulet-citron', 'olive', 30),
    ('tajine-poulet-citron', 'onion', 60), ('tajine-poulet-citron', 'garlic', 5), ('tajine-poulet-citron', 'ginger', 1),
    ('tajine-poulet-citron', 'turmeric', 1), ('tajine-poulet-citron', 'olive_oil', 10), ('tajine-poulet-citron', 'coriander', 5),
    ('tajine-poulet-citron', 'salt', 1),

    ('kefta-riz', 'beef', 120), ('kefta-riz', 'rice', 80), ('kefta-riz', 'onion', 30), ('kefta-riz', 'parsley', 5),
    ('kefta-riz', 'cumin', 1), ('kefta-riz', 'paprika', 1), ('kefta-riz', 'vegetable_oil', 5), ('kefta-riz', 'salt', 2),

    ('soupe-legumes', 'potato', 100), ('soupe-legumes', 'carrot', 80), ('soupe-legumes', 'zucchini', 80),
    ('soupe-legumes', 'onion', 40), ('soupe-legumes', 'celery', 30), ('soupe-legumes', 'olive_oil', 5),
    ('soupe-legumes', 'salt', 2), ('soupe-legumes', 'bread', 0.5),

    ('foie-chermoula', 'chicken_liver', 120), ('foie-chermoula', 'garlic', 5), ('foie-chermoula', 'cumin', 1),
    ('foie-chermoula', 'paprika', 1), ('foie-chermoula', 'coriander', 5), ('foie-chermoula', 'olive_oil', 10),
    ('foie-chermoula', 'lemon', 10), ('foie-chermoula', 'salt', 1), ('foie-chermoula', 'bread', 0.5),

    ('crevettes-pil-pil', 'shrimp', 120), ('crevettes-pil-pil', 'garlic', 10), ('crevettes-pil-pil', 'harissa', 10),
    ('crevettes-pil-pil', 'olive_oil', 15), ('crevettes-pil-pil', 'paprika', 1), ('crevettes-pil-pil', 'parsley', 5),
    ('crevettes-pil-pil', 'salt', 1), ('crevettes-pil-pil', 'bread', 0.5),

    ('saumon-riz-epinards', 'salmon', 150), ('saumon-riz-epinards', 'rice', 80), ('saumon-riz-epinards', 'spinach', 80),
    ('saumon-riz-epinards', 'lemon', 10), ('saumon-riz-epinards', 'olive_oil', 5), ('saumon-riz-epinards', 'salt', 1),
    ('saumon-riz-epinards', 'black_pepper', 1),

    ('tofu-saute-riz', 'tofu', 120), ('tofu-saute-riz', 'broccoli', 100), ('tofu-saute-riz', 'carrot', 50),
    ('tofu-saute-riz', 'rice', 80), ('tofu-saute-riz', 'ginger', 1), ('tofu-saute-riz', 'garlic', 5),
    ('tofu-saute-riz', 'vegetable_oil', 10), ('tofu-saute-riz', 'salt', 1),

    ('gratin-chou-fleur', 'cauliflower', 200), ('gratin-chou-fleur', 'milk', 100), ('gratin-chou-fleur', 'butter', 10),
    ('gratin-chou-fleur', 'flour', 10), ('gratin-chou-fleur', 'cheese', 30), ('gratin-chou-fleur', 'salt', 1),
    ('gratin-chou-fleur', 'black_pepper', 1)
) as v(slug, code, qty)
join recipes r on r.slug = v.slug
join ingredients i on i.code = v.code;

insert into recipe_steps (recipe_id, position, instruction)
select r.id, v.pos, v.txt
from (values
    ('bissara', 1, 'Faire tremper les feves la veille, puis les rincer.'),
    ('bissara', 2, 'Cuire les feves avec l''ail dans de l''eau salee 30 min, puis mixer.'),
    ('bissara', 3, 'Servir avec un filet d''huile d''olive, cumin, paprika et pain.'),
    ('omelette-tomates', 1, 'Faire revenir l''oignon dans l''huile, ajouter la tomate rapee et le cumin.'),
    ('omelette-tomates', 2, 'Casser les oeufs dans la sauce, couvrir et cuire 5 min.'),
    ('ftour-zitoune', 1, 'Preparer le the vert avec la menthe et le sucre.'),
    ('ftour-zitoune', 2, 'Servir le pain avec l''huile d''olive et les olives.'),
    ('harcha', 1, 'Melanger semoule, sucre, sel et beurre fondu, puis ajouter le lait.'),
    ('harcha', 2, 'Former des galettes et cuire 8 a 10 min par face a feu doux.'),
    ('yaourt-dattes-miel', 1, 'Denoyauter et couper les dattes.'),
    ('yaourt-dattes-miel', 2, 'Servir sur le yaourt avec le miel.'),
    ('lentilles-marocaine', 1, 'Rincer les lentilles. Faire revenir oignon et ail dans l''huile.'),
    ('lentilles-marocaine', 2, 'Ajouter tomates, epices, lentilles et eau. Cuire 30 min.'),
    ('lentilles-marocaine', 3, 'Parsemer de coriandre et servir avec du pain.'),
    ('pois-chiches-epinards', 1, 'Utiliser des pois chiches trempes la veille.'),
    ('pois-chiches-epinards', 2, 'Faire revenir oignon et ail, ajouter tomate, epices et pois chiches. Cuire 25 min.'),
    ('pois-chiches-epinards', 3, 'Ajouter les epinards en fin de cuisson.'),
    ('tajine-poulet-legumes', 1, 'Mariner le poulet avec ail, curcuma, gingembre, sel et huile.'),
    ('tajine-poulet-legumes', 2, 'Disposer oignon, poulet, pommes de terre, carottes et tomates dans le tajine.'),
    ('tajine-poulet-legumes', 3, 'Cuire a couvert 30 min a feu moyen. Parsemer de coriandre.'),
    ('tajine-kefta', 1, 'Melanger la viande hachee avec persil, cumin, paprika et sel. Former des boulettes.'),
    ('tajine-kefta', 2, 'Preparer la sauce tomate a l''ail, y cuire les boulettes 15 min.'),
    ('tajine-kefta', 3, 'Casser les oeufs dessus et cuire 5 min a couvert.'),
    ('couscous-legumes', 1, 'Preparer le bouillon avec oignon, tomate, epices et pois chiches.'),
    ('couscous-legumes', 2, 'Ajouter les legumes selon leur temps de cuisson.'),
    ('couscous-legumes', 3, 'Cuire le couscous a la vapeur en trois fois au-dessus du bouillon.'),
    ('couscous-poulet', 1, 'Faire revenir le poulet avec oignon, beurre et epices.'),
    ('couscous-poulet', 2, 'Ajouter eau, tomate et legumes ; cuire 45 min.'),
    ('couscous-poulet', 3, 'Cuire le couscous a la vapeur et servir avec le bouillon.'),
    ('tajine-sardines', 1, 'Preparer la chermoula : ail, persil, coriandre, cumin, paprika, citron, huile.'),
    ('tajine-sardines', 2, 'Mariner les sardines dans la moitie de la chermoula.'),
    ('tajine-sardines', 3, 'Cuire sur un lit de tomates et poivrons avec le reste de chermoula, 25 min.'),
    ('harira', 1, 'Faire revenir la viande avec oignon, celeri et epices.'),
    ('harira', 2, 'Ajouter tomates mixees, lentilles, pois chiches et eau. Cuire 50 min.'),
    ('harira', 3, 'Lier avec la farine delayee dans de l''eau, ajouter les herbes.'),
    ('zaalouk', 1, 'Cuire les aubergines a l''eau ou au four, les ecraser.'),
    ('zaalouk', 2, 'Mijoter avec tomates, ail, epices et huile jusqu''a evaporation.'),
    ('taktouka', 1, 'Griller et peler les poivrons, les couper en lanieres.'),
    ('taktouka', 2, 'Mijoter avec tomates, ail, epices et huile 15 min.'),
    ('tortilla-pommes-de-terre', 1, 'Cuire les pommes de terre et l''oignon en rondelles dans l''huile.'),
    ('tortilla-pommes-de-terre', 2, 'Ajouter les oeufs battus, cuire des deux cotes.'),
    ('riz-thon-legumes', 1, 'Cuire le riz.'),
    ('riz-thon-legumes', 2, 'Faire sauter oignon, carottes et poivrons, ajouter le riz et le thon.'),
    ('pates-tomate', 1, 'Cuire les pates.'),
    ('pates-tomate', 2, 'Faire revenir oignon et ail, ajouter la tomate et reduire 10 min.'),
    ('pates-tomate', 3, 'Melanger et servir avec le fromage.'),
    ('salade-marocaine-oeufs', 1, 'Cuire les oeufs 10 min.'),
    ('salade-marocaine-oeufs', 2, 'Couper tomates, oignon et poivron en des, assaisonner au citron et a l''huile.'),
    ('tajine-poulet-citron', 1, 'Mariner le poulet avec ail, gingembre, curcuma et huile.'),
    ('tajine-poulet-citron', 2, 'Cuire sur un lit d''oignons 40 min a couvert.'),
    ('tajine-poulet-citron', 3, 'Ajouter citron confit et olives, cuire 10 min de plus.'),
    ('kefta-riz', 1, 'Melanger la viande avec oignon rape, persil et epices ; former les brochettes.'),
    ('kefta-riz', 2, 'Griller les brochettes, servir avec le riz cuit.'),
    ('soupe-legumes', 1, 'Eplucher et couper les legumes.'),
    ('soupe-legumes', 2, 'Cuire 25 min dans l''eau salee, mixer, ajouter l''huile.'),
    ('foie-chermoula', 1, 'Couper le foie en des, mariner dans ail, epices, coriandre et citron.'),
    ('foie-chermoula', 2, 'Sauter a feu vif 8 a 10 min.'),
    ('crevettes-pil-pil', 1, 'Chauffer l''huile avec ail, harissa et paprika.'),
    ('crevettes-pil-pil', 2, 'Ajouter les crevettes, cuire 5 min, parsemer de persil.'),
    ('saumon-riz-epinards', 1, 'Cuire le riz.'),
    ('saumon-riz-epinards', 2, 'Cuire le saumon a la poele, arroser de citron.'),
    ('saumon-riz-epinards', 3, 'Faire tomber les epinards 2 min.'),
    ('tofu-saute-riz', 1, 'Cuire le riz.'),
    ('tofu-saute-riz', 2, 'Sauter le tofu en des, puis brocoli et carottes avec ail et gingembre.'),
    ('gratin-chou-fleur', 1, 'Cuire le chou-fleur 10 min a l''eau salee.'),
    ('gratin-chou-fleur', 2, 'Preparer une bechamel avec beurre, farine et lait.'),
    ('gratin-chou-fleur', 3, 'Napper, couvrir de fromage et gratiner 20 min.')
) as v(slug, pos, txt)
join recipes r on r.slug = v.slug;

insert into recipe_meal_slots (recipe_id, slot)
select r.id, v.slot
from (values
    ('bissara', 'BREAKFAST'), ('bissara', 'LUNCH'), ('bissara', 'DINNER'),
    ('omelette-tomates', 'BREAKFAST'), ('omelette-tomates', 'DINNER'),
    ('ftour-zitoune', 'BREAKFAST'),
    ('harcha', 'BREAKFAST'), ('harcha', 'SNACK'),
    ('yaourt-dattes-miel', 'BREAKFAST'), ('yaourt-dattes-miel', 'SNACK')
) as v(slug, slot)
join recipes r on r.slug = v.slug;

insert into recipe_meal_slots (recipe_id, slot)
select r.id, s.slot
from recipes r
cross join (values ('LUNCH'), ('DINNER')) as s(slot)
where r.slug not in ('bissara', 'omelette-tomates', 'ftour-zitoune', 'harcha', 'yaourt-dattes-miel');

-- Diet tags typed by hand only where they cannot be derived (meat/fish/animal products).
insert into recipe_dietary_tags (recipe_id, tag)
select r.id, 'HALAL' from recipes r;

insert into recipe_dietary_tags (recipe_id, tag)
select r.id, 'VEGETARIAN' from recipes r
where r.slug in ('bissara', 'omelette-tomates', 'ftour-zitoune', 'harcha', 'yaourt-dattes-miel',
                 'lentilles-marocaine', 'pois-chiches-epinards', 'couscous-legumes', 'zaalouk', 'taktouka',
                 'tortilla-pommes-de-terre', 'pates-tomate', 'salade-marocaine-oeufs', 'soupe-legumes',
                 'tofu-saute-riz', 'gratin-chou-fleur');

insert into recipe_dietary_tags (recipe_id, tag)
select r.id, 'VEGAN' from recipes r
where r.slug in ('bissara', 'ftour-zitoune', 'lentilles-marocaine', 'pois-chiches-epinards', 'couscous-legumes',
                 'zaalouk', 'taktouka', 'soupe-legumes', 'tofu-saute-riz');

-- Allergens derived from ingredients.
insert into recipe_allergens (recipe_id, allergen)
select distinct ri.recipe_id, ia.allergen
from recipe_ingredients ri
join ingredient_allergens ia on ia.ingredient_id = ri.ingredient_id;

insert into recipe_dietary_tags (recipe_id, tag)
select r.id, 'GLUTEN_FREE' from recipes r
where not exists (select 1 from recipe_allergens a where a.recipe_id = r.id and a.allergen = 'GLUTEN');

insert into recipe_dietary_tags (recipe_id, tag)
select r.id, 'LACTOSE_FREE' from recipes r
where not exists (select 1 from recipe_allergens a where a.recipe_id = r.id and a.allergen = 'DAIRY');
