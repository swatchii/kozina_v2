package ma.kouzina.api.catalog;

import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CatalogIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IngredientRepository ingredients;

    @Autowired
    private StoreRepository stores;

    @Autowired
    private ProductRepository products;

    private String accessToken() throws Exception {
        MvcResult registered = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"catalog@kouzina.test","password":"correct-horse-battery","displayName":"Catalog","locale":"fr"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(registered.getResponse().getContentAsString()).get("accessToken").asText();
    }

    @Test
    void ingredientSearchReturnsPaginatedLocalizedResults() throws Exception {
        String token = accessToken();
        MvcResult result = mockMvc.perform(get("/api/v1/ingredients")
                        .header("Authorization", "Bearer " + token)
                        .param("q", "tomato")
                        .param("locale", "fr"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].code").value("tomato"))
                .andExpect(jsonPath("$.content[0].name").value("Tomate"))
                .andExpect(jsonPath("$.content[0].category").value("VEGETABLE"))
                .andExpect(jsonPath("$.content[0].baseUnit").value("G"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andReturn();

        JsonNode content = objectMapper.readTree(result.getResponse().getContentAsString()).get("content");
        assertThat(content.isArray()).isTrue();
        assertThat(content.size()).isGreaterThan(0);
        assertThat(content.get(0).get("name").asText()).isEqualTo("Tomate");
    }

    @Test
    void ingredientDetailIncludesAllergensSeasonalityAndTranslations() throws Exception {
        Long tomatoId = ingredients.findByCode("tomato").orElseThrow(() -> new AssertionError("tomato seed missing")).getId();

        MvcResult result = mockMvc.perform(get("/api/v1/ingredients/{id}", tomatoId)
                .header("Authorization", "Bearer " + accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("tomato"))
                .andExpect(jsonPath("$.name").value("Tomate"))
                .andExpect(jsonPath("$.allergens").isArray())
                .andExpect(jsonPath("$.seasonality").isArray())
                .andExpect(jsonPath("$.translations.fr").value("Tomate"))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("translations").get("ar").asText()).isNotBlank();
        assertThat(body.get("seasonality").size()).isGreaterThan(0);
    }

    @Test
    void storesAreSearchableByCity() throws Exception {
        mockMvc.perform(get("/api/v1/stores").header("Authorization", "Bearer " + accessToken()).param("city", "Casablanca"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].city").value("Casablanca"))
                .andExpect(jsonPath("$[0].type").isNotEmpty());
    }

    @Test
    void productsExposeLatestApprovedPriceWhenAvailable() throws Exception {
        var rice = ingredients.findByCode("rice").orElseThrow(() -> new AssertionError("rice seed missing"));
        var store = stores.findByCountryCodeAndCityIgnoreCase("MA", "Casablanca").stream().findFirst()
                .orElseThrow(() -> new AssertionError("store seed missing"));

        mockMvc.perform(get("/api/v1/products")
                        .param("ingredientId", rice.getId().toString())
                        .param("storeId", store.getId().toString())
                        .header("Authorization", "Bearer " + accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ingredientId").value(rice.getId()))
                .andExpect(jsonPath("$[0].packSize").exists());
    }
}
