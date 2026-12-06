package ma.kouzina.api.budget;

import java.util.List;

import jakarta.validation.Valid;
import ma.kouzina.api.budget.dto.BudgetResponse;
import ma.kouzina.api.budget.dto.BudgetSummaryResponse;
import ma.kouzina.api.budget.dto.CreateBudgetRequest;
import ma.kouzina.api.budget.dto.UpdateBudgetRequest;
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
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping("/households/{id}/budgets")
    public List<BudgetResponse> list(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        return budgetService.list(id, principal.id());
    }

    @PostMapping("/households/{id}/budgets")
    public ResponseEntity<BudgetResponse> create(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @Valid @RequestBody CreateBudgetRequest request) {
        BudgetResponse body = budgetService.create(id, principal.id(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @GetMapping("/households/{id}/budgets/active")
    public BudgetResponse active(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id) {
        return budgetService.active(id, principal.id());
    }

    @PatchMapping("/budgets/{id}")
    public BudgetResponse update(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @Valid @RequestBody UpdateBudgetRequest request) {
        return budgetService.update(id, principal.id(), request);
    }

    @PostMapping("/budgets/{id}/activate")
    public BudgetResponse activate(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long id) {
        return budgetService.activate(id, principal.id());
    }

    @DeleteMapping("/budgets/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        budgetService.delete(id, principal.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/budgets/{id}/summary")
    public BudgetSummaryResponse summary(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        return budgetService.summary(id, principal.id());
    }
}
