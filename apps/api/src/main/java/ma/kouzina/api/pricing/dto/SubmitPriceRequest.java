package ma.kouzina.api.pricing.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record SubmitPriceRequest(
        @NotNull Long productId,
        @NotNull Long storeId,
        @NotNull Long priceCentimes,
        String currency,
        LocalDate observedOn,
        String note) {
}
