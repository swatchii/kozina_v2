package ma.kouzina.api.plan.dto;

import java.time.LocalDate;

import ma.kouzina.api.common.money.Money;

public record PlanSummaryResponse(
        Long id,
        String name,
        LocalDate startsOn,
        LocalDate endsOn,
        String status,
        String feasibility,
        Money budget,
        Money estimatedTotal,
        int mealCount) {
}
