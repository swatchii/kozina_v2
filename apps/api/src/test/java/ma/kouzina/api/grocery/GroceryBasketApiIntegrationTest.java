package ma.kouzina.api.grocery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GroceryBasketApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void generateRespectsBudgetAndIsSaved() throws Exception {
        insertFixturePrices();
        String token = register("grocery@kouzina.test");

        JsonNode basket = json(perform(post("/api/v1/grocery-baskets/generate"), token,
                "{\"budgetCentimes\":5000,\"name\":\"Test 50\"}").andExpect(status().isOk()));

        assertThat(basket.get("budget").get("amount").asLong()).isEqualTo(5000);
        assertThat(basket.get("estimatedTotal").get("amount").asLong()).isLessThanOrEqualTo(5000);
        assertThat(basket.get("remaining").get("amount").asLong()).isEqualTo(5000 - basket.get("estimatedTotal").get("amount").asLong());
        assertThat(basket.get("overBudget").asBoolean()).isFalse();
        assertThat(basket.get("items").size()).isGreaterThan(0);
        assertThat(basket.get("categoryCount").asInt()).isGreaterThan(0);

        long id = basket.get("id").asLong();
        JsonNode list = json(mockMvc.perform(get("/api/v1/grocery-baskets").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()));
        assertThat(list).anySatisfy(n -> assertThat(n.get("id").asLong()).isEqualTo(id));
    }

    @Test
    void quantityIncreaseCannotExceedBudgetAndUpdatesTotal() throws Exception {
        insertFixturePrices();
        String token = register("grocery2@kouzina.test");
        JsonNode basket = json(perform(post("/api/v1/grocery-baskets/generate"), token,
                "{\"budgetCentimes\":5000}").andExpect(status().isOk()));
        long id = basket.get("id").asLong();
        long itemId = basket.get("items").get(0).get("id").asLong();

        perform(patch("/api/v1/grocery-baskets/{id}/items/{itemId}", id, itemId), token, "{\"packs\":99}")
                .andExpect(status().isConflict());

        JsonNode updated = json(perform(patch("/api/v1/grocery-baskets/{id}/items/{itemId}", id, itemId), token, "{\"packs\":1}")
                .andExpect(status().isOk()));
        assertThat(updated.get("overBudget").asBoolean()).isFalse();
        assertThat(updated.get("estimatedTotal").get("amount").asLong()).isLessThanOrEqualTo(5000);
    }

    @Test
    void removeReplaceAndAddWork() throws Exception {
        insertFixturePrices();
        String token = register("grocery3@kouzina.test");
        JsonNode basket = json(perform(post("/api/v1/grocery-baskets/generate"), token,
                "{\"budgetCentimes\":10000}").andExpect(status().isOk()));
        long id = basket.get("id").asLong();
        int count = basket.get("items").size();
        long removeId = basket.get("items").get(0).get("id").asLong();

        JsonNode afterRemove = json(mockMvc.perform(delete("/api/v1/grocery-baskets/{id}/items/{itemId}", id, removeId)
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk()));
        assertThat(afterRemove.get("items").size()).isEqualTo(count - 1);

        long replaceId = afterRemove.get("items").get(0).get("id").asLong();
        ResultActions replace = mockMvc.perform(post("/api/v1/grocery-baskets/{id}/items/{itemId}/replace", id, replaceId)
                .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content("{}"));
        int status = replace.andReturn().getResponse().getStatus();
        assertThat(status).isIn(200, 409);

        JsonNode catalog = json(mockMvc.perform(get("/api/v1/grocery-baskets/catalog").header("Authorization", "Bearer " + token)).andExpect(status().isOk()));
        java.util.Set<Long> existing = new java.util.HashSet<>();
        JsonNode current = json(mockMvc.perform(get("/api/v1/grocery-baskets/{id}", id).header("Authorization", "Bearer " + token)).andExpect(status().isOk()));
        for (JsonNode it : current.get("items")) existing.add(it.get("productId").asLong());
        Long addProductId = null;
        for (JsonNode p : catalog) { if (!existing.contains(p.get("productId").asLong())) { addProductId = p.get("productId").asLong(); break; } }
        if (addProductId != null) {
            ResultActions add = perform(post("/api/v1/grocery-baskets/{id}/items", id), token, "{\"productId\":"+addProductId+",\"packs\":1}");
            int addStatus = add.andReturn().getResponse().getStatus();
            assertThat(addStatus).isIn(200, 409);
        }
    }

        private void insertFixturePrices() {
        jdbc.update("""
                insert into product_prices (product_id, store_id, price_centimes, currency, observed_on, source,
                                            verification, status, note)
                select p.id, p.store_id,
                       greatest(1, round(case when i.base_unit = 'PIECE' then 500 * p.pack_size
                                              else 500 * p.pack_size / 1000 end))::bigint,
                       'MAD', current_date, 'ADMIN', 'VERIFIED', 'APPROVED', 'grocery test fixture'
                from products p
                join ingredients i on i.id = p.ingredient_id
                where p.store_id is not null and p.active
                  and not exists (select 1 from product_prices pp where pp.product_id = p.id and pp.status = 'APPROVED')
                """);
    }
private String register(String email) throws Exception {
        JsonNode node = json(mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\""+email+"\",\"password\":\"Test1234!\",\"displayName\":\"Grocery Test\"}"))
                .andExpect(status().isCreated()));
        return node.get("accessToken").asText();
    }

    private ResultActions perform(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, String token, String body) throws Exception {
        return mockMvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode json(ResultActions actions) throws Exception {
        return objectMapper.readTree(actions.andReturn().getResponse().getContentAsString());
    }
}
