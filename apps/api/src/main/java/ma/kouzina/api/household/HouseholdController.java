package ma.kouzina.api.household;

import java.util.List;

import jakarta.validation.Valid;
import ma.kouzina.api.household.dto.AddMemberRequest;
import ma.kouzina.api.household.dto.CreateHouseholdRequest;
import ma.kouzina.api.household.dto.HouseholdDetailResponse;
import ma.kouzina.api.household.dto.HouseholdResponse;
import ma.kouzina.api.household.dto.MemberResponse;
import ma.kouzina.api.household.dto.UpdateHouseholdRequest;
import ma.kouzina.api.household.dto.UpdateMemberRequest;
import ma.kouzina.api.security.AuthenticatedUser;
import ma.kouzina.api.user.UserService;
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
@RequestMapping("/api/v1/households")
public class HouseholdController {

    private final HouseholdService householdService;
    private final UserService userService;

    public HouseholdController(HouseholdService householdService, UserService userService) {
        this.householdService = householdService;
        this.userService = userService;
    }

    @GetMapping
    public List<HouseholdResponse> list(@AuthenticationPrincipal AuthenticatedUser principal) {
        return householdService.listFor(principal.id());
    }

    @PostMapping
    public ResponseEntity<HouseholdResponse> create(@AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody CreateHouseholdRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(householdService.create(userService.requireUser(principal.id()), request));
    }

    @GetMapping("/{id}")
    public HouseholdDetailResponse detail(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        return householdService.detail(id, principal.id());
    }

    @PatchMapping("/{id}")
    public HouseholdResponse update(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @Valid @RequestBody UpdateHouseholdRequest request) {
        return householdService.update(id, principal.id(), request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        householdService.delete(id, principal.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/members")
    public List<MemberResponse> members(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        return householdService.listMembers(id, principal.id());
    }

    @PostMapping("/{id}/members")
    public ResponseEntity<MemberResponse> addMember(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @Valid @RequestBody AddMemberRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(householdService.addMember(id, principal.id(), request));
    }

    @PatchMapping("/{id}/members/{memberId}")
    public MemberResponse updateMember(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @PathVariable Long memberId,
            @Valid @RequestBody UpdateMemberRequest request) {
        return householdService.updateMember(id, memberId, principal.id(), request);
    }

    @DeleteMapping("/{id}/members/{memberId}")
    public ResponseEntity<Void> removeMember(@AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id, @PathVariable Long memberId) {
        householdService.removeMember(id, memberId, principal.id());
        return ResponseEntity.noContent().build();
    }
}
