package ma.kouzina.api.user;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import ma.kouzina.api.auth.RefreshTokenRepository;
import ma.kouzina.api.auth.dto.ChangePasswordRequest;
import ma.kouzina.api.auth.dto.UserResponse;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.user.dto.PreferencesRequest;
import ma.kouzina.api.user.dto.PreferencesResponse;
import ma.kouzina.api.user.dto.UpdateProfileRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {

    private static final Set<String> DIETARY_TAGS = Set.of(
            "VEGETARIAN", "VEGAN", "HALAL", "GLUTEN_FREE", "LACTOSE_FREE", "LOW_CARB");

    private final UserRepository users;
    private final UserPreferenceRepository preferences;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, UserPreferenceRepository preferences,
            RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.preferences = preferences;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse get(Long userId) {
        return UserResponse.from(requireUser(userId));
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = requireUser(userId);
        if (request.displayName() != null && !request.displayName().isBlank()) {
            user.setDisplayName(request.displayName().trim());
        }
        if (request.locale() != null) {
            user.setLocale(request.locale());
        }
        return UserResponse.from(users.save(user));
    }

    @Transactional
    public PreferencesResponse getOrCreatePreferences(Long userId) {
        UserPreference preference = preferences.findByUser_Id(userId).orElseGet(() -> {
            User user = requireUser(userId);
            UserPreference created = new UserPreference();
            created.setUser(user);
            created.setDefaultLocale(user.getLocale());
            return preferences.save(created);
        });
        return PreferencesResponse.from(preference);
    }

    @Transactional
    public PreferencesResponse updatePreferences(Long userId, PreferencesRequest request) {
        User user = requireUser(userId);
        UserPreference preference = preferences.findByUser_Id(userId).orElseGet(() -> {
            UserPreference created = new UserPreference();
            created.setUser(user);
            created.setDefaultLocale(user.getLocale());
            return created;
        });

        if (request.defaultLocale() != null) {
            preference.setDefaultLocale(request.defaultLocale());
        }
        if (request.maxCookMinutes() != null) {
            preference.setMaxCookMinutes(request.maxCookMinutes().shortValue());
        }
        if (request.mealsPerDay() != null) {
            preference.setMealsPerDay(request.mealsPerDay().shortValue());
        }
        if (request.equipment() != null) {
            preference.setEquipment(request.equipment().stream().map(String::toUpperCase).toArray(String[]::new));
        }
        if (request.preferredCuisines() != null) {
            preference.setPreferredCuisines(request.preferredCuisines().stream()
                    .map(String::toUpperCase).toArray(String[]::new));
        }
        if (request.dietaryPreferences() != null) {
            LinkedHashSet<String> tags = new LinkedHashSet<>();
            for (String tag : request.dietaryPreferences()) {
                String normalized = tag == null ? "" : tag.trim().toUpperCase();
                if (!DIETARY_TAGS.contains(normalized)) {
                    throw new ApiException(ma.kouzina.api.common.error.ErrorCode.VALIDATION_FAILED,
                            org.springframework.http.HttpStatus.BAD_REQUEST,
                            "Régime alimentaire inconnu : " + tag,
                            List.of(new ma.kouzina.api.common.error.ApiErrorDetail(
                                    "dietaryPreferences", "Valeurs autorisées : " + DIETARY_TAGS)));
                }
                tags.add(normalized);
            }
            preference.setDietaryPreferences(tags);
        }
        return PreferencesResponse.from(preferences.save(preference));
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = requireUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.invalidCredentials();
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ApiException(ma.kouzina.api.common.error.ErrorCode.VALIDATION_FAILED,
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Le nouveau mot de passe doit être différent de l'ancien.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        users.save(user);
        refreshTokens.revokeAllForUser(userId, Instant.now());
    }

    public User requireUser(Long userId) {
        return users.findById(userId).orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));
    }
}
