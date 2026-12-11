package ma.kouzina.api.meal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties="app.marketplace.mode=sandbox") @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class MealCheckoutIntegrationTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate jdbc;
    private static final String CRITERIA="""
        {"budgetCentimes":50000,"servings":2,"maxCookMinutes":120,"maxReadyMinutes":180,"maxDistanceKm":15,
        "latitude":33.59,"longitude":-7.62,"priority":"BALANCED","dietaryTags":[],"excludedAllergens":[],
        "excludedIngredients":[],"minVegetableGrams":0,"usePantry":false}
        """;
    private String register() throws Exception {
        return json.readTree(mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\""+UUID.randomUUID()+"@example.test\",\"password\":\"correct-horse-battery\",\"displayName\":\"Test Cook\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("accessToken").asText();
    }
    private JsonNode quote(String token) throws Exception {
        var result=json.readTree(mvc.perform(post("/api/v1/meals/recommendations").header("Authorization","Bearer "+token)
                .contentType(MediaType.APPLICATION_JSON).content(CRITERIA)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.sandbox").value(true))
                .andReturn().getResponse().getContentAsString());
        var recipe=result.get("recommendations").get(0); JsonNode option=null;
        for(var o:recipe.get("options")) if(!"COOK".equals(o.get("mode").asText())) {option=o;break;}
        assertThat(option).isNotNull();
        String body="{\"criteria\":"+CRITERIA+",\"recipeId\":"+recipe.get("recipeId")+",\"optionKey\":\""+option.get("key").asText()+"\",\"totalCentimes\":1}";
        return json.readTree(mvc.perform(post("/api/v1/meals/quotes").header("Authorization","Bearer "+token)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }
    private String payment(JsonNode q,String key,String outcome) {
        return "{\"quoteId\":\""+q.get("id").asText()+"\",\"idempotencyKey\":\""+key+"\",\"outcome\":\""+outcome+"\",\"deliveryArea\":\"CENTRE\",\"totalCentimes\":1}";
    }
    @Test void serverPricesPaymentIsIdempotentAndQuoteCannotBeUsedTwice() throws Exception {
        String token=register();var q=quote(token);String key=UUID.randomUUID().toString();String body=payment(q,key,"APPROVE");
        String first=mvc.perform(post("/api/v1/meals/checkout").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SANDBOX_PAID"))
                .andExpect(jsonPath("$.totalCentimes").value(q.at("/option/totalCentimes").asLong()))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(post("/api/v1/meals/checkout").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(content().json(first));
        mvc.perform(post("/api/v1/meals/checkout").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON)
                .content(payment(q,UUID.randomUUID().toString(),"APPROVE"))).andExpect(status().isConflict());
        mvc.perform(post("/api/v1/meals/checkout").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON)
                .content(payment(q,key,"DECLINE"))).andExpect(status().isConflict());
    }
    @Test void enforcesOwnershipAndDoesNotExposeOtherUsersOrders() throws Exception {
        String a=register(),b=register();var q=quote(a);
        mvc.perform(post("/api/v1/meals/checkout").header("Authorization","Bearer "+b).contentType(MediaType.APPLICATION_JSON)
                .content(payment(q,UUID.randomUUID().toString(),"APPROVE"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/meals/orders").header("Authorization","Bearer "+b)).andExpect(jsonPath("$.length()").value(0));
    }
    @Test void rejectsExpiredQuoteAndRecordsDecline() throws Exception {
        String token=register();var q=quote(token);
        jdbc.update("UPDATE meal_quotes SET expires_at='2000-01-01T00:00:00Z' WHERE id=?",UUID.fromString(q.get("id").asText()));
        mvc.perform(post("/api/v1/meals/checkout").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON)
                .content(payment(q,UUID.randomUUID().toString(),"APPROVE"))).andExpect(status().isConflict());
        var fresh=quote(token);
        mvc.perform(post("/api/v1/meals/checkout").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON)
                .content(payment(fresh,UUID.randomUUID().toString(),"DECLINE"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SANDBOX_DECLINED"));
    }
    @Test void validatesRequestsAndRejectsUnavailableOffersAndForeignPantry() throws Exception {
        String token=register();
        mvc.perform(post("/api/v1/meals/recommendations").contentType(MediaType.APPLICATION_JSON).content(CRITERIA)).andExpect(status().isUnauthorized());
        for(String bad:new String[]{CRITERIA.replace("50000","-1"),CRITERIA.replace("50000","4.5"),CRITERIA.replace("33.59","48.8"),
                CRITERIA.replace("\"BALANCED\"","\"FAKE\"")})
            mvc.perform(post("/api/v1/meals/recommendations").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(bad))
                    .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/meals/quotes").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"criteria\":"+CRITERIA+",\"recipeId\":1,\"optionKey\":\"https://evil.example\"}"))
                .andExpect(status().isConflict());
        String foreign=CRITERIA.replace("\"usePantry\":false","\"usePantry\":true,\"householdId\":999999");
        mvc.perform(post("/api/v1/meals/recommendations").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(foreign))
                .andExpect(status().isNotFound());
    }
}
