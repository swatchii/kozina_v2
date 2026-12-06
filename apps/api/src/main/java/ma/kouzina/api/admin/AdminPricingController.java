package ma.kouzina.api.admin;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import ma.kouzina.api.pricing.PriceCollectionService;
import ma.kouzina.api.pricing.bulletin.BulletinImportRun;
import ma.kouzina.api.pricing.bulletin.BulletinImportService;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ChecklistItem;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ImportReferenceRequest;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ReferencePriceResponse;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ShelfPriceResult;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ShelfPricesRequest;
import ma.kouzina.api.security.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only (secured by the /api/v1/admin/** rule in SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/pricing")
public class AdminPricingController {

    private final PriceCollectionService collection;
    private final BulletinImportService bulletins;

    public AdminPricingController(PriceCollectionService collection, BulletinImportService bulletins) {
        this.collection = collection;
        this.bulletins = bulletins;
    }

    @GetMapping("/checklist")
    public List<ChecklistItem> checklist(@RequestParam(defaultValue = "fr") String locale) {
        return collection.checklist(locale);
    }

    @PostMapping("/shelf-prices")
    public List<ShelfPriceResult> shelfPrices(@AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ShelfPricesRequest request) {
        return collection.recordShelfPrices(principal.id(), request.entries());
    }

    @GetMapping("/reference-prices")
    public List<ReferencePriceResponse> references() {
        return collection.latestReferences();
    }

    @PostMapping("/reference-prices")
    public List<ReferencePriceResponse> importReference(@AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ImportReferenceRequest request) {
        return collection.importReference(principal.id(), request);
    }

    /** Runs the automatic bulletin import now; returns only the rows created by this run. */
    @PostMapping("/bulletin/run")
    public List<BulletinRunResponse> runBulletin() {
        return bulletins.run("MANUAL").stream().map(this::toResponse).toList();
    }

    @GetMapping("/bulletin/runs")
    public List<BulletinRunResponse> bulletinRuns() {
        return bulletins.recent().stream().map(this::toResponse).toList();
    }

    public record BulletinRunResponse(Long id, String status, String trigger, String articleUrl, String articleTitle,
            LocalDate publishedOn, int importedCount, int skippedCount, Map<String, Object> details, String error,
            Instant createdAt) {
    }

    private BulletinRunResponse toResponse(BulletinImportRun run) {
        return new BulletinRunResponse(run.getId(), run.getStatus(), run.getTrigger(), run.getArticleUrl(),
                run.getArticleTitle(), run.getPublishedOn(), run.getImportedCount(), run.getSkippedCount(),
                bulletins.details(run), run.getError(), run.getCreatedAt());
    }
}
