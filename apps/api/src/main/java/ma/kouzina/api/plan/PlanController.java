package ma.kouzina.api.plan;

import java.util.List;

import jakarta.validation.Valid;
import ma.kouzina.api.plan.dto.GeneratePlanRequest;
import ma.kouzina.api.plan.dto.LockMealRequest;
import ma.kouzina.api.plan.dto.PlanResponse;
import ma.kouzina.api.plan.dto.PlanSummaryResponse;
import ma.kouzina.api.plan.dto.ReplaceMealRequest;
import ma.kouzina.api.plan.dto.UpdateMealRequest;
import ma.kouzina.api.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PlanController {

    private final PlannerService planner;

    public PlanController(PlannerService planner) {
        this.planner = planner;
    }

    @PostMapping("/households/{id}/plans")
    public ResponseEntity<PlanResponse> generate(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @Valid @RequestBody(required = false) GeneratePlanRequest request) {
        GeneratePlanRequest body = request == null
                ? new GeneratePlanRequest(null, null, null, null, null, null, null, null, null, null, null, null, null)
                : request;
        return ResponseEntity.status(HttpStatus.CREATED).body(planner.generate(id, principal.id(), body));
    }

    @GetMapping("/households/{id}/plans")
    public List<PlanSummaryResponse> list(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        return planner.list(id, principal.id());
    }

    @GetMapping("/plans/{id}")
    public PlanResponse get(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id) {
        return planner.get(id, principal.id());
    }

    @PostMapping("/plans/{id}/activate")
    public PlanResponse activate(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id) {
        return planner.activate(id, principal.id());
    }

    @PostMapping("/plans/{id}/regenerate")
    public PlanResponse regenerate(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id) {
        return planner.regenerate(id, principal.id());
    }

    @PostMapping("/plans/{id}/meals/{mealId}/replace")
    public PlanResponse replace(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id,
            @PathVariable Long mealId, @RequestBody(required = false) ReplaceMealRequest request) {
        return planner.replaceMeal(id, mealId, principal.id(), request == null ? null : request.recipeId());
    }

    @PostMapping("/plans/{id}/meals/{mealId}/lock")
    public PlanResponse lock(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id,
            @PathVariable Long mealId, @Valid @RequestBody LockMealRequest request) {
        return planner.lockMeal(id, mealId, principal.id(), request.locked());
    }

    @PostMapping("/plans/{id}/meals/{mealId}/dining-out")
    public PlanResponse diningOut(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id,
            @PathVariable Long mealId, @RequestBody ma.kouzina.api.plan.dto.DiningOutRequest request) {
        return planner.setDiningOut(id, mealId, principal.id(), request);
    }

    @DeleteMapping("/plans/{id}/meals/{mealId}/dining-out")
    public PlanResponse undoDiningOut(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id,
            @PathVariable Long mealId) {
        return planner.clearDiningOut(id, mealId, principal.id());
    }

    @PatchMapping("/plans/{id}/meals/{mealId}")
    public PlanResponse updateMeal(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id,
            @PathVariable Long mealId, @Valid @RequestBody UpdateMealRequest request) {
        return planner.updateServings(id, mealId, principal.id(), request.servings());
    }
}
