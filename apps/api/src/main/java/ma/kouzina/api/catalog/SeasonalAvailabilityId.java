package ma.kouzina.api.catalog;

import java.io.Serializable;

public final class SeasonalAvailabilityId implements Serializable {

    private Long ingredientId;
    private Short month;

    public SeasonalAvailabilityId() {
    }

    public SeasonalAvailabilityId(Long ingredientId, Short month) {
        this.ingredientId = ingredientId;
        this.month = month;
    }

    public Long getIngredientId() {
        return ingredientId;
    }

    public void setIngredientId(Long ingredientId) {
        this.ingredientId = ingredientId;
    }

    public Short getMonth() {
        return month;
    }

    public void setMonth(Short month) {
        this.month = month;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SeasonalAvailabilityId that)) return false;
        return java.util.Objects.equals(ingredientId, that.ingredientId)
                && java.util.Objects.equals(month, that.month);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(ingredientId, month);
    }
}
