package ma.kouzina.api.pricing.bulletin;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BulletinImportIntegrationTest {

    @TestConfiguration
    static class FakeSourceConfig {
        @Bean
        @Primary
        FakeSource fakeSource() {
            return new FakeSource();
        }
    }

    /** Serves the five real articles saved in test resources; can be told to fail. */
    static class FakeSource implements BulletinSource {
        boolean fail;

        @Override
        public String name() {
            return "H24INFO";
        }

        @Override
        public List<Article> latest() throws IOException {
            if (fail) {
                throw new IOException("connexion refusee");
            }
            List<Article> out = new ArrayList<>();
            try (InputStream in = getClass().getResourceAsStream("/bulletins/h24info-posts.json")) {
                for (JsonNode post : new ObjectMapper().readTree(in)) {
                    out.add(new Article(post.get("id").asText(),
                            LocalDate.parse(post.get("date").asText().substring(0, 10)),
                            post.get("link").asText(), post.at("/title/rendered").asText(),
                            post.at("/content/rendered").asText()));
                }
            }
            return out;
        }
    }

    @Autowired
    private BulletinImportService importer;
    @Autowired
    private FakeSource source;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        source.fail = false;
    }

    @Test
    void importsEveryArticleOnceCompletesOneSidedLinesAndNeverCreatesCostablePrices() {
        List<BulletinImportRun> first = importer.run("MANUAL");

        assertThat(first).hasSize(5);
        assertThat(first).extracting(BulletinImportRun::getStatus).containsOnly("OK");
        assertThat(first).extracting(BulletinImportRun::getPublishedOn).isSorted();

        // 21 Oct only restated the cabbage ceiling (2.30); the floor comes from 15 Oct (1.20).
        assertThat(band("cabbage", "2026-10-21")).containsExactly(120L, 230L);
        // 2 Dec only restated the cauliflower floor (1.00); the ceiling comes from 21 Oct (3.00).
        assertThat(band("cauliflower", "2026-12-02")).containsExactly(100L, 300L);
        assertThat(band("beef", "2026-12-02")).containsExactly(8500L, 10800L);

        Integer costable = jdbc.queryForObject("select count(*) from product_prices", Integer.class);
        assertThat(costable).isZero();

        // Second pass: nothing new, nothing duplicated.
        assertThat(importer.run("SCHEDULED")).isEmpty();
        Integer runs = jdbc.queryForObject("select count(*) from bulletin_import_runs", Integer.class);
        assertThat(runs).isEqualTo(5);
    }

    @Test
    void aFailedFetchIsRecordedNotThrown() {
        source.fail = true;
        List<BulletinImportRun> result = importer.run("SCHEDULED");
        assertThat(result).singleElement().satisfies(run -> {
            assertThat(run.getStatus()).isEqualTo("FAILED");
            assertThat(run.getError()).contains("connexion refusee");
        });

        source.fail = false;
        assertThat(importer.run("MANUAL")).hasSize(5); // a failure never blocks the next run
    }

    @Test
    void implausibleJumpsAreRejected() {
        var previous = new ma.kouzina.api.pricing.ReferencePrice();
        previous.setMinCentimes(250);
        previous.setMaxCentimes(700);
        previous.setWeekOf(LocalDate.of(2026, 11, 25));
        assertThat(BulletinImportService.validate(250, 7000, previous)).contains("x2.5");
        assertThat(BulletinImportService.validate(300, 750, previous)).isNull();
        assertThat(BulletinImportService.validate(10, 700, null)).contains("limites");
        assertThat(BulletinImportService.validate(800, 700, null)).contains("Minimum");
    }

    private List<Long> band(String code, String week) {
        return jdbc.queryForObject("""
                select r.min_centimes, r.max_centimes from reference_prices r
                join ingredients i on i.id = r.ingredient_id
                where i.code = ? and r.week_of = ?::date
                """, (rs, n) -> List.of(rs.getLong(1), rs.getLong(2)), code, week);
    }
}
