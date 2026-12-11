package ma.kouzina.api.challenge;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import ma.kouzina.api.challenge.ChallengeDtos.*;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChallengeServiceTest {
    private final ChallengeRepository repository = mock(ChallengeRepository.class);
    private final ChallengeService service = new ChallengeService(repository);
    private final Summary challenge = new Summary(1, 10, "Cook", "Harira", "Soup", 4, 30, 4000, null, Instant.EPOCH, 0, null, null);
    @Test void preventsSelfRatingBeforeAnyWrite() {
        when(repository.find(1)).thenReturn(Optional.of(challenge));
        assertThatThrownBy(() -> service.saveTrial(1, 10, new SaveTrial(5, 4000L, 4, "Good", null))).isInstanceOf(ApiException.class);
        verify(repository, never()).saveTrial(anyLong(), anyLong(), any());
    }
    @Test void onlyOwnerOrAdminCanHide() {
        when(repository.find(1)).thenReturn(Optional.of(challenge));
        assertThatThrownBy(() -> service.hide(1, new AuthenticatedUser(11L, "other@example.test", "USER"))).isInstanceOf(ApiException.class);
        verify(repository, never()).hide(anyLong());
        service.hide(1, new AuthenticatedUser(12L, "admin@example.test", "ADMIN"));
        verify(repository).hide(1);
    }
    @Test void boundsPagingAndSearchBeforeFetching() {
        assertThatThrownBy(() -> service.list("", null, -1, 12)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.list("", null, 0, 1000)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.list("a".repeat(81), null, 0, 12)).isInstanceOf(ApiException.class);
        verifyNoInteractions(repository);
    }
    @Test void loadsOneProjectionBatchForEntirePage() {
        when(repository.count("soup", -1)).thenReturn(1L);
        when(repository.page("soup", -1, 0, 12)).thenReturn(List.of(challenge));
        assertThat(service.list(" soup ", null, 0, 12).content()).containsExactly(challenge);
        verify(repository).count("soup", -1); verify(repository).page("soup", -1, 0, 12); verifyNoMoreInteractions(repository);
    }
}
