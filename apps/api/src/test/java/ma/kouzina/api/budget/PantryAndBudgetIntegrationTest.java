package ma.kouzina.api.budget;

import java.math.BigDecimal;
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

import ma.kouzina.api.catalog.IngredientRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PantryAndBudgetIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IngredientRepository ingredients;

    @Test
    void pantryCrudAndExpirySuggestionsWork() throws Exception {
        MvcResult registered = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"youssef@kouzina.test","password":"correct-horse-battery","displayName":"Youssef","locale":"fr"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode tokens = objectMapper.readTree(registered.getResponse().getContentAsString());
        String accessToken = tokens.get("accessToken").asText();

        MvcResult householdCreated = mockMvc.perform(post("/api/v1/households")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Foyer Nour"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode householdBody = objectMapper.readTree(householdCreated.getResponse().getContentAsString());
        long householdId = householdBody.get("id").asLong();

        Long riceId = ingredients.findByCode("rice").orElseThrow(() -> new AssertionError("rice seed missing")).getId();

        MvcResult added = mockMvc.perform(post("/api/v1/households/{id}/pantry", householdId)
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ingredientId":%d,"quantity":2,"unit":"G","expiresOn":"2026-12-10"}
                                """.formatted(riceId)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode addedBody = objectMapper.readTree(added.getResponse().getContentAsString());
        long pantryItemId = addedBody.get("id").asLong();

        mockMvc.perform(get("/api/v1/households/{id}/pantry", householdId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].ingredientId").value(riceId))
                .andExpect(jsonPath("$[0].quantity").value(2));

        mockMvc.perform(patch("/api/v1/households/{id}/pantry/{itemId}", householdId, pantryItemId)
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(5));

        mockMvc.perform(delete("/api/v1/households/{id}/pantry/{itemId}", householdId, pantryItemId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/households/{id}/pantry/expiring", householdId)
                        .param("days", "7")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());
    }

    @Test
    void budgetCrudReplaceEditReactivateAndDelete() throws Exception {
        String token = objectMapper.readTree(mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"crud@kouzina.test","password":"correct-horse-battery","displayName":"Crud","locale":"fr"}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("accessToken").asText();
        long householdId = objectMapper.readTree(mockMvc.perform(post("/api/v1/households")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Foyer Crud\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        String body = """
                {"amountCentimes":%d,"periodType":"WEEKLY","startsOn":"2026-12-07","endsOn":"2026-12-13","reservePercent":8}
                """;
        long first = createBudget(token, householdId, body.formatted(100000));
        // A second budget replaces the active one (used to violate the one-active-budget index).
        long second = createBudget(token, householdId, body.formatted(150000));
        mockMvc.perform(get("/api/v1/households/{id}/budgets/active", householdId).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.id").value(second));

        mockMvc.perform(patch("/api/v1/budgets/{id}", second).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amountCentimes\":120000,\"reservePercent\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amountCentimes").value(120000))
                .andExpect(jsonPath("$.reservePercent").value(10));
        mockMvc.perform(patch("/api/v1/budgets/{id}", second).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"endsOn\":\"2026-12-01\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/v1/budgets/{id}", second).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reservePercent\":45}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/budgets/{id}/activate", first).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(get("/api/v1/households/{id}/budgets/active", householdId).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.id").value(first));

        mockMvc.perform(delete("/api/v1/budgets/{id}", second).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/households/{id}/budgets", householdId).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(first));
    }

    private long createBudget(String token, long householdId, String body) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/api/v1/households/{id}/budgets", householdId)
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void budgetSummaryComputesRemainingAndDailyAllowance() throws Exception {
        MvcResult registered = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"salma@kouzina.test","password":"correct-horse-battery","displayName":"Salma","locale":"fr"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode tokens = objectMapper.readTree(registered.getResponse().getContentAsString());
        String accessToken = tokens.get("accessToken").asText();

        MvcResult householdCreated = mockMvc.perform(post("/api/v1/households")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Foyer Salma"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long householdId = objectMapper.readTree(householdCreated.getResponse().getContentAsString()).get("id").asLong();

        MvcResult budgetCreated = mockMvc.perform(post("/api/v1/households/{id}/budgets", householdId)
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountCentimes":100000,"periodType":"WEEKLY","startsOn":"2026-12-07","endsOn":"2026-12-13","reservePercent":8}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long budgetId = objectMapper.readTree(budgetCreated.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/budgets/{id}/summary", budgetId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amountCentimes").value(100000))
                .andExpect(jsonPath("$.spent").value(0))
                .andExpect(jsonPath("$.remaining").value(100000))
                .andExpect(jsonPath("$.dailyAllowance").value(14285))
                .andExpect(jsonPath("$.utilizationPercent").value(0.0));

        mockMvc.perform(get("/api/v1/households/{id}/budgets/active", householdId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(budgetId));

        mockMvc.perform(get("/api/v1/households/{id}/budgets", householdId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}
