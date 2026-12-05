package ma.kouzina.api.catalog;

import java.time.LocalDate;
import java.util.List;

import ma.kouzina.api.catalog.dto.IngredientDetailResponse;
import ma.kouzina.api.catalog.dto.IngredientSummaryResponse;
import ma.kouzina.api.catalog.dto.ProductSummaryResponse;
import ma.kouzina.api.catalog.dto.StoreResponse;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.web.PageResponse;
import ma.kouzina.api.pricing.PricingService;
import ma.kouzina.api.pricing.dto.ProductPriceResponse;
import ma.kouzina.api.catalog.dto.ProductSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {

    private final CatalogService catalogService;
    private final PricingService pricingService;

    public CatalogController(CatalogService catalogService, PricingService pricingService) {
        this.catalogService = catalogService;
        this.pricingService = pricingService;
    }

    @GetMapping("/ingredients")
    public PageResponse<IngredientSummaryResponse> search(@RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String locale,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return catalogService.search(q, category, locale, page, size);
    }

    @GetMapping("/ingredients/{id}")
    public IngredientDetailResponse detail(@PathVariable Long id, @RequestParam(defaultValue = "fr") String locale) {
        return catalogService.detail(id, locale);
    }

    @GetMapping("/stores")
    public List<StoreResponse> stores(@RequestParam(required = false) String city,
            @RequestParam(required = false) String countryCode) {
        return catalogService.stores(city, countryCode);
    }

    @GetMapping("/products")
    public List<ProductSummaryResponse> products(@RequestParam(required = false) Long ingredientId,
            @RequestParam(required = false) Long storeId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String locale) {
        return catalogService.products(ingredientId, storeId, q, locale);
    }

    @GetMapping("/products/{id}/prices")
    public List<ProductPriceResponse> prices(@PathVariable Long id,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {
        return pricingService.listForProduct(id, from, to);
    }
}
