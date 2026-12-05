package ma.kouzina.api.budget.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import ma.kouzina.api.budget.Budget;

public record BudgetResponse(
        Long id,
        Long householdId,
        Long amountCentimes,
        String currency,
        String periodType,
        LocalDate startsOn,
        LocalDate endsOn,
        BigDecimal reservePercent,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static BudgetResponse from(Budget budget) {
        return new BudgetResponse(
                budget.getId(),
                budget.getHouseholdId(),
                budget.getAmountCentimes(),
                budget.getCurrency(),
                budget.getPeriodType(),
                budget.getStartsOn(),
                budget.getEndsOn(),
                budget.getReservePercent(),
                budget.isActive(),
                budget.getCreatedAt(),
                budget.getUpdatedAt());
    }
}
