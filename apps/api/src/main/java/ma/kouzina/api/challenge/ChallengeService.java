package ma.kouzina.api.challenge;

import ma.kouzina.api.challenge.ChallengeDtos.*;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.error.ErrorCode;
import ma.kouzina.api.common.web.PageResponse;
import ma.kouzina.api.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChallengeService {
    private final ChallengeRepository repository;
    public ChallengeService(ChallengeRepository repository) { this.repository = repository; }

    public PageResponse<Summary> list(String query, Long budget, int page, int size) {
        pagination(page, size);
        String q = query == null ? "" : query.strip();
        if (q.length() > 80 || budget != null && (budget < 0 || budget > 100000000)) {
            throw ChallengePolicy.invalid("Invalid search or budget filter.");
        }
        long limit = budget == null ? -1 : budget;
        long count = repository.count(q, limit);
        return new PageResponse<>(repository.page(q, limit, page, size), page, size, count, (int) ((count + size - 1) / size));
    }
    public Detail detail(long id, long userId) {
        return new Detail(require(id), repository.ingredients(id), repository.steps(id), repository.trials(id, 0, 12), repository.mine(id, userId));
    }
    public PageResponse<Trial> trials(long id, int page, int size) {
        pagination(page, size);
        long count = require(id).trialCount();
        return new PageResponse<>(repository.trials(id, page, size), page, size, count, (int) ((count + size - 1) / size));
    }
    @Transactional
    public Detail create(long userId, CreateChallenge value) {
        if (ChallengePolicy.text(value.title()).length() < 3) throw ChallengePolicy.invalid("Recipe name must contain at least 3 characters.");
        CreateChallenge clean = new CreateChallenge(ChallengePolicy.text(value.title()), ChallengePolicy.text(value.description()),
                value.servings(), value.cookMinutes(), value.targetCostCentimes(),
                value.ingredients().stream().map(ChallengePolicy::text).toList(),
                value.steps().stream().map(ChallengePolicy::text).toList(), ChallengePolicy.video(value.videoUrl()));
        return detail(repository.insert(userId, clean), userId);
    }
    @Transactional
    public Detail saveTrial(long id, long userId, SaveTrial value) {
        if (require(id).authorId() == userId) {
            throw new ApiException(ErrorCode.FORBIDDEN, HttpStatus.FORBIDDEN, "You cannot rate your own challenge.");
        }
        repository.saveTrial(id, userId, new SaveTrial(value.rating(), value.costCentimes(), value.servings(),
                ChallengePolicy.text(value.note()), ChallengePolicy.video(value.videoUrl())));
        return detail(id, userId);
    }
    @Transactional
    public void hide(long id, AuthenticatedUser user) {
        if (require(id).authorId() != user.id() && !"ADMIN".equals(user.role())) {
            throw new ApiException(ErrorCode.FORBIDDEN, HttpStatus.FORBIDDEN, "Only the author or an admin can remove a challenge.");
        }
        repository.hide(id);
    }
    private Summary require(long id) { return repository.find(id).orElseThrow(() -> ApiException.notFound("Challenge not found.")); }
    private static void pagination(int page, int size) {
        if (page < 0 || page > 1000 || size < 1 || size > 24) throw ChallengePolicy.invalid("Page must be 0–1000 and size 1–24.");
    }
}
