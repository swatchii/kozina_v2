package ma.kouzina.api.household.dto;

import java.time.Instant;

import ma.kouzina.api.household.AgeGroup;
import ma.kouzina.api.household.HouseholdMember;

public record MemberResponse(
        Long id,
        Long userId,
        String displayName,
        AgeGroup ageGroup,
        String sex,
        String activityLevel,
        String notes,
        Instant createdAt) {

    public static MemberResponse from(HouseholdMember member) {
        return new MemberResponse(
                member.getId(),
                member.getUser() == null ? null : member.getUser().getId(),
                member.getDisplayName(),
                member.getAgeGroup(),
                member.getSex(),
                member.getActivityLevel(),
                member.getNotes(),
                member.getCreatedAt());
    }
}
