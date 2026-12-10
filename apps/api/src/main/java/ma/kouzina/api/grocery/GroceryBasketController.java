package ma.kouzina.api.grocery;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import ma.kouzina.api.grocery.dto.*;
import ma.kouzina.api.security.AuthenticatedUser;

@RestController
@RequestMapping("/api/v1/grocery-baskets")
public class GroceryBasketController {
    private final GroceryBasketService service;
    public GroceryBasketController(GroceryBasketService service) { this.service = service; }

    @PostMapping("/generate")
    public GroceryBasketResponse generate(@AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody GenerateGroceryBasketRequest request) {
        return service.generate(principal.id(), request.budgetCentimes(), request.name());
    }

    @GetMapping
    public List<GroceryBasketResponse> list(@AuthenticationPrincipal AuthenticatedUser principal) {
        return service.list(principal.id());
    }

    @GetMapping("/catalog")
    public List<GroceryBasketResponse.Item> catalog(@AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(required = false) String category) {
        return service.catalog(category);
    }

    @GetMapping("/{id}")
    public GroceryBasketResponse get(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id) {
        return service.get(principal.id(), id);
    }

    @PatchMapping("/{id}/items/{itemId}")
    public GroceryBasketResponse updateItem(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @PathVariable Long itemId,
            @RequestBody UpdateGroceryBasketItemRequest request) {
        return service.updateItem(principal.id(), id, itemId, request.packs(), request.purchased());
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public GroceryBasketResponse deleteItem(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @PathVariable Long itemId) {
        return service.deleteItem(principal.id(), id, itemId);
    }

    @PostMapping("/{id}/items")
    public GroceryBasketResponse addItem(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @RequestBody AddGroceryBasketItemRequest request) {
        return service.addProduct(principal.id(), id, request.productId(), request.packs());
    }

    @PostMapping("/{id}/items/{itemId}/replace")
    public GroceryBasketResponse replaceItem(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @PathVariable Long itemId) {
        return service.replaceItem(principal.id(), id, itemId);
    }

    @DeleteMapping("/{id}")
    public void delete(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id) {
        service.delete(principal.id(), id);
    }
}
