package ma.kouzina.api.fooddata;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static ma.kouzina.api.fooddata.FoodDataModels.*;
import static org.assertj.core.api.Assertions.*;

class OfficialFoodDataGatewayTest {
    HttpServer server;
    OfficialFoodDataGateway gateway;
    final AtomicReference<String> auth = new AtomicReference<>(), userAgent = new AtomicReference<>();
    int status = 200;
    String body = "{\"items\":[]}", contentType = "application/json", retry = "120";
    @BeforeEach void setup() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/", exchange -> {
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            userAgent.set(exchange.getRequestHeaders().getFirst("User-Agent"));
            exchange.getResponseHeaders().set("Content-Type",contentType);
            exchange.getResponseHeaders().set("Retry-After",retry);
            exchange.getResponseHeaders().set("Location","http://127.0.0.1:"+server.getAddress().getPort()+"/unexpected");
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status,bytes.length);
            try(var stream=exchange.getResponseBody()) { stream.write(bytes); }
        });
        server.start();
        URI base=URI.create("http://127.0.0.1:"+server.getAddress().getPort());
        gateway = new OfficialFoodDataGateway(new ObjectMapper(),Clock.systemUTC(),"production",
                HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build(),Map.of(Provider.OPEN_FOOD_FACTS,base,Provider.OPEN_PRICES,base));
    }
    @AfterEach void stop() { server.stop(0); }
    @Test void identifiesAppAndNeverSendsCustomerAuthorization() {
        assertThat(gateway.get(Provider.OPEN_PRICES,"/api/v1/prices").path("items").isArray()).isTrue();
        assertThat(auth.get()).isNull(); assertThat(userAgent.get()).startsWith("Kouzina/");
    }
    @Test void respectsUpstreamRetryAfter() {
        status=429;
        var ex=catchThrowableOfType(FoodDataGateway.Failure.class,()->gateway.get(Provider.OPEN_PRICES,"/api/v1/prices"));
        assertThat(ex.status).isEqualTo(Status.RATE_LIMITED); assertThat(ex.retryAfter).isEqualTo(Duration.ofSeconds(120));
    }
    @Test void rejectsRedirectsInvalidJsonContentAndOversizedBodies() {
        for(int code:new int[]{302,500}) {
            status=code; assertThatThrownBy(()->gateway.get(Provider.OPEN_PRICES,"/api/v1/prices")).isInstanceOf(FoodDataGateway.Failure.class);
        }
        status=200; contentType="text/html";
        assertThatThrownBy(()->gateway.get(Provider.OPEN_PRICES,"/api/v1/prices")).isInstanceOf(FoodDataGateway.Failure.class);
        contentType="application/json"; body="not json";
        assertThatThrownBy(()->gateway.get(Provider.OPEN_PRICES,"/api/v1/prices")).isInstanceOf(FoodDataGateway.Failure.class);
        body="x".repeat(OfficialFoodDataGateway.MAX_BYTES+1);
        assertThatThrownBy(()->gateway.get(Provider.OPEN_PRICES,"/api/v1/prices")).isInstanceOf(FoodDataGateway.Failure.class);
    }
    @Test void cannotBeUsedAsArbitraryUrlProxyAndDisabledModeMakesNoCalls() {
        for(String path:new String[]{"https://example.org", "//example.org/api/", "/api/../secrets", "/api/\\other"})
            assertThatThrownBy(()->gateway.get(Provider.OPEN_PRICES,path)).isInstanceOf(IllegalArgumentException.class);
        var disabled = new OfficialFoodDataGateway(new ObjectMapper(),Clock.systemUTC(),"disabled");
        assertThatThrownBy(()->disabled.get(Provider.OPEN_PRICES,"/api/v1/prices")).isInstanceOf(FoodDataGateway.Failure.class);
        assertThatThrownBy(()->new OfficialFoodDataGateway(new ObjectMapper(),Clock.systemUTC(),"https://example.org")).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void product404BecomesNotFoundRatherThanOutage() {
        status=404;
        assertThat(gateway.get(Provider.OPEN_FOOD_FACTS,"/api/v3.6/product/12345678.json").path("status").asText()).isEqualTo("not_found");
    }
    @Test void deadlineAlsoCoversABodyThatStallsAfterHeaders() {
        var release = new java.util.concurrent.CountDownLatch(1);
        server.createContext("/api/slow", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, 2);
            try { release.await(10, TimeUnit.SECONDS); }
            catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
            finally { exchange.close(); }
        });
        long start = System.nanoTime();
        try {
            assertThatThrownBy(() -> gateway.get(Provider.OPEN_PRICES, "/api/slow")).isInstanceOf(FoodDataGateway.Failure.class);
            assertThat(Duration.ofNanos(System.nanoTime()-start)).isLessThan(Duration.ofSeconds(9));
        } finally { release.countDown(); }
    }
}
