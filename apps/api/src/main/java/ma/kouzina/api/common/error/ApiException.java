package ma.kouzina.api.common.error;

import java.util.List;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final HttpStatus status;
    private final List<ApiErrorDetail> details;

    public ApiException(ErrorCode code, HttpStatus status, String message) {
        this(code, status, message, List.of());
    }

    public ApiException(ErrorCode code, HttpStatus status, String message, List<ApiErrorDetail> details) {
        super(message);
        this.code = code;
        this.status = status;
        this.details = List.copyOf(details);
    }

    public ErrorCode code() {
        return code;
    }

    public HttpStatus status() {
        return status;
    }

    public List<ApiErrorDetail> details() {
        return details;
    }

    public static ApiException notFound(String message) {
        return new ApiException(ErrorCode.NOT_FOUND, HttpStatus.NOT_FOUND, message);
    }

    public static ApiException conflict(String message) {
        return new ApiException(ErrorCode.CONFLICT, HttpStatus.CONFLICT, message);
    }

    public static ApiException invalidCredentials() {
        return new ApiException(ErrorCode.INVALID_CREDENTIALS, HttpStatus.UNAUTHORIZED,
                "Email ou mot de passe incorrect.");
    }

    public static ApiException tokenInvalid() {
        return new ApiException(ErrorCode.TOKEN_INVALID, HttpStatus.UNAUTHORIZED,
                "Jeton invalide ou expiré.");
    }
}
