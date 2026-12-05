package ma.kouzina.api.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import ma.kouzina.api.auth.dto.LoginRequest;
import ma.kouzina.api.auth.dto.RefreshRequest;
import ma.kouzina.api.auth.dto.RegisterRequest;
import ma.kouzina.api.auth.dto.TokenPairResponse;
import ma.kouzina.api.auth.dto.UserResponse;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.config.JwtProperties;
import ma.kouzina.api.household.HouseholdService;
import ma.kouzina.api.security.JwtService;
import ma.kouzina.api.user.User;
import ma.kouzina.api.user.UserPreference;
import ma.kouzina.api.user.UserPreferenceRepository;
import ma.kouzina.api.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final UserPreferenceRepository preferences;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final HouseholdService households;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository users, UserPreferenceRepository preferences,
            RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder,
            JwtService jwtService, JwtProperties jwtProperties, HouseholdService households, Clock clock) {
        this.users = users;
        this.preferences = preferences;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.households = households;
        this.clock = clock;
    }

    @Transactional
    public TokenPairResponse register(RegisterRequest request, String userAgent) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("Un compte existe déjà avec cet email.");
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        user.setLocale(request.locale() == null ? "fr" : request.locale());
        user = users.save(user);

        households.createDefaultFor(user);

        UserPreference preference = new UserPreference();
        preference.setUser(user);
        preference.setDefaultLocale(user.getLocale());
        preferences.save(preference);

        return createSession(user, userAgent);
    }

    @Transactional
    public TokenPairResponse login(LoginRequest request, String userAgent) {
        User user = users.findByEmail(normalizeEmail(request.email()))
                .orElseThrow(ApiException::invalidCredentials);
        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.invalidCredentials();
        }
        user.setLastLoginAt(clock.instant());
        users.save(user);
        return createSession(user, userAgent);
    }

    @Transactional
    public TokenPairResponse refresh(RefreshRequest request, String userAgent) {
        Instant now = clock.instant();
        String hash = hash(request.refreshToken());
        RefreshToken current = refreshTokens.findByTokenHash(hash)
                .orElseThrow(ApiException::tokenInvalid);
        if (current.getRevokedAt() != null || current.getExpiresAt().isBefore(now)) {
            throw ApiException.tokenInvalid();
        }
        User user = current.getUser();
        if (!user.isEnabled()) {
            throw ApiException.tokenInvalid();
        }

        IssuedRefresh issued = issueRefreshToken(user, userAgent);
        current.setRevokedAt(now);
        current.setReplacedById(issued.entity().getId());
        refreshTokens.save(current);

        return tokenPair(user, issued.raw());
    }

    @Transactional
    public void logout(Long userId, RefreshRequest request) {
        Instant now = clock.instant();
        if (request == null || request.refreshToken() == null || request.refreshToken().isBlank()) {
            refreshTokens.revokeAllForUser(userId, now);
            return;
        }
        refreshTokens.findByTokenHash(hash(request.refreshToken())).ifPresent(token -> {
            if (token.getUser().getId().equals(userId) && token.getRevokedAt() == null) {
                token.setRevokedAt(now);
                refreshTokens.save(token);
            }
        });
    }

    private TokenPairResponse createSession(User user, String userAgent) {
        IssuedRefresh issued = issueRefreshToken(user, userAgent);
        return tokenPair(user, issued.raw());
    }

    private IssuedRefresh issueRefreshToken(User user, String userAgent) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(hash(raw));
        token.setExpiresAt(clock.instant().plus(jwtProperties.refreshTtl()));
        token.setUserAgent(truncate(userAgent, 255));
        token = refreshTokens.save(token);
        return new IssuedRefresh(raw, token);
    }

    private TokenPairResponse tokenPair(User user, String refreshToken) {
        return new TokenPairResponse(
                jwtService.createAccessToken(user),
                refreshToken,
                "Bearer",
                jwtService.accessTtlSeconds(),
                UserResponse.from(user));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    private record IssuedRefresh(String raw, RefreshToken entity) {
    }
}
