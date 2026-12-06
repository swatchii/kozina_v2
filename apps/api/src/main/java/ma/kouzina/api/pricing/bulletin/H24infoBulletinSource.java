package ma.kouzina.api.pricing.bulletin;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/**
 * Reads bulletin articles from H24info's public WordPress JSON API (one request per run, identified user agent).
 */
@Component
public class H24infoBulletinSource implements BulletinSource {

    private final BulletinProperties properties;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public H24infoBulletinSource(BulletinProperties properties, ObjectMapper json) {
        this.properties = properties;
        this.json = json;
    }

    @Override
    public String name() {
        return "H24INFO";
    }

    @Override
    public List<Article> latest() throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(properties.apiUrl()))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", properties.userAgent())
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("H24info a repondu " + response.statusCode());
        }
        JsonNode posts = json.readTree(response.body());
        if (!posts.isArray()) {
            throw new IOException("Reponse inattendue de H24info (pas une liste d'articles).");
        }
        List<Article> articles = new ArrayList<>();
        for (JsonNode post : posts) {
            String url = post.path("link").asText();
            if (!url.startsWith("https://h24info.ma/") && !url.startsWith("https://www.h24info.ma/")) {
                continue;
            }
            articles.add(new Article(
                    post.path("id").asText(),
                    LocalDate.parse(post.path("date").asText().substring(0, 10)),
                    url,
                    post.at("/title/rendered").asText(),
                    post.at("/content/rendered").asText()));
        }
        return articles;
    }
}
