-- Shrimp was missing its crustacean classification in the original seed.
INSERT INTO ingredient_allergens(ingredient_id,allergen)
SELECT id,'CRUSTACEAN' FROM ingredients WHERE code='shrimp'
ON CONFLICT DO NOTHING;
INSERT INTO recipe_allergens(recipe_id,allergen)
SELECT DISTINCT ri.recipe_id,ia.allergen
FROM recipe_ingredients ri JOIN ingredient_allergens ia ON ia.ingredient_id=ri.ingredient_id
ON CONFLICT DO NOTHING;
