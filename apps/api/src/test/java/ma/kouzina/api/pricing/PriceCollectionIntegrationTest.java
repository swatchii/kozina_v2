package ma.kouzina.api.pricing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.kouzina.api.catalog.IngredientRepository;
import ma.kouzina.api.user.Role;
import ma.kouzina.api.user.User;
import ma.kouzina.api.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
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
class PriceCollectionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private IngredientRepository ingredients;
    @Autowired
    private JdbcTemplate jdbc;

    private String admin;

    @BeforeEach
    void createAdmin() throws Exception {
        User user = new User();
        user.setEmail("prices-admin@kouzina.test");
        user.setPasswordHash(passwordEncoder.encode("admin-password-123"));
        user.setDisplayName("Admin");
        user.setLocale("fr");
        user.setRole(Role.ADMIN);
        user.setEnabled(true);
        users.save(user);
        admin = json(mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"prices-admin@kouzina.test\",\"password\":\"admin-password-123\"}")))
                .get("accessToken").asText();
    }

    @Test
    void regularUsersCannotUseTheAdminPricingEndpoints() throws Exception {
        String user = json(mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"plain@kouzina.test\",\"password\":\"correct-horse-battery\",\"displayName\":\"U\",\"locale\":\"fr\"}")))
                .get("accessToken").asText();
        mockMvc.perform(get("/api/v1/admin/pricing/checklist").header("Authorization", "Bearer " + user))
                .andExpect(status().isForbidden());
    }

    @Test
    void wholesaleBulletinIsStoredAsReferenceOnlyAndNeverCostsAPlan() throws Exception {
        call(post("/api/v1/admin/pricing/reference-prices"), """
                {"market":"Marche de gros de Casablanca","weekOf":"2026-12-02","sourceName":"Casablanca Prestations",
                 "sourceUrl":"https://www.casaprestations.ma/en/",
                 "rows":[{"ingredientCode":"tomato","minCentimes":250,"maxCentimes":700},
                         {"ingredientCode":"carrot","minCentimes":180,"maxCentimes":330},
                         {"ingredientCode":"beef","minCentimes":8500,"maxCentimes":10800}]}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));

        Integer approved = jdbc.queryForObject("select count(*) from product_prices where status = 'APPROVED'", Integer.class);
        assertThat(approved).as("reference bands must not become costable prices").isZero();

        JsonNode tomato = item(checklist(), "tomato");
        assertThat(tomato.get("priced").asBoolean()).isFalse();
        assertThat(tomato.at("/reference/minPerKg/amount").asLong()).isEqualTo(250);
        assertThat(tomato.get("recipeCount").asInt()).isGreaterThan(5);
    }

    @Test
    void invalidBulletinIsRejectedAsAWhole() throws Exception {
        call(post("/api/v1/admin/pricing/reference-prices"), """
                {"market":"M","weekOf":"2026-12-02","sourceName":"S",
                 "rows":[{"ingredientCode":"tomato","minCentimes":250,"maxCentimes":700},
                         {"ingredientCode":"no_such_thing","minCentimes":100,"maxCentimes":200},
                         {"ingredientCode":"eggs","minCentimes":100,"maxCentimes":200},
                         {"ingredientCode":"onion","minCentimes":500,"maxCentimes":400}]}
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.length()").value(3));

        Integer stored = jdbc.queryForObject("select count(*) from reference_prices", Integer.class);
        assertThat(stored).isZero();
    }

    @Test
    void shelfPricesCreateMissingPacksAreVerifiedAndFlaggedWhenImplausible() throws Exception {
        call(post("/api/v1/admin/pricing/reference-prices"), """
                {"market":"Marche de gros de Casablanca","weekOf":"2026-12-02","sourceName":"Casablanca Prestations",
                 "rows":[{"ingredientCode":"tomato","minCentimes":250,"maxCentimes":700}]}
                """).andExpect(status().isOk());

        long aswak = jdbc.queryForObject("select id from stores where chain_code = 'ASWAK_ASSALAM'", Long.class);
        long tomato = ingredients.findByCode("tomato").orElseThrow().getId();

        JsonNode results = json(call(post("/api/v1/admin/pricing/shelf-prices"), """
                {"entries":[
                  {"storeId":%d,"ingredientId":%d,"packSize":1000,"priceCentimes":890,"observedOn":"2026-12-04"},
                  {"storeId":%d,"ingredientId":%d,"packSize":500,"priceCentimes":100,"observedOn":"2026-12-04"}
                ]}
                """.formatted(aswak, tomato, aswak, tomato)).andExpect(status().isOk()));

        assertThat(results.get(0).get("productCreated").asBoolean()).isTrue();
        assertThat(results.get(0).hasNonNull("warning")).isFalse();      // 8.90 MAD/kg retail vs 2.50-7.00 wholesale
        assertThat(results.get(1).get("warning").asText()).contains("inferieur"); // 2.00 MAD/kg < wholesale floor

        Integer verified = jdbc.queryForObject("""
                select count(*) from product_prices
                where status = 'APPROVED' and verification = 'VERIFIED' and source = 'ADMIN' and store_id = ?
                """, Integer.class, aswak);
        assertThat(verified).isEqualTo(2);

        // Re-entering the same pack on the same day corrects the price instead of duplicating it.
        call(post("/api/v1/admin/pricing/shelf-prices"), """
                {"entries":[{"storeId":%d,"ingredientId":%d,"packSize":1000,"priceCentimes":850,"observedOn":"2026-12-04"}]}
                """.formatted(aswak, tomato)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productCreated").value(false));
        Integer rows = jdbc.queryForObject("select count(*) from product_prices where store_id = ?", Integer.class, aswak);
        assertThat(rows).isEqualTo(2);

        assertThat(item(checklist(), "tomato").get("priced").asBoolean()).isTrue();
    }

    private JsonNode checklist() throws Exception {
        return json(mockMvc.perform(get("/api/v1/admin/pricing/checklist").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()));
    }

    private static JsonNode item(JsonNode checklist, String code) {
        for (JsonNode item : checklist) {
            if (code.equals(item.get("code").asText())) {
                return item;
            }
        }
        throw new AssertionError(code + " not in checklist");
    }

    private ResultActions call(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
            String body) throws Exception {
        return mockMvc.perform(builder.header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
