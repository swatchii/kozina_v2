package ma.kouzina.api.pantry.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record AddPantryItemRequest(
        @NotNull Long ingredientId,
        @NotNull @Positive BigDecimal quantity,
        String unit,
        LocalDate expiresOn) {
}
