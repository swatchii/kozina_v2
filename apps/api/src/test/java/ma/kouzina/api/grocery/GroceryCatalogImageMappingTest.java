package ma.kouzina.api.grocery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GroceryCatalogImageMappingTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void catalogImageSlugsAreStableAndExplicit() throws Exception {
        insertFixturePrices();
        String token = register("imgmap@kouzina.test");
        JsonNode catalog = objectMapper.readTree(mockMvc.perform(get("/api/v1/grocery-baskets/catalog")
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(catalog.size()).isGreaterThan(0);
        Map<String, Set<Long>> slugToProducts = new HashMap<>();
        for (JsonNode p : catalog) {
            String slug = p.get("imageSlug").asText();
            long productId = p.get("productId").asLong();
            assertThat(slug).as("product %s slug", productId).isNotBlank();
            assertThat(slug).matches("^[a-z0-9]+(?:-[a-z0-9]+)*$");
            assertThat(p.get("name").asText()).isNotBlank();
            slugToProducts.computeIfAbsent(slug, k -> new HashSet<>()).add(productId);
        }
        // same slug for same ingredient is allowed (different pack sizes), but slug must not be random/empty
        assertThat(slugToProducts).isNotEmpty();
    }

    private void insertFixturePrices() {
        jdbc.update("""
                insert into product_prices (product_id, store_id, price_centimes, currency, observed_on, source,
                                            verification, status, note)
                select p.id, p.store_id,
                       greatest(1, round(case when i.base_unit = 'PIECE' then 500 * p.pack_size
                                              else 500 * p.pack_size / 1000 end))::bigint,
                       'MAD', current_date, 'ADMIN', 'VERIFIED', 'APPROVED', 'mapping test fixture'
                from products p
                join ingredients i on i.id = p.ingredient_id
                where p.store_id is not null and p.active
                  and not exists (select 1 from product_prices pp where pp.product_id = p.id and pp.status = 'APPROVED')
                """);
    }

    private String register(String email) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/auth/register")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"email\":\""+email+"\",\"password\":\"Test1234!\",\"displayName\":\"Map Test\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        return node.get("accessToken").asText();
    }
}
