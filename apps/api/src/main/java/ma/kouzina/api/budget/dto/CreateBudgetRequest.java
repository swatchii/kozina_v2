package ma.kouzina.api.budget.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateBudgetRequest(
        @NotNull Long amountCentimes,
        String currency,
        String periodType,
        LocalDate startsOn,
        LocalDate endsOn,
        BigDecimal reservePercent) {
}
