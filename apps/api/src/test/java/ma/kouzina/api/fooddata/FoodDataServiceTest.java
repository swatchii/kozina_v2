package ma.kouzina.api.fooddata;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ma.kouzina.api.common.error.ApiException;
import static ma.kouzina.api.fooddata.FoodDataModels.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class FoodDataServiceTest {
    final ObjectMapper json = new ObjectMapper();
    final FoodDataGateway gateway = mock(FoodDataGateway.class);
    final MutableClock clock = new MutableClock();
    FoodDataService service;
    static final String CODE = "6111234567892";
    @BeforeEach void setup() { when(gateway.environment()).thenReturn("staging"); service = new FoodDataService(gateway, clock); }

    static String product(String code) {
        return """
            {"status":"success","result":{"id":"product_found"},"product":{
            "code":"%s","product_name":"TEST oats","product_name_fr":"AVOINE TEST","quantity":"500 g",
            "ingredients_text":"TEST oats","allergens_tags":["en:gluten"],"traces_tags":[],
            "nutrition":{"aggregated_set":{"per":"100g","preparation":"as_sold","nutrients":{
              "energy-kcal":{"value":380,"unit":"kcal"},"proteins":{"value":12.5,"unit":"g"},
              "sugars":{"value":0.5,"unit":"g","modifier":"<"},"fat":{"value":-1,"unit":"g"},
              "salt":{"value":0,"unit":"g"}}}}}}
            """.formatted(code);
    }
    private String row(int id, String currency, String country, String date, String price, String per) {
        return """
            {"id":%d,"type":"PRODUCT","product_code":"%s","currency":"%s","date":"%s","price":%s,
             "price_per":"%s","price_is_discounted":true,"discount_type":"LOYALTY_PROGRAM",
             "location":{"osm_address_country_code":"%s","osm_name":"TEST SHOP","osm_address_city":"Casablanca"}}
            """.formatted(id, CODE, currency, date, price, per, country);
    }

    @Test void readsCurrentNutritionSchemaWithUnitsModifiersAndUnknownsWithoutInventedZeros() throws Exception {
        when(gateway.get(eq(Provider.OPEN_FOOD_FACTS), anyString())).thenReturn(json.readTree(product(CODE)));
        var result = service.product(CODE, "fr");
        assertThat(result.status()).isEqualTo(Status.AVAILABLE);
        assertThat(result.data().name()).isEqualTo("AVOINE TEST");
        assertThat(result.data().nutrition().basis()).isEqualTo("100g");
        assertThat(result.data().nutrition().nutrients()).extracting(Nutrient::code).containsExactly("energy-kcal", "proteins", "sugars", "salt");
        assertThat(result.data().nutrition().nutrients().get(2).modifier()).isEqualTo("<");
        assertThat(result.data().nutrition().nutrients().get(3).value()).isZero();
        assertThat(result.source().license()).isEqualTo("ODbL-1.0");
        assertThat(result.source().environment()).isEqualTo("staging");
        verify(gateway).get(eq(Provider.OPEN_FOOD_FACTS), contains("/api/v3.6/product/" + CODE));
    }
    @Test void onlyRetainsRecentMoroccanMadPricesAndPreservesUnitsConditionsAndExactCentimes() throws Exception {
        String rows = String.join(",", row(1,"MAD","ma","2026-12-10","12.34","UNIT"),
                row(2,"EUR","ma","2026-12-10","1.1","UNIT"), row(3,"MAD","fr","2026-12-10","12","UNIT"),
                row(4,"MAD","ma","2026-01-01","10","UNIT"), row(5,"MAD","ma","2026-12-13","10","UNIT"),
                row(6,"MAD","ma","2026-12-10","1.234","UNIT"), row(7,"MAD","ma","2026-10-11","15","KILOGRAM"),
                row(8,"MAD","ma","2026-12-09","20","mystery"));
        when(gateway.get(eq(Provider.OPEN_PRICES), anyString())).thenReturn(json.readTree("{\"items\":[" + rows + "]}"));
        var result = service.prices(CODE);
        assertThat(result.data().observations()).extracting(Price::id).containsExactly(1L,8L,7L);
        assertThat(result.data().observations().getFirst().amountCentimes()).isEqualTo(1234);
        assertThat(result.data().observations().getFirst().discountType()).isEqualTo("LOYALTY_PROGRAM");
        assertThat(result.data().observations().get(1).pricePer()).isEqualTo("UNKNOWN");
        assertThat(result.data().observations().getLast().olderThan30Days()).isTrue();
        verify(gateway).get(eq(Provider.OPEN_PRICES), contains("location__osm_address_country_code=ma"));
        verify(gateway).get(eq(Provider.OPEN_PRICES), contains("currency=MAD"));
    }
    @Test void emptyCoverageIsNotAnOutageAndBadSchemaIsNotEmptyCoverage() throws Exception {
        when(gateway.get(eq(Provider.OPEN_PRICES), anyString())).thenReturn(json.readTree("{\"items\":[]}"));
        assertThat(service.prices(CODE).data().observations()).isEmpty();
        when(gateway.get(eq(Provider.OPEN_PRICES), anyString())).thenReturn(json.readTree("{\"unexpected\":[]}"));
        assertThat(service.prices("3017620422003").status()).isEqualTo(Status.UNAVAILABLE);
    }
    @Test void missingProductIsCachedAndInvalidBarcodeOrLocaleNeverCallsProvider() throws Exception {
        when(gateway.get(eq(Provider.OPEN_FOOD_FACTS), anyString())).thenReturn(json.readTree("{\"result\":{\"id\":\"product_not_found\"}}"));
        assertThat(service.product(CODE,"en").status()).isEqualTo(Status.NOT_FOUND);
        assertThat(service.product(CODE,"en").cached()).isTrue();
        verify(gateway, times(1)).get(eq(Provider.OPEN_FOOD_FACTS), anyString());
        for (String bad : new String[]{"https://example.org", "123456789", "../../etc", "12345678?url=x", "1234567", ""})
            assertThatThrownBy(() -> service.product(bad,"en")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.product(CODE,"en&fields=password")).isInstanceOf(ApiException.class);
        verifyNoMoreInteractionsIgnoringEnvironment();
    }
    private void verifyNoMoreInteractionsIgnoringEnvironment() { verify(gateway, times(1)).get(any(), anyString()); }

    @Test void unknownNutritionOrWrongProductIdentityCannotBecomeTrustedData() throws Exception {
        when(gateway.get(eq(Provider.OPEN_FOOD_FACTS), anyString())).thenReturn(json.readTree(product(CODE).replace("100g","serving")));
        assertThat(service.product(CODE,"en").data().nutrition()).isNull();
        when(gateway.get(eq(Provider.OPEN_FOOD_FACTS), anyString())).thenReturn(json.readTree(product("12345678")));
        assertThat(service.product("3017620422003","en").status()).isEqualTo(Status.UNAVAILABLE);
    }
    @Test void outageInOneProviderDoesNotDisableTheOtherAndRetryAfterPreventsRepeatedCalls() throws Exception {
        when(gateway.get(eq(Provider.OPEN_FOOD_FACTS), anyString())).thenThrow(new FoodDataGateway.Failure(Status.RATE_LIMITED, Duration.ofSeconds(120)));
        when(gateway.get(eq(Provider.OPEN_PRICES), anyString())).thenReturn(json.readTree("{\"items\":[]}"));
        assertThat(service.product(CODE,"en").status()).isEqualTo(Status.RATE_LIMITED);
        assertThat(service.product("12345678","en").status()).isEqualTo(Status.RATE_LIMITED);
        assertThat(service.prices(CODE).status()).isEqualTo(Status.AVAILABLE);
        verify(gateway, times(1)).get(eq(Provider.OPEN_FOOD_FACTS), anyString());
        clock.advance(121);
        service.product(CODE,"en");
        verify(gateway, times(2)).get(eq(Provider.OPEN_FOOD_FACTS), anyString());
    }
    @Test void cacheExpiresAndRollingProviderBudgetIsSharedAcrossUsersAndKeys() {
        var cache = new FoodDataCache<String>(clock, Duration.ofHours(1));
        var source = new Source("TEST", "https://example.test", "ODbL", "https://example.test", "staging");
        AtomicInteger calls = new AtomicInteger();
        for (int i=0;i<12;i++) assertThat(cache.get("key"+i,source,() -> "value"+calls.incrementAndGet()).status()).isEqualTo(Status.AVAILABLE);
        assertThat(cache.get("key12",source,() -> "unexpected").status()).isEqualTo(Status.RATE_LIMITED);
        assertThat(cache.get("key0",source,() -> "unexpected").cached()).isTrue();
        clock.advance(61);
        assertThat(cache.get("key12",source,() -> "new").status()).isEqualTo(Status.AVAILABLE);
        clock.advance(3601);
        assertThat(cache.get("key0",source,() -> "refreshed").data()).isEqualTo("refreshed");
        assertThat(calls.get()).isEqualTo(12);
    }
    @Test void concurrentRequestsForOneProductAreCoalesced() throws Exception {
        var cache = new FoodDataCache<String>(clock, Duration.ofHours(1));
        var source = new Source("TEST", "https://example.test", "ODbL", "https://example.test", "staging");
        AtomicInteger calls = new AtomicInteger();
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var tasks = new java.util.ArrayList<java.util.concurrent.Future<Lookup<String>>>();
            for (int i=0;i<20;i++) tasks.add(executor.submit(() -> cache.get("same",source,() -> "value"+calls.incrementAndGet())));
            for (var task : tasks) assertThat(task.get().data()).isEqualTo("value1");
        }
        assertThat(calls.get()).isEqualTo(1);
    }
    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-11T12:00:00Z");
        void advance(long seconds) { now = now.plusSeconds(seconds); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
