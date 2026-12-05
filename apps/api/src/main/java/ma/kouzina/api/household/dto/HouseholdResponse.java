package ma.kouzina.api.household.dto;

import java.time.Instant;

import ma.kouzina.api.household.Household;

public record HouseholdResponse(
        Long id,
        String name,
        String countryCode,
        String currency,
        String locale,
        Long ownerId,
        Instant createdAt) {

    public static HouseholdResponse from(Household household) {
        return new HouseholdResponse(
                household.getId(),
                household.getName(),
                household.getCountryCode(),
                household.getCurrency(),
                household.getLocale(),
                household.getOwner().getId(),
                household.getCreatedAt());
    }
}
