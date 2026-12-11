-- Synthetic prices exclusively for the disposable browser-test database.
-- Never import this fixture into a production price catalog.
INSERT INTO product_prices(product_id,store_id,price_centimes,currency,observed_on,source,verification,status,note)
SELECT p.id,p.store_id,greatest(1,round(CASE WHEN i.base_unit='PIECE' THEN 500*p.pack_size ELSE 500*p.pack_size/1000 END))::bigint,
       'MAD',current_date,'ADMIN','VERIFIED','APPROVED','SYNTHETIC_E2E_COMBINED_ONLY'
FROM products p JOIN ingredients i ON i.id=p.ingredient_id
WHERE p.active AND p.store_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM product_prices x WHERE x.product_id=p.id AND x.status='APPROVED');
