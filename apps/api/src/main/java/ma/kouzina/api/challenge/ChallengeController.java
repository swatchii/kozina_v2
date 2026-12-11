package ma.kouzina.api.challenge;

import jakarta.validation.Valid;
import ma.kouzina.api.challenge.ChallengeDtos.*;
import ma.kouzina.api.common.web.PageResponse;
import ma.kouzina.api.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/challenges")
public class ChallengeController {
    private final ChallengeService service;
    public ChallengeController(ChallengeService service) { this.service = service; }

    @GetMapping
    public PageResponse<Summary> list(@RequestParam(required = false) String q,
            @RequestParam(required = false) Long maxCostPerServingCentimes,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return service.list(q, maxCostPerServingCentimes, page, size);
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Detail create(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody CreateChallenge value) {
        return service.create(user.id(), value);
    }
    @GetMapping("/{id}")
    public Detail detail(@PathVariable long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return service.detail(id, user.id());
    }
    @GetMapping("/{id}/trials")
    public PageResponse<Trial> trials(@PathVariable long id, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) { return service.trials(id, page, size); }
    @PutMapping("/{id}/trial")
    public Detail trial(@PathVariable long id, @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody SaveTrial value) { return service.saveTrial(id, user.id(), value); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hide(@PathVariable long id, @AuthenticationPrincipal AuthenticatedUser user) { service.hide(id, user); }
}
