package ma.kouzina.api.pricing;

import java.util.List;

import jakarta.validation.Valid;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.pricing.dto.ProductPriceResponse;
import ma.kouzina.api.pricing.dto.SubmitPriceRequest;
import ma.kouzina.api.security.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/prices")
public class PricingController {

    private final PricingService pricingService;

    public PricingController(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    @PostMapping("/reports")
    public ProductPriceResponse report(@AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody SubmitPriceRequest request) {
        return pricingService.submitPrice(principal.id(), request);
    }

    @GetMapping("/reports/mine")
    public List<ProductPriceResponse> myReports(@AuthenticationPrincipal AuthenticatedUser principal) {
        return pricingService.listMine(principal.id());
    }
}
