package ma.kouzina.api.user;

import jakarta.validation.Valid;
import java.util.List;
import ma.kouzina.api.auth.dto.UserResponse;
import ma.kouzina.api.security.AuthenticatedUser;
import ma.kouzina.api.user.dto.PreferencesRequest;
import ma.kouzina.api.user.dto.PreferencesResponse;
import ma.kouzina.api.user.dto.UpdateProfileRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return userService.get(principal.id());
    }

    @PatchMapping
    public UserResponse update(@AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(principal.id(), request);
    }

    @GetMapping("/preferences")
    public PreferencesResponse preferences(@AuthenticationPrincipal AuthenticatedUser principal) {
        return userService.getOrCreatePreferences(principal.id());
    }

    @PutMapping("/preferences")
    public PreferencesResponse updatePreferences(@AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody PreferencesRequest request) {
        return userService.updatePreferences(principal.id(), request);
    }

    @PutMapping("/excluded-ingredients")
    public void updateExcludedIngredients(@AuthenticationPrincipal AuthenticatedUser principal,
            @RequestBody List<Long> ingredientIds) {
        userService.updateExcludedIngredients(principal.id(), ingredientIds);
    }
}
