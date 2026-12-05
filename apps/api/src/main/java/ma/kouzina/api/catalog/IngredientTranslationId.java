package ma.kouzina.api.catalog;

import java.io.Serializable;

public final class IngredientTranslationId implements Serializable {

    private Long ingredientId;
    private String locale;

    public IngredientTranslationId() {
    }

    public IngredientTranslationId(Long ingredientId, String locale) {
        this.ingredientId = ingredientId;
        this.locale = locale;
    }

    public Long getIngredientId() {
        return ingredientId;
    }

    public void setIngredientId(Long ingredientId) {
        this.ingredientId = ingredientId;
    }

    public String getLocale() {
        return locale;
    }

    public void setLocale(String locale) {
        this.locale = locale;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof IngredientTranslationId that)) return false;
        return java.util.Objects.equals(ingredientId, that.ingredientId)
                && java.util.Objects.equals(locale, that.locale);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(ingredientId, locale);
    }
}
