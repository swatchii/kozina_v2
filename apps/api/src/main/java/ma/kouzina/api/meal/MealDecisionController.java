package ma.kouzina.api.meal;

import java.util.List;
import jakarta.validation.Valid;
import ma.kouzina.api.meal.MealModels.*;
import ma.kouzina.api.security.AuthenticatedUser;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/meals")
public class MealDecisionController {
    private final MealDecisionService decisions;
    private final CheckoutService checkout;
    public MealDecisionController(MealDecisionService decisions,CheckoutService checkout) { this.decisions=decisions;this.checkout=checkout; }
    @PostMapping("/recommendations")
    public ResponseEntity<Result> recommend(@AuthenticationPrincipal AuthenticatedUser user,@Valid @RequestBody Criteria criteria) {
        Result all=decisions.recommend(user.id(),criteria);
        Result page=new Result(all.sandbox(),all.source(),all.algorithm(),all.evaluatedOptions(),all.rejected(),all.minimumBudgetCentimes(),
                all.recommendations().stream().limit(8).toList());
        return privateResponse(page);
    }
    @PostMapping("/quotes")
    public ResponseEntity<Quote> quote(@AuthenticationPrincipal AuthenticatedUser user,@Valid @RequestBody QuoteRequest request) {
        return privateResponse(checkout.quote(user.id(),request));
    }
    @PostMapping("/checkout")
    public ResponseEntity<Order> pay(@AuthenticationPrincipal AuthenticatedUser user,@Valid @RequestBody PayRequest request) {
        return privateResponse(checkout.pay(user.id(),request));
    }
    @GetMapping("/orders")
    public ResponseEntity<List<Order>> orders(@AuthenticationPrincipal AuthenticatedUser user) { return privateResponse(checkout.recent(user.id())); }
    private static <T> ResponseEntity<T> privateResponse(T body) { return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body); }
}
