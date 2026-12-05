package ma.kouzina.api.budget.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateBudgetRequest(
        Long amountCentimes,
        String currency,
        String periodType,
        LocalDate startsOn,
        LocalDate endsOn,
        BigDecimal reservePercent) {
}
