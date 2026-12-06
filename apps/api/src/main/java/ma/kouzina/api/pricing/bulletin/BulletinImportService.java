package ma.kouzina.api.pricing.bulletin;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.kouzina.api.pricing.PriceCollectionService;
import ma.kouzina.api.pricing.ReferencePrice;
import ma.kouzina.api.pricing.ReferencePriceRepository;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ImportReferenceRequest;
import ma.kouzina.api.pricing.dto.PriceCollectionDtos.ReferenceRow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Automatic import of the Casablanca wholesale bulletin into {@code reference_prices} (reference only).
 *
 * <p>Per article, oldest first: parse, complete one-sided lines from the previous band (the article only restates
 * the bound that moved), validate, store. Every article gets an audit row with what was imported and what was
 * skipped and why. An article already imported is never re-processed. Errors never escape: they are recorded.</p>
 */
@Service
public class BulletinImportService {

    public static final String MARKET = "Marché de gros de Casablanca";
    static final String SOURCE_NAME = "Casablanca Prestations (via H24info)";
    /** A one-sided line is completed only from a band at most this old. */
    static final int CARRY_MAX_DAYS = 56;
    /** A bound moving more than this factor from the previous band is treated as a misread, not a price. */
    static final double MAX_WEEKLY_FACTOR = 2.5;
    private static final long MIN_CENTIMES = 50;        // 0.50 MAD/kg
    private static final long MAX_CENTIMES = 50_000;    // 500 MAD/kg
    private static final List<String> DONE = List.of("OK", "PARTIAL", "EMPTY");

    private static final Logger log = LoggerFactory.getLogger(BulletinImportService.class);

    private final BulletinSource source;
    private final BulletinImportRunRepository runs;
    private final ReferencePriceRepository references;
    private final PriceCollectionService collection;
    private final TransactionTemplate tx;
    private final ObjectMapper json;

    public BulletinImportService(BulletinSource source, BulletinImportRunRepository runs,
            ReferencePriceRepository references, PriceCollectionService collection, TransactionTemplate tx,
            ObjectMapper json) {
        this.source = source;
        this.runs = runs;
        this.references = references;
        this.collection = collection;
        this.tx = tx;
        this.json = json;
    }

    public record Imported(String code, long minCentimes, long maxCentimes, String completedFrom) {
    }

    public record Skip(String code, String reason, String snippet) {
    }

    /** Runs one import pass and returns the audit rows created by it (empty when there was nothing new). */
    public synchronized List<BulletinImportRun> run(String trigger) {
        List<BulletinSource.Article> articles;
        try {
            articles = new ArrayList<>(source.latest());
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("Bulletin fetch failed: {}", e.toString());
            BulletinImportRun failed = newRun(trigger, null);
            failed.setStatus("FAILED");
            failed.setError(truncate("Recuperation impossible : " + e.getMessage(), 1000));
            return List.of(runs.save(failed));
        }

        articles.sort(Comparator.comparing(BulletinSource.Article::publishedOn)
                .thenComparing(BulletinSource.Article::id));
        List<BulletinImportRun> created = new ArrayList<>();
        for (BulletinSource.Article article : articles) {
            if (runs.existsBySourceAndArticleIdAndStatusIn(source.name(), article.id(), DONE)) {
                continue;
            }
            try {
                created.add(tx.execute(status -> importArticle(trigger, article)));
            } catch (RuntimeException e) {
                log.warn("Bulletin article {} failed: {}", article.url(), e.toString());
                BulletinImportRun failed = newRun(trigger, article);
                failed.setStatus("FAILED");
                failed.setError(truncate(e.getMessage(), 1000));
                created.add(runs.save(failed));
            }
        }
        return created;
    }

    public List<BulletinImportRun> recent() {
        return runs.findTop20ByOrderByCreatedAtDescIdDesc();
    }

