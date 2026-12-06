package ma.kouzina.api.pricing.bulletin;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** Where bulletin articles come from. Swappable so tests never touch the network. */
public interface BulletinSource {

    String name();

    /** Most recent articles, any order. */
    List<Article> latest() throws IOException, InterruptedException;

    record Article(String id, LocalDate publishedOn, String url, String title, String html) {
    }
}
