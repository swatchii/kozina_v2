package ma.kouzina.api.pricing.bulletin;

import java.io.InputStream;
import java.util.Map;
import java.util.TreeMap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Golden test against five real H24info bulletin articles (Sep-Dec 2026, fixture saved from the public WordPress API).
 * Expected values were read by hand from each article. "?" marks a bound the article did not restate.
 */
class BulletinParserTest {

    @Test
    void december2() throws Exception {
        assertThat(parse(1031391)).isEqualTo(expected(
                "tomato", "250-700", "carrot", "180-330", "zucchini", "400-800", "onion", "400-650",
                "potato", "350-650", "eggplant", "250-500", "cauliflower", "100-?", "cabbage", "120-230",
                "beef", "8500-10800", "lamb", "12000-12500"));
    }

    @Test
    void october21() throws Exception {
        assertThat(parse(1024691)).isEqualTo(expected(
                "tomato", "250-700", "carrot", "200-450", "onion", "350-550", "cabbage", "?-230",
                "potato", "350-600", "cauliflower", "150-300", "zucchini", "400-800", "eggplant", "300-600",
                "beef", "8000-11000", "lamb", "11000-11500"));
    }

    @Test
    void october15() throws Exception {
        assertThat(parse(1023629)).isEqualTo(expected(
                "carrot", "200-400", "potato", "350-600", "zucchini", "?-800", "tomato", "250-650",
                "onion", "300-480", "cauliflower", "150-300", "cabbage", "120-250", "eggplant", "300-600",
                "beef", "8200-10800", "lamb", "11000-11500"));
    }

    @Test
    void october7() throws Exception {
        assertThat(parse(1022277)).isEqualTo(expected(
                "tomato", "250-650", "zucchini", "?-900", "eggplant", "300-600", "carrot", "?-350",
                "onion", "300-480", "potato", "300-550", "cauliflower", "150-300", "cabbage", "120-250",
                "beef", "7900-10800", "lamb", "11000-11800"));
    }

    @Test
    void september23WithEnDashes() throws Exception {
        assertThat(parse(1019976)).isEqualTo(expected(
                "tomato", "200-550", "zucchini", "400-700", "carrot", "200-350", "onion", "300-500",
                "cabbage", "120-250", "beef", "7600-10800", "lamb", "12000-12500"));
    }

    @Test
    void ambiguousClausesAreSkippedNotGuessed() {
        BulletinParser.Result result = BulletinParser.parse(
                "<p>Les tomates oscillent a 2,00-4,00 DH/kg et 5,00-6,00 DH/kg selon les lots. "
                        + "Les carottes sont a 3,00 DH/kg.</p>");
        assertThat(result.bands()).isEmpty();
        assertThat(result.skipped()).extracting(BulletinParser.Skipped::ingredientCode)
                .containsExactlyInAnyOrder("tomato", "carrot");
    }

    @Test
    void unknownNeighboursNeverLendTheirPrice() {
        BulletinParser.Result result = BulletinParser.parse(
                "<p>Les melons jaunes se maintiennent a 1,50-3,50 DH/kg. Les avocats restent a 15,00-23,00 DH/kg.</p>");
        assertThat(result.bands()).isEmpty();
    }

    private static Map<String, String> parse(long postId) throws Exception {
        try (InputStream in = BulletinParserTest.class.getResourceAsStream("/bulletins/h24info-posts.json")) {
            for (JsonNode post : new ObjectMapper().readTree(in)) {
                if (post.get("id").asLong() == postId) {
                    Map<String, String> out = new TreeMap<>();
                    for (BulletinParser.Band band : BulletinParser.parse(post.at("/content/rendered").asText()).bands()) {
                        out.put(band.ingredientCode(), (band.minCentimes() == null ? "?" : band.minCentimes()) + "-"
                                + (band.maxCentimes() == null ? "?" : band.maxCentimes()));
                    }
                    return out;
                }
            }
        }
        throw new AssertionError("fixture post " + postId + " missing");
    }

    private static Map<String, String> expected(String... pairs) {
        Map<String, String> out = new TreeMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            out.put(pairs[i], pairs[i + 1]);
        }
        return out;
    }
}