    private BulletinImportRun importArticle(String trigger, BulletinSource.Article article) {
        BulletinParser.Result parsed = BulletinParser.parse(article.html());
        List<Imported> imported = new ArrayList<>();
        List<Skip> skipped = new ArrayList<>();
        parsed.skipped().forEach(s -> skipped.add(new Skip(s.ingredientCode(), s.reason(), snippet(s.snippet()))));

        List<ReferenceRow> rows = new ArrayList<>();
        for (BulletinParser.Band band : parsed.bands()) {
            String code = band.ingredientCode();
            Optional<ReferencePrice> previous = references
                    .findTopByIngredient_CodeAndMarketAndWeekOfBeforeOrderByWeekOfDesc(code, MARKET, article.publishedOn())
                    .filter(p -> ChronoUnit.DAYS.between(p.getWeekOf(), article.publishedOn()) <= CARRY_MAX_DAYS);

            Long min = band.minCentimes();
            Long max = band.maxCentimes();
            String completedFrom = null;
            if (min == null || max == null) {
                if (previous.isEmpty()) {
                    skipped.add(new Skip(code, "Une seule borne publiee et aucune semaine precedente pour completer.",
                            snippet(band.snippet())));
                    continue;
                }
                min = min == null ? previous.get().getMinCentimes() : min;
                max = max == null ? previous.get().getMaxCentimes() : max;
                completedFrom = previous.get().getWeekOf().toString();
            }

            String problem = validate(min, max, previous.orElse(null));
            if (problem != null) {
                skipped.add(new Skip(code, problem, snippet(band.snippet())));
                continue;
            }
            rows.add(new ReferenceRow(code, min, max));
            imported.add(new Imported(code, min, max, completedFrom));
        }

        if (!rows.isEmpty()) {
            collection.importReference(null, new ImportReferenceRequest(MARKET, article.publishedOn(), SOURCE_NAME,
                    article.url(), rows));
        }

        BulletinImportRun run = newRun(trigger, article);
        run.setStatus(rows.isEmpty() ? "EMPTY" : skipped.isEmpty() ? "OK" : "PARTIAL");
        run.setImportedCount(imported.size());
        run.setSkippedCount(skipped.size());
        run.setDetails(toJson(Map.of("imported", imported, "skipped", skipped)));
        return runs.save(run);
    }

    static String validate(long min, long max, ReferencePrice previous) {
        if (min < MIN_CENTIMES || max > MAX_CENTIMES) {
            return "Prix hors des limites plausibles (0,50 a 500 MAD/kg).";
        }
        if (min > max) {
            return "Minimum superieur au maximum.";
        }
        if (previous != null && (jumped(min, previous.getMinCentimes()) || jumped(max, previous.getMaxCentimes()))) {
            return "Ecart de plus de x" + MAX_WEEKLY_FACTOR + " avec la semaine du " + previous.getWeekOf()
                    + " : probablement une erreur de lecture.";
        }
        return null;
    }

    private static boolean jumped(long now, long before) {
        return now > before * MAX_WEEKLY_FACTOR || now * MAX_WEEKLY_FACTOR < before;
    }

    private BulletinImportRun newRun(String trigger, BulletinSource.Article article) {
        BulletinImportRun run = new BulletinImportRun();
        run.setSource(source.name());
        run.setTrigger(trigger);
        if (article != null) {
            run.setArticleId(article.id());
            run.setArticleUrl(truncate(article.url(), 500));
            run.setArticleTitle(truncate(article.title(), 300));
            run.setPublishedOn(article.publishedOn());
        }
        return run;
    }

    private String toJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String snippet(String text) {
        return truncate(text == null ? null : text.trim(), 220);
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }

    /** Exposed for the admin API response. */
    public Map<String, Object> details(BulletinImportRun run) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = json.readValue(run.getDetails(), LinkedHashMap.class);
            return map;
        } catch (JsonProcessingException e) {
            return Map.of();
        }
    }
}
