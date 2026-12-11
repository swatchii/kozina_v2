package ma.kouzina.api.challenge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.nullValue;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class ChallengeIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    private static final String RECIPE = """
            {"title":"Lentil harira","description":"A warming soup","servings":4,"cookMinutes":35,
             "targetCostCentimes":4000,"ingredients":["200 g lentils","2 tomatoes"],"steps":["Rinse lentils","Simmer for 30 minutes"],
             "videoUrl":"https://youtu.be/example","authorId":999999,"trialCount":1000}
            """;
    private JsonNode register(String name) throws Exception {
        return json.readTree(mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + name + "@example.test\",\"password\":\"correct-horse-battery\",\"displayName\":\"" + name + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }
    private long create(String token) throws Exception {
        return json.readTree(mvc.perform(post("/api/v1/challenges").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(RECIPE)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.ingredients[0]").value("200 g lentils"))
                .andExpect(jsonPath("$.challenge.trialCount").value(0))
                .andExpect(jsonPath("$.challenge.averageRating").value(nullValue()))
                .andExpect(jsonPath("$.challenge.averageCostPerServingCentimes").value(nullValue()))
                .andReturn().getResponse().getContentAsString()).at("/challenge/id").asLong();
    }
    @Test void roundTripEnforcesIdentityOwnershipAndOneRatingPerCook() throws Exception {
        JsonNode author = register("author"); JsonNode cook = register("cook");
        String a = author.get("accessToken").asText(); String b = cook.get("accessToken").asText(); long id = create(a);
        mvc.perform(get("/api/v1/challenges/" + id).header("Authorization", "Bearer " + a))
                .andExpect(jsonPath("$.challenge.authorId").value(author.at("/user/id").asLong()));
        String trial = "{\"rating\":4,\"costCentimes\":5000,\"servings\":2,\"note\":\"Great meal\"}";
        mvc.perform(put("/api/v1/challenges/" + id + "/trial").header("Authorization", "Bearer " + a)
                .contentType(MediaType.APPLICATION_JSON).content(trial)).andExpect(status().isForbidden());
        for (int i = 0; i < 2; i++) mvc.perform(put("/api/v1/challenges/" + id + "/trial").header("Authorization", "Bearer " + b)
                .contentType(MediaType.APPLICATION_JSON).content(trial)).andExpect(status().isOk())
                .andExpect(jsonPath("$.challenge.trialCount").value(1))
                .andExpect(jsonPath("$.challenge.averageCostPerServingCentimes").value(2500))
                .andExpect(jsonPath("$.challenge.averageRating").value(4));
        mvc.perform(delete("/api/v1/challenges/" + id).header("Authorization", "Bearer " + b)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/challenges?q=lentil&maxCostPerServingCentimes=1000").header("Authorization", "Bearer " + b))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(delete("/api/v1/challenges/" + id).header("Authorization", "Bearer " + a)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/challenges/" + id).header("Authorization", "Bearer " + b)).andExpect(status().isNotFound());
    }
    @Test void rejectsInjectionUnsafeUrlsInvalidAmountsAndUnboundedReads() throws Exception {
        String token = register("security").get("accessToken").asText();
        mvc.perform(get("/api/v1/challenges")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/challenges").header("Authorization", "Bearer invalid.jwt.token")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/challenges?size=10000").header("Authorization", "Bearer " + token)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/challenges").param("q", "' OR 1=1 --").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        for (String body : new String[] { RECIPE.replace("https://youtu.be/example", "http://127.0.0.1/admin"),
                RECIPE.replace("Lentil harira", "<script>alert(1)</script>"), RECIPE.replace("4000", "-1"),
                RECIPE.replace("4000", "4.5"), RECIPE.replace("\"servings\":4", "\"servings\":0") }) {
            mvc.perform(post("/api/v1/challenges").header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/v1/challenges").header("Authorization", "Bearer " + token)
                .contentType(MediaType.TEXT_PLAIN).content(RECIPE)).andExpect(status().isUnsupportedMediaType());
        mvc.perform(get("/api/v1/challenges").header("Authorization", "Bearer " + token))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }
}
