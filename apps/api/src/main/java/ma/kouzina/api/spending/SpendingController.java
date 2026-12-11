package ma.kouzina.api.spending;

import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import ma.kouzina.api.security.AuthenticatedUser;
import ma.kouzina.api.spending.SpendingModels.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1")
public class SpendingController {
    private final SpendingService service;
    public SpendingController(SpendingService service) { this.service=service; }
    @GetMapping("/spending-context")
    public java.util.Map<String,String> context() { return java.util.Map.of("today",service.today().toString(),"timezone","Africa/Casablanca"); }
    @PostMapping("/shopping-lists/{listId}/items/{itemId}/purchases")
    public Receipt shopping(@AuthenticationPrincipal AuthenticatedUser user,@PathVariable long listId,@PathVariable long itemId,@Valid @RequestBody Purchase purchase) {
        return service.shopping(user.id(),listId,itemId,purchase);
    }
    @GetMapping("/shopping-lists/{listId}/purchases")
    public List<Receipt> shoppingReceipts(@AuthenticationPrincipal AuthenticatedUser user,@PathVariable long listId) { return service.shoppingReceipts(user.id(),listId); }
    @PostMapping("/plans/{planId}/meals/{mealId}/purchases")
    public Receipt dining(@AuthenticationPrincipal AuthenticatedUser user,@PathVariable long planId,@PathVariable long mealId,@Valid @RequestBody Purchase purchase) {
        return service.dining(user.id(),planId,mealId,purchase);
    }
    @GetMapping("/plans/{planId}/purchases")
    public List<Receipt> diningReceipts(@AuthenticationPrincipal AuthenticatedUser user,@PathVariable long planId) { return service.diningReceipts(user.id(),planId); }
    @DeleteMapping("/expenses/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void voidReceipt(@AuthenticationPrincipal AuthenticatedUser user,@PathVariable UUID id) { service.voidReceipt(user.id(),id); }
}
