package ma.kouzina.api.shopping;

import jakarta.validation.Valid;
import ma.kouzina.api.plan.MealPlan;
import ma.kouzina.api.plan.PlannerService;
import ma.kouzina.api.security.AuthenticatedUser;
import ma.kouzina.api.shopping.dto.AddShoppingItemRequest;
import ma.kouzina.api.shopping.dto.ShoppingListResponse;
import ma.kouzina.api.shopping.dto.UpdateShoppingItemRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ShoppingListController {

    private final ShoppingListService shopping;
    private final PlannerService planner;

    public ShoppingListController(ShoppingListService shopping, PlannerService planner) {
        this.shopping = shopping;
        this.planner = planner;
    }

    @GetMapping("/plans/{id}/shopping-list")
    public ShoppingListResponse forPlan(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @RequestParam(defaultValue = "fr") String locale) {
        MealPlan plan = planner.requirePlan(id, principal.id());
        return shopping.forPlan(plan.getId(), plan.getHousehold().getId(), principal.id(), locale);
    }

    @PatchMapping("/shopping-lists/{id}/items/{itemId}")
    public ShoppingListResponse updateItem(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @PathVariable Long itemId,
            @Valid @RequestBody UpdateShoppingItemRequest request,
            @RequestParam(defaultValue = "fr") String locale) {
        if (request.purchaseQty() != null || request.removed() != null || request.purchased() == null) {
            return shopping.updateItem(id, itemId, principal.id(), request.purchaseQty(), request.purchased(), request.removed(), locale);
        }
        return shopping.setPurchased(id, itemId, principal.id(), request.purchased(), locale);
    }

    @PostMapping("/shopping-lists/{id}/items")
    public ShoppingListResponse addItem(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @Valid @RequestBody AddShoppingItemRequest request,
            @RequestParam(defaultValue = "fr") String locale) {
        return shopping.addCustomItem(id, principal.id(), request.name(), request.quantity(), request.unit(), request.estimatedPriceCentimes(), locale);
    }

    @DeleteMapping("/shopping-lists/{id}/items/{itemId}")
    public ShoppingListResponse deleteItem(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @PathVariable Long itemId,
            @RequestParam(defaultValue = "fr") String locale) {
        return shopping.deleteCustomItem(id, itemId, principal.id(), locale);
    }
}
