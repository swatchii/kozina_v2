package ma.kouzina.api.challenge;

import java.time.Instant;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.*;

/** Explicit API contracts: callers cannot supply author IDs, scores or timestamps. Money is integer MAD centimes. */
public final class ChallengeDtos {
    private ChallengeDtos() { }

    public record CreateChallenge(
            @NotBlank @Size(min = 3, max = 120) String title,
            @NotBlank @Size(max = 1000) String description,
            @Min(1) @Max(24) int servings,
            @Min(1) @Max(480) int cookMinutes,
            @NotNull @Min(0) @Max(100000000) Long targetCostCentimes,
            @NotEmpty @Size(max = 40) List<@NotBlank @Size(max = 300) String> ingredients,
            @NotEmpty @Size(max = 30) List<@NotBlank @Size(max = 600) String> steps,
            @Size(max = 500) String videoUrl) { }

    public record SaveTrial(
            @Min(1) @Max(5) int rating,
            @NotNull @Min(0) @Max(100000000) Long costCentimes,
            @Min(1) @Max(24) int servings,
            @NotBlank @Size(max = 1000) String note,
            @Size(max = 500) String videoUrl) { }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Summary(long id, long authorId, String authorName, String title, String description,
            int servings, int cookMinutes, long targetCostCentimes, String videoUrl, Instant createdAt,
            long trialCount, Double averageRating, Long averageCostPerServingCentimes) { }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Trial(long id, long userId, String authorName, int rating, long costCentimes,
            int servings, String note, String videoUrl, Instant createdAt) { }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Detail(Summary challenge, List<String> ingredients, List<String> steps,
            List<Trial> trials, SaveTrial myTrial) { }
}
