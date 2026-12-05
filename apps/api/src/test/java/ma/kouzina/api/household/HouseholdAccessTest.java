package ma.kouzina.api.household;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class HouseholdAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void householdsAreIsolatedBetweenUsers() throws Exception {
        Session amina = register("amina@example.com", "Amina");
        Session youssef = register("youssef@example.com", "Youssef");

        MvcResult mine = mockMvc.perform(get("/api/v1/households")
                        .header("Authorization", "Bearer " + amina.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andReturn();
        long myHouseholdId = objectMapper.readTree(mine.getResponse().getContentAsString())
                .get(0).get("id").asLong();

        MvcResult theirs = mockMvc.perform(get("/api/v1/households")
                        .header("Authorization", "Bearer " + youssef.accessToken()))
                .andExpect(status().isOk())
                .andReturn();
        long theirHouseholdId = objectMapper.readTree(theirs.getResponse().getContentAsString())
                .get(0).get("id").asLong();
        assertThat(myHouseholdId).isNotEqualTo(theirHouseholdId);

        mockMvc.perform(get("/api/v1/households/{id}", theirHouseholdId)
                        .header("Authorization", "Bearer " + amina.accessToken()))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/households/{id}", theirHouseholdId)
                        .header("Authorization", "Bearer " + amina.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Intrusion\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/households/{id}", myHouseholdId)
                        .header("Authorization", "Bearer " + amina.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.household.name").value("Foyer de Amina"))
                .andExpect(jsonPath("$.members.length()").value(1));

        mockMvc.perform(post("/api/v1/households/{id}/members", myHouseholdId)
                        .header("Authorization", "Bearer " + amina.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"Enfant","ageGroup":"CHILD"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.displayName").value("Enfant"))
                .andExpect(jsonPath("$.ageGroup").value("CHILD"));
    }

    private Session register(String email, String displayName) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterPayload(
                                email, "correct-horse-battery", displayName, "fr"))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return new Session(body.get("accessToken").asText(), body.get("refreshToken").asText());
    }

    private record RegisterPayload(String email, String password, String displayName, String locale) {
    }

    private record Session(String accessToken, String refreshToken) {
    }
}
