package ma.kouzina.api.fooddata;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static ma.kouzina.api.fooddata.FoodDataModels.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class FoodDataApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean FoodDataGateway gateway;
    String register() throws Exception {
        return json.readTree(mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\""+UUID.randomUUID()+"@example.test\",\"password\":\"correct-horse-battery\",\"displayName\":\"API Test\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("accessToken").asText();
    }
    @Test void requiresAuthenticationForBothSources() throws Exception {
        mvc.perform(get("/api/v1/food-data/products/12345678")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/food-data/products/12345678/prices")).andExpect(status().isUnauthorized());
        verify(gateway, never()).get(any(), anyString());
    }
    @Test void rejectsUntrustedBarcodeAndLocaleBeforeAnyOutboundRequest() throws Exception {
        String token=register();
        mvc.perform(get("/api/v1/food-data/products/not-a-url").header("Authorization","Bearer "+token)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/food-data/products/12345678").param("locale","xx").header("Authorization","Bearer "+token)).andExpect(status().isBadRequest());
        verify(gateway, never()).get(any(), anyString());
    }
    @Test void exposesLicensedCurrentSchemaWithoutClientCachingOrDatabaseImport() throws Exception {
        long productsBefore = jdbc.queryForObject("select count(*) from products", Long.class);
        long pricesBefore = jdbc.queryForObject("select count(*) from product_prices", Long.class);
        long expensesBefore = jdbc.queryForObject("select count(*) from household_expenses", Long.class);
        when(gateway.environment()).thenReturn("staging");
        when(gateway.get(eq(Provider.OPEN_FOOD_FACTS),anyString())).thenReturn(json.readTree(FoodDataServiceTest.product("3017620422003")));
        mvc.perform(get("/api/v1/food-data/products/3017620422003").param("locale","fr").header("Authorization","Bearer "+register()))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.status").value("AVAILABLE")).andExpect(jsonPath("$.data.name").value("AVOINE TEST"))
                .andExpect(jsonPath("$.data.nutrition.basis").value("100g")).andExpect(jsonPath("$.source.license").value("ODbL-1.0"));
        assertThat(jdbc.queryForObject("select count(*) from products", Long.class)).isEqualTo(productsBefore);
        assertThat(jdbc.queryForObject("select count(*) from product_prices", Long.class)).isEqualTo(pricesBefore);
        assertThat(jdbc.queryForObject("select count(*) from household_expenses", Long.class)).isEqualTo(expensesBefore);
    }
    @Test void missingMoroccanCoverageIsExplicitAndDoesNotPretendToBeZeroPrice() throws Exception {
        when(gateway.environment()).thenReturn("staging");
        when(gateway.get(eq(Provider.OPEN_PRICES),anyString())).thenReturn(json.readTree("{\"items\":[],\"total\":0}"));
        mvc.perform(get("/api/v1/food-data/products/6111234567892/prices").header("Authorization","Bearer "+register()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.data.currency").value("MAD")).andExpect(jsonPath("$.data.countryCode").value("MA"))
                .andExpect(jsonPath("$.data.observations.length()").value(0));
    }
}
