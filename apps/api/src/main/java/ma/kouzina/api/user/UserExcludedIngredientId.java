package ma.kouzina.api.user;

import java.io.Serializable;

public final class UserExcludedIngredientId implements Serializable {

    private Long userId;
    private Long ingredientId;

    public UserExcludedIngredientId() {
    }

    public UserExcludedIngredientId(Long userId, Long ingredientId) {
        this.userId = userId;
        this.ingredientId = ingredientId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getIngredientId() {
        return ingredientId;
    }

    public void setIngredientId(Long ingredientId) {
        this.ingredientId = ingredientId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UserExcludedIngredientId that)) {
            return false;
        }
        return java.util.Objects.equals(userId, that.userId) && java.util.Objects.equals(ingredientId, that.ingredientId);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(userId, ingredientId);
    }
}
