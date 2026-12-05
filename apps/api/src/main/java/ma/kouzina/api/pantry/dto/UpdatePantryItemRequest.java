package ma.kouzina.api.pantry.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record UpdatePantryItemRequest(
        BigDecimal quantity,
        String unit,
        LocalDate expiresOn) {
}
