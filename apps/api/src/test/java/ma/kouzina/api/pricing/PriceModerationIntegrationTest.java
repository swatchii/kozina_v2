package ma.kouzina.api.pricing;

import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import ma.kouzina.api.catalog.Ingredient;
import ma.kouzina.api.catalog.IngredientRepository;
import ma.kouzina.api.catalog.Product;
import ma.kouzina.api.catalog.ProductRepository;
import ma.kouzina.api.catalog.Store;
import ma.kouzina.api.catalog.StoreRepository;
import ma.kouzina.api.user.Role;
import ma.kouzina.api.user.User;
import ma.kouzina.api.user.UserRepository;
import ma.kouzina.api.user.UserService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PriceModerationIntegrationTest {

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

    @Autowired
    private UserRepository users;

    @Autowired
    private UserService userService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void communityPriceSubmissionGoesThroughAdminModerationAndBecomesCostable() throws Exception {
        // Arrange: a real user submits an observed price for a seeded rice pack.
        MvcResult registered = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nour@kouzina.test","password":"correct-horse-battery","displayName":"Nour","locale":"fr"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode userTokens = objectMapper.readTree(registered.getResponse().getContentAsString());
        String userAccessToken = userTokens.get("accessToken").asText();

        User admin = new User();
        admin.setEmail("admin@kouzina.test");
        admin.setPasswordHash(passwordEncoder.encode("admin-password-123"));
        admin.setDisplayName("Admin");
        admin.setLocale("fr");
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        User savedAdmin = users.save(admin);

        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@kouzina.test","password":"admin-password-123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode adminTokens = objectMapper.readTree(adminLogin.getResponse().getContentAsString());
        String adminAccessToken = adminTokens.get("accessToken").asText();

        // The registered user is not an admin yet: access the moderation queue should be forbidden for them.
        mockMvc.perform(get("/api/v1/admin/prices")
                        .header("Authorization", "Bearer " + userAccessToken))
                .andExpect(status().isForbidden());

        Ingredient rice = ingredients.findByCode("rice").orElseThrow(() -> new AssertionError("rice seed missing"));
        Store marjane = stores.findByCountryCodeAndCityIgnoreCase("MA", "Casablanca").stream()
                .filter(s -> "MARJANE".equals(s.getChainCode()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("marjane seed missing"));
        Product ricePack = products.findByIngredient_IdAndStore_IdAndActiveTrue(rice.getId(), marjane.getId()).stream()
                .findFirst()
                .orElseThrow(() -> new AssertionError("rice pack seed missing"));

        // Act: user submits a community price observation.
        MvcResult submitted = mockMvc.perform(post("/api/v1/prices/reports")
                        .header("Authorization", "Bearer " + userAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":%d,"storeId":%d,"priceCentimes":250000,"observedOn":"2026-12-01","note":"Achete 1kg au marche"}
                                """.formatted(ricePack.getId(), marjane.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.productId").value(ricePack.getId()))
                .andExpect(jsonPath("$.price.amount").value(250000))
                .andExpect(jsonPath("$.price.currency").value("MAD"))
                .andExpect(jsonPath("$.observedOn").value("2026-12-01"))
                .andReturn();
        JsonNode submittedBody = objectMapper.readTree(submitted.getResponse().getContentAsString());
        long submittedId = submittedBody.get("id").asLong();

        // Admin reviews the queue and approves.
        mockMvc.perform(get("/api/v1/admin/prices")
                        .param("status", "PENDING")
                        .header("Authorization", "Bearer " + adminAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(submittedId))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        mockMvc.perform(post("/api/v1/admin/prices/{id}/approve", submittedId)
                        .header("Authorization", "Bearer " + adminAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Observation verifiee\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andReturn();

        mockMvc.perform(get("/api/v1/admin/prices")
                        .param("status", "PENDING")
                        .header("Authorization", "Bearer " + adminAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // The approved price becomes the latest costed price for the product/store pair.
        mockMvc.perform(get("/api/v1/products")
                        .param("ingredientId", rice.getId().toString())
                        .param("storeId", marjane.getId().toString())
                        .header("Authorization", "Bearer " + userAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].latestPrice.amount").value(250000))
                .andExpect(jsonPath("$[0].latestPrice.currency").value("MAD"));
    }
}
