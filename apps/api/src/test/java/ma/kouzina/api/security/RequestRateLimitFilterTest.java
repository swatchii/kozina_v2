package ma.kouzina.api.security;

import java.time.Clock;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class RequestRateLimitFilterTest {
    @Test void authAbuseReturns429WithoutCallingDownstreamAndDoesNotBlockOtherClients() throws Exception {
        RequestRateLimitFilter filter = new RequestRateLimitFilter(Clock.systemUTC(), new ObjectMapper().findAndRegisterModules(), true);
        FilterChain chain = mock(FilterChain.class);
        for (int i = 0; i < 60; i++) {
            MockHttpServletRequest request = request("192.0.2.1");
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request, response, chain);
            assertThat(response.getStatus()).isEqualTo(200);
        }
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(request("192.0.2.1"), blocked, chain);
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isEqualTo("60");
        assertThat(blocked.getContentAsString()).contains("RATE_LIMITED");
        verify(chain, times(60)).doFilter(any(), any());
        MockHttpServletResponse other = new MockHttpServletResponse();
        filter.doFilter(request("192.0.2.2"), other, chain);
        assertThat(other.getStatus()).isEqualTo(200);
    }
    private static MockHttpServletRequest request(String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setServletPath("/api/v1/auth/login"); request.setRemoteAddr(ip);
        return request;
    }
}
