package ma.kouzina.api.catalog;

import java.io.Serializable;

public final class IngredientAllergenId implements Serializable {

    private Long ingredientId;
    private String allergen;

    public IngredientAllergenId() {
    }

    public IngredientAllergenId(Long ingredientId, String allergen) {
        this.ingredientId = ingredientId;
        this.allergen = allergen;
    }

    public Long getIngredientId() {
        return ingredientId;
    }

    public void setIngredientId(Long ingredientId) {
        this.ingredientId = ingredientId;
    }

    public String getAllergen() {
        return allergen;
    }

    public void setAllergen(String allergen) {
        this.allergen = allergen;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof IngredientAllergenId that)) return false;
        return java.util.Objects.equals(ingredientId, that.ingredientId)
                && java.util.Objects.equals(allergen, that.allergen);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(ingredientId, allergen);
    }
}
