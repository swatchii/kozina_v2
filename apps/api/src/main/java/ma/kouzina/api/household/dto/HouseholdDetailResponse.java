package ma.kouzina.api.household.dto;

import java.util.List;

public record HouseholdDetailResponse(HouseholdResponse household, List<MemberResponse> members) {
}
