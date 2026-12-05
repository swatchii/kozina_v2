package ma.kouzina.api.pantry;

import java.util.List;

import jakarta.validation.Valid;
import ma.kouzina.api.pantry.dto.AddPantryItemRequest;
import ma.kouzina.api.pantry.dto.PantryItemResponse;
import ma.kouzina.api.pantry.dto.UpdatePantryItemRequest;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PantryController {

    private final PantryService pantryService;

    public PantryController(PantryService pantryService) {
        this.pantryService = pantryService;
    }

    @GetMapping("/households/{id}/pantry")
    public List<PantryItemResponse> list(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        return pantryService.list(id, principal.id());
    }

    @PostMapping("/households/{id}/pantry")
    public ResponseEntity<PantryItemResponse> add(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @Valid @RequestBody AddPantryItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pantryService.add(id, principal.id(), request));
    }

    @PatchMapping("/households/{id}/pantry/{itemId}")
    public PantryItemResponse update(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @PathVariable Long itemId,
            @RequestBody UpdatePantryItemRequest request) {
        return pantryService.update(id, itemId, principal.id(), request);
    }

    @DeleteMapping("/households/{id}/pantry/{itemId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @PathVariable Long itemId) {
        pantryService.remove(id, itemId, principal.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/households/{id}/pantry/expiring")
    public List<PantryItemResponse> expiring(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @RequestParam(defaultValue = "7") int days) {
        return pantryService.expiring(id, principal.id(), days);
    }
}
