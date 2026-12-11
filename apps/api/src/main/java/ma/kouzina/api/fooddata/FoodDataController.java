package ma.kouzina.api.fooddata;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import static ma.kouzina.api.fooddata.FoodDataModels.*;

@RestController
@RequestMapping("/api/v1/food-data")
public final class FoodDataController {
    private final FoodDataService service;
    public FoodDataController(FoodDataService service) { this.service = service; }
    @GetMapping("/products/{barcode}")
    public ResponseEntity<Lookup<Product>> product(@PathVariable String barcode, @RequestParam(defaultValue = "fr") String locale) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.product(barcode, locale));
    }
    @GetMapping("/products/{barcode}/prices")
    public ResponseEntity<Lookup<Prices>> prices(@PathVariable String barcode) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.prices(barcode));
    }
}
