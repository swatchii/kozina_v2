package ma.kouzina.api.challenge;

import ma.kouzina.api.common.error.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.*;

class ChallengePolicyTest {
    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "http://youtube.com/watch?v=1", "https://youtube.com.evil.test/1",
            "https://youtube.com@127.0.0.1/", "https://youtube.com:8443/1", "https://127.0.0.1/", "https://youtube.com/watch#x"})
    void rejectsUnsafeLinks(String link) { assertThatThrownBy(() -> ChallengePolicy.video(link)).isInstanceOf(ApiException.class); }
    @Test void allowsOnlyExplicitVideoHosts() {
        assertThat(ChallengePolicy.video(" https://youtu.be/example ")).isEqualTo("https://youtu.be/example");
        assertThat(ChallengePolicy.video("https://vimeo.com/123")).isEqualTo("https://vimeo.com/123");
        assertThat(ChallengePolicy.video(" ")).isNull();
    }
    @Test void keepsUnicodeButRejectsMarkupAndControls() {
        assertThat(ChallengePolicy.text("  حريرة بالعدس  ")).isEqualTo("حريرة بالعدس");
        assertThatThrownBy(() -> ChallengePolicy.text("<img src=x onerror=alert(1)>")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ChallengePolicy.text("\u0000recipe")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ChallengePolicy.text("   ")).isInstanceOf(ApiException.class);
    }
}
