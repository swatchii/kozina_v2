package ma.kouzina.api.security;

public record AuthenticatedUser(Long id, String email, String role) {
}
