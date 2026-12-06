-- DEV ONLY. Plausible Casablanca retail prices so the planner can be tried locally.
-- These are ESTIMATES, not shelf observations: source = IMPORT, verification = ESTIMATED,
-- and every row carries the note below so it can never pass for a verified price.
-- Remove them all with:  delete from product_prices where note = 'TEST DATA - estimation, non observe';
--
-- Values: MAD centimes per kg / L for G and ML ingredients, per piece for PIECE ingredients.
-- The pack price is derived from the product's pack size.

insert into product_prices (product_id, store_id, price_centimes, currency, observed_on, source,
                            verification, status, note)
select p.id, p.store_id,
       greatest(1, round(case when i.base_unit = 'PIECE' then v.c * p.pack_size
                              else v.c * p.pack_size / 1000 end))::bigint,
       'MAD', current_date, 'IMPORT', 'ESTIMATED', 'APPROVED', 'TEST DATA - estimation, non observe'
from products p
join ingredients i on i.id = p.ingredient_id
join (values
    ('tomato', 800), ('onion', 700), ('potato', 700), ('carrot', 600), ('zucchini', 900),
    ('eggplant', 800), ('bell_pepper', 1200), ('spinach', 1200), ('cabbage', 500),
    ('cauliflower', 800), ('broccoli', 2500), ('scallion', 1500), ('leek', 1000), ('celery', 1200),
    ('turnip', 700), ('canned_tomato', 3000), ('lemon', 3000), ('dates', 5000), ('chickpea', 2200),
    ('lentil', 2000), ('broad_bean', 1800), ('rice', 1600), ('couscous', 1800), ('semolina', 1200),
    ('pasta', 1600), ('flour', 900), ('chicken_breast', 7000), ('chicken_liver', 4500),
    ('beef', 12000), ('lamb', 13500), ('salmon', 22000), ('sardines', 2000), ('shrimp', 14000),
    ('tuna', 11000), ('eggs', 150), ('tofu', 7000), ('milk', 900), ('yogurt', 2500), ('cheese', 9000),
    ('butter', 10000), ('olive_oil', 8500), ('argan_oil', 45000), ('cumin', 10000), ('paprika', 8000),
    ('turmeric', 8000), ('cinnamon', 10000), ('harissa', 5000), ('ginger', 10000), ('honey', 15000),
    ('olive', 3500), ('preserved_lemon', 400), ('garlic', 4000), ('parsley', 2500),
    ('coriander', 2500), ('mint', 2500), ('salt', 400), ('black_pepper', 18000),
    ('vegetable_oil', 2000), ('sugar', 1000), ('green_tea', 12000), ('bread', 150),
    ('white_beans', 2400), ('peas', 3000), ('prunes', 7000), ('raisins', 7000), ('almonds', 14000),
    ('vermicelli', 1800), ('barley_grits', 1400), ('yeast', 7000), ('white_fish', 5000), ('jben', 7000)
) as v(code, c) on v.code = i.code
where p.store_id is not null and p.active
  -- Re-runnable: only products that do not have a test price yet.
  and not exists (select 1 from product_prices pp
                  where pp.product_id = p.id and pp.note = 'TEST DATA - estimation, non observe');
