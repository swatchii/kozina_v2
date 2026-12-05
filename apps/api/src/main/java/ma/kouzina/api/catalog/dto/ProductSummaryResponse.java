package ma.kouzina.api.catalog.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import ma.kouzina.api.common.money.Money;

public record ProductSummaryResponse(
        Long id,
        Long ingredientId,
        String ingredientCode,
        String ingredientName,
        String name,
        String brand,
        BigDecimal packSize,
        String packUnit,
        boolean isLoose,
        Money latestPrice,
        LocalDate latestPriceObservedOn,
        String latestPriceSource) {
}
