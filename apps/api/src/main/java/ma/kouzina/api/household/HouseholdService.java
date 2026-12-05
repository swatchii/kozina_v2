package ma.kouzina.api.household;

import java.util.List;

import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.household.dto.AddMemberRequest;
import ma.kouzina.api.household.dto.CreateHouseholdRequest;
import ma.kouzina.api.household.dto.HouseholdDetailResponse;
import ma.kouzina.api.household.dto.HouseholdResponse;
import ma.kouzina.api.household.dto.MemberResponse;
import ma.kouzina.api.household.dto.UpdateHouseholdRequest;
import ma.kouzina.api.household.dto.UpdateMemberRequest;
import ma.kouzina.api.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class HouseholdService {

    private final HouseholdRepository households;
    private final HouseholdMemberRepository members;

    public HouseholdService(HouseholdRepository households, HouseholdMemberRepository members) {
        this.households = households;
        this.members = members;
    }

    @Transactional
    public Household createDefaultFor(User owner) {
        String name = "Foyer de " + owner.getDisplayName();
        if (name.length() > 80) {
            name = name.substring(0, 80);
        }
        return create(owner, name, "MA", "MAD", owner.getLocale());
    }

    public List<HouseholdResponse> listFor(Long userId) {
        return households.findAllForUser(userId).stream().map(HouseholdResponse::from).toList();
    }

    public HouseholdDetailResponse detail(Long householdId, Long userId) {
        Household household = requireMembership(householdId, userId);
        List<MemberResponse> memberList = members.findByHousehold_IdOrderByCreatedAtAsc(householdId)
                .stream().map(MemberResponse::from).toList();
        return new HouseholdDetailResponse(HouseholdResponse.from(household), memberList);
    }

    @Transactional
    public HouseholdResponse create(User owner, CreateHouseholdRequest request) {
        String country = request.countryCode() == null ? "MA" : request.countryCode();
        String currency = request.currency() == null ? "MAD" : request.currency();
        String locale = request.locale() == null ? owner.getLocale() : request.locale();
        Household household = create(owner, request.name(), country, currency, locale);
        return HouseholdResponse.from(household);
    }

    @Transactional
    public HouseholdResponse update(Long householdId, Long userId, UpdateHouseholdRequest request) {
        Household household = requireOwned(householdId, userId);
        if (request.name() != null && !request.name().isBlank()) {
            household.setName(request.name());
        }
        if (request.countryCode() != null) {
            household.setCountryCode(request.countryCode());
        }
        if (request.currency() != null) {
            household.setCurrency(request.currency());
        }
        if (request.locale() != null) {
            household.setLocale(request.locale());
        }
        return HouseholdResponse.from(households.save(household));
    }

    @Transactional
    public void delete(Long householdId, Long userId) {
        Household household = requireOwned(householdId, userId);
        households.delete(household);
    }

    public List<MemberResponse> listMembers(Long householdId, Long userId) {
        requireMembership(householdId, userId);
        return members.findByHousehold_IdOrderByCreatedAtAsc(householdId).stream().map(MemberResponse::from).toList();
    }

    @Transactional
    public MemberResponse addMember(Long householdId, Long userId, AddMemberRequest request) {
        Household household = requireOwned(householdId, userId);
        HouseholdMember member = new HouseholdMember();
        member.setHousehold(household);
        member.setDisplayName(request.displayName());
        member.setAgeGroup(request.ageGroup() == null ? AgeGroup.ADULT : request.ageGroup());
        member.setSex(request.sex());
        member.setActivityLevel(request.activityLevel());
        member.setNotes(request.notes());
        return MemberResponse.from(members.save(member));
    }

    @Transactional
    public MemberResponse updateMember(Long householdId, Long memberId, Long userId, UpdateMemberRequest request) {
        requireOwned(householdId, userId);
        HouseholdMember member = members.findByIdAndHousehold_Id(memberId, householdId)
                .orElseThrow(() -> ApiException.notFound("Membre introuvable."));
        if (request.displayName() != null && !request.displayName().isBlank()) {
            member.setDisplayName(request.displayName());
        }
        if (request.ageGroup() != null) {
            member.setAgeGroup(request.ageGroup());
        }
        if (request.sex() != null) {
            member.setSex(request.sex());
        }
        if (request.activityLevel() != null) {
            member.setActivityLevel(request.activityLevel());
        }
        if (request.notes() != null) {
            member.setNotes(request.notes());
        }
        return MemberResponse.from(members.save(member));
    }

    @Transactional
    public void removeMember(Long householdId, Long memberId, Long userId) {
        Household household = requireOwned(householdId, userId);
        HouseholdMember member = members.findByIdAndHousehold_Id(memberId, householdId)
                .orElseThrow(() -> ApiException.notFound("Membre introuvable."));
        if (member.getUser() != null && member.getUser().getId().equals(household.getOwner().getId())) {
            throw ApiException.conflict("Le propriétaire ne peut pas être retiré du foyer.");
        }
        members.delete(member);
    }

    public Household requireMembership(Long householdId, Long userId) {
        if (!members.existsByHousehold_IdAndUser_Id(householdId, userId)) {
            throw ApiException.notFound("Foyer introuvable.");
        }
        return households.findById(householdId)
                .orElseThrow(() -> ApiException.notFound("Foyer introuvable."));
    }

    private Household requireOwned(Long householdId, Long userId) {
        Household household = households.findById(householdId)
                .orElseThrow(() -> ApiException.notFound("Foyer introuvable."));
        if (!household.getOwner().getId().equals(userId)) {
            if (members.existsByHousehold_IdAndUser_Id(householdId, userId)) {
                throw new ApiException(ma.kouzina.api.common.error.ErrorCode.FORBIDDEN,
                        org.springframework.http.HttpStatus.FORBIDDEN,
                        "Seul le propriétaire peut modifier ce foyer.");
            }
            throw ApiException.notFound("Foyer introuvable.");
        }
        return household;
    }

    private Household create(User owner, String name, String country, String currency, String locale) {
        Household household = new Household();
        household.setOwner(owner);
        household.setName(name);
        household.setCountryCode(country);
        household.setCurrency(currency);
        household.setLocale(locale);
        household = households.save(household);

        HouseholdMember member = new HouseholdMember();
        member.setHousehold(household);
        member.setUser(owner);
        member.setDisplayName(owner.getDisplayName());
        member.setAgeGroup(AgeGroup.ADULT);
        members.save(member);
        return household;
    }
}
