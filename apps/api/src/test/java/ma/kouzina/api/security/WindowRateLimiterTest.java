package ma.kouzina.api.security;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class WindowRateLimiterTest {
    @Test void limitsPerUserAndExpiresWindows() {
        Clock clock = mock(Clock.class); when(clock.millis()).thenReturn(0L);
        WindowRateLimiter limiter = new WindowRateLimiter(clock, 2);
        assertThat(limiter.allow("a", 2)).isTrue(); assertThat(limiter.allow("a", 2)).isTrue();
        assertThat(limiter.allow("a", 2)).isFalse(); assertThat(limiter.allow("b", 2)).isTrue();
        assertThat(limiter.allow("c", 2)).isFalse();
        when(clock.millis()).thenReturn(60000L);
        assertThat(limiter.allow("c", 2)).isTrue(); assertThat(limiter.allow("a", 2)).isTrue();
    }
}
