package ma.kouzina.api.admin;

import java.util.List;

import ma.kouzina.api.pricing.PricingService;
import ma.kouzina.api.pricing.dto.PriceDecisionRequest;
import ma.kouzina.api.pricing.dto.ProductPriceResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/prices")
public class AdminPriceController {

    private final PricingService pricingService;

    public AdminPriceController(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    @GetMapping
    public List<ProductPriceResponse> queue(@RequestParam(required = false) String status) {
        return pricingService.queue(status);
    }

    @PostMapping("/{id}/approve")
    public ProductPriceResponse approve(@PathVariable Long id, @RequestBody(required = false) PriceDecisionRequest body) {
        return pricingService.decide(id, "APPROVED", body == null ? null : body.note());
    }

    @PostMapping("/{id}/reject")
    public ProductPriceResponse reject(@PathVariable Long id, @RequestBody(required = false) PriceDecisionRequest body) {
        return pricingService.decide(id, "REJECTED", body == null ? null : body.note());
    }
}
