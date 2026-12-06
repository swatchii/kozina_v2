package ma.kouzina.api.plan.dto;

import jakarta.validation.constraints.NotNull;

public record LockMealRequest(@NotNull Boolean locked) {
}
