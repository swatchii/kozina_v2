package ma.kouzina.api.auth.dto;

import java.time.Instant;

import ma.kouzina.api.user.User;

public record UserResponse(
        Long id,
        String email,
        String displayName,
        String locale,
        String role,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getLocale(),
                user.getRole().name(),
                user.getCreatedAt());
    }
}
