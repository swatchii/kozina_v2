package ma.kouzina.api.security;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ma.kouzina.api.common.error.ApiError;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public final class RequestRateLimitFilter extends OncePerRequestFilter {
    private final WindowRateLimiter limiter;
    private final ObjectMapper json;
    private final boolean enabled;
    public RequestRateLimitFilter(Clock clock, ObjectMapper json, boolean enabled) {
        limiter = new WindowRateLimiter(clock, 8192); this.json = json; this.enabled = enabled;
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getServletPath();
        boolean auth = path.startsWith("/api/v1/auth/") && "POST".equals(request.getMethod());
        boolean foodData = path.startsWith("/api/v1/food-data/");
        boolean write = (path.startsWith("/api/v1/challenges") || path.startsWith("/api/v1/meals") || path.startsWith("/api/v1/grocery-baskets") || path.startsWith("/api/v1/expenses") || path.endsWith("/purchases")) && !"GET".equals(request.getMethod());
        if (enabled && (auth || write || foodData)) {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            Object principal = authentication == null ? null : authentication.getPrincipal();
            String key = auth ? "auth:" + request.getRemoteAddr()
                    : principal instanceof AuthenticatedUser user ? (foodData ? "food-data:" : "challenge:") + user.id() : "guest:" + request.getRemoteAddr();
            if (!limiter.allow(key, auth ? 60 : foodData ? 30 : 20)) {
                response.setStatus(429); response.setContentType("application/json");
                response.setHeader("Retry-After", "60"); response.setHeader("Cache-Control", "no-store");
                json.writeValue(response.getOutputStream(), new ApiError("RATE_LIMITED", "Too many requests. Try again shortly.", List.of(), null, Instant.now()));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
