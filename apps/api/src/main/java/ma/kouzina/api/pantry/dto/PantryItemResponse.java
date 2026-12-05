package ma.kouzina.api.pantry.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record PantryItemResponse(
        Long id,
        Long householdId,
        Long ingredientId,
        String ingredientCode,
        String ingredientName,
        BigDecimal quantity,
        String unit,
        LocalDate expiresOn,
        Instant addedAt) {
}
