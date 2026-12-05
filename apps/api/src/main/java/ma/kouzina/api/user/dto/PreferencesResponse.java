package ma.kouzina.api.user.dto;

import java.util.List;
import java.util.Set;

import ma.kouzina.api.user.UserPreference;

public record PreferencesResponse(
        String defaultLocale,
        int maxCookMinutes,
        int mealsPerDay,
        List<String> equipment,
        List<String> preferredCuisines,
        Set<String> dietaryPreferences) {

    public static PreferencesResponse from(UserPreference preference) {
        return new PreferencesResponse(
                preference.getDefaultLocale(),
                preference.getMaxCookMinutes(),
                preference.getMealsPerDay(),
                List.of(preference.getEquipment()),
                List.of(preference.getPreferredCuisines()),
                Set.copyOf(preference.getDietaryPreferences()));
    }
}
