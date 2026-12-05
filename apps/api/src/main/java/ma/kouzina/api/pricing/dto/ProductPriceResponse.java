package ma.kouzina.api.pricing.dto;

import java.time.LocalDate;

import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.pricing.ProductPrice;

public record ProductPriceResponse(
        Long id,
        Long productId,
        Long storeId,
        Money price,
        LocalDate observedOn,
        String source,
        String verification,
        String status,
        Long submittedBy,
        String note) {

    public static ProductPriceResponse from(ProductPrice price) {
        return new ProductPriceResponse(
                price.getId(),
                price.getProductId(),
                price.getStoreId(),
                price.getPriceCentimes() == null ? null : Money.of(price.getPriceCentimes(), price.getCurrency()),
                price.getObservedOn(),
                price.getSource(),
                price.getVerification(),
                price.getStatus(),
                price.getSubmittedBy(),
                price.getNote());
    }
}
