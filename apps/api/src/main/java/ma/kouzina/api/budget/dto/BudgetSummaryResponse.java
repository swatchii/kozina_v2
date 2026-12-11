package ma.kouzina.api.budget.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record BudgetSummaryResponse(
        Long id,
        Long householdId,
        Long amountCentimes,
        String currency,
        String periodType,
        LocalDate startsOn,
        LocalDate endsOn,
        BigDecimal reservePercent,
        long spent,
        long remaining,
        long dailyAllowance,
        double utilizationPercent, int unconfirmedPurchases) {

    public static BudgetSummaryResponse of(BudgetResponse budget, long spentCentimes) {
        return of(budget,spentCentimes,0);
    }
    public static BudgetSummaryResponse of(BudgetResponse budget, long spentCentimes,int unconfirmedPurchases) {
        long amount = budget.amountCentimes() == null ? 0L : budget.amountCentimes();
        long remaining = amount - spentCentimes;
        long days = Math.max(1L, ChronoUnit.DAYS.between(budget.startsOn(), budget.endsOn()) + 1);
        long dailyAllowance = (long) (remaining / (double) days);
        double utilization = amount <= 0 ? 0.0 : (double) spentCentimes / (double) amount;
        return new BudgetSummaryResponse(
                budget.id(),
                budget.householdId(),
                budget.amountCentimes(),
                budget.currency(),
                budget.periodType(),
                budget.startsOn(),
                budget.endsOn(),
                budget.reservePercent(),
                spentCentimes,
                remaining,
                dailyAllowance,
                utilization,unconfirmedPurchases);
    }
}
