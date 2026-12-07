package ma.kouzina.api.plan;

import java.util.HashSet;
import java.util.Set;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 3 gate: the brief's example (1000 MAD, 7 days, 2 adults, 3 meals, <= 45 min) produces a feasible plan, and
 * replacing one meal keeps plan and shopping-list totals consistent.
 *
 * <p>The seed catalog deliberately has no prices. This test inserts a TEST-ONLY set of approved observations
 * (rolled back after each test) so the planner has something to cost.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PlanApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void briefExampleIsFeasibleAndReplaceKeepsTotalsConsistent() throws Exception {
        insertFixturePrices();
        String token = register("gate@kouzina.test");
        long householdId = createHouseholdWithTwoAdults(token);
        createBudget(token, householdId, 100_000);

        JsonNode plan = json(perform(post("/api/v1/households/{id}/plans", householdId), token, """
                {"startsOn":"2026-12-07","endsOn":"2026-12-13","slots":["BREAKFAST","LUNCH","DINNER"],"maxCookMinutes":45}
                """).andExpect(status().isCreated()));

        assertThat(plan.get("feasibility").asText()).isEqualTo("FEASIBLE");
        assertThat(plan.get("meals")).hasSize(21);
        long available = plan.at("/available/amount").asLong();
        long total = plan.at("/estimatedTotal/amount").asLong();
        assertThat(available).isEqualTo(92_000);
        assertThat(total).isPositive().isLessThanOrEqualTo(available);
        assertThat(plan.at("/remaining/amount").asLong()).isEqualTo(available - total);
        java.util.Map<Long, Integer> uses = new java.util.HashMap<>();
        java.util.Map<String, java.util.Set<Long>> perDay = new java.util.HashMap<>();
        for (JsonNode meal : plan.get("meals")) {
            assertThat(meal.at("/recipe/totalMinutes").asInt()).isLessThanOrEqualTo(45);
            assertThat(meal.get("servings").asInt()).isEqualTo(2);
            long recipe = meal.at("/recipe/id").asLong();
            uses.merge(recipe, 1, Integer::sum);
            assertThat(perDay.computeIfAbsent(meal.get("date").asText(), d -> new java.util.HashSet<>()).add(recipe))
                    .as("no dish twice on %s", meal.get("date").asText()).isTrue();
        }
        // Variety: with the full catalog no dish comes back more than twice a week.
        assertThat(uses.values()).allSatisfy(count -> assertThat(count).isLessThanOrEqualTo(2));
        assertThat(uses.size()).isGreaterThanOrEqualTo(11);
        long planId = plan.get("id").asLong();
        assertListMatchesPlan(token, planId, total);

        // Replace day 1 lunch with the best alternative.
        JsonNode lunch = plan.get("meals").get(1);
        JsonNode replaced = json(perform(post("/api/v1/plans/{id}/meals/{mealId}/replace", planId,
                lunch.get("id").asLong()), token, "{}").andExpect(status().isOk()));
        JsonNode newLunch = replaced.get("meals").get(1);
        assertThat(newLunch.get("id").asLong()).isEqualTo(lunch.get("id").asLong());
        assertThat(newLunch.at("/recipe/id").asLong()).isNotEqualTo(lunch.at("/recipe/id").asLong());
        long replacedTotal = replaced.at("/estimatedTotal/amount").asLong();
        assertThat(replaced.at("/remaining/amount").asLong()).isEqualTo(available - replacedTotal);
        assertListMatchesPlan(token, planId, replacedTotal);

        // Determinism: the same request on a fresh plan gives the same total and recipes.
        JsonNode again = json(perform(post("/api/v1/households/{id}/plans", householdId), token, """
                {"startsOn":"2026-12-07","endsOn":"2026-12-13","slots":["BREAKFAST","LUNCH","DINNER"],"maxCookMinutes":45}
                """).andExpect(status().isCreated()));
        assertThat(again.at("/estimatedTotal/amount").asLong()).isEqualTo(total);
        for (int i = 0; i < 21; i++) {
            assertThat(again.get("meals").get(i).at("/recipe/id").asLong())
                    .isEqualTo(plan.get("meals").get(i).at("/recipe/id").asLong());
        }
    }

    @Test
    void lockedMealsSurviveRegenerateAndCannotBeReplaced() throws Exception {
        insertFixturePrices();
        String token = register("lock@kouzina.test");
        long householdId = createHouseholdWithTwoAdults(token);
        createBudget(token, householdId, 100_000);

        JsonNode plan = json(perform(post("/api/v1/households/{id}/plans", householdId), token, """
                {"startsOn":"2026-12-07","endsOn":"2026-12-09","slots":["LUNCH","DINNER"],"maxCookMinutes":45}
                """).andExpect(status().isCreated()));
        long planId = plan.get("id").asLong();
        long mealId = plan.get("meals").get(0).get("id").asLong();

        // Lock the first meal on a specific (non-default) recipe.
        JsonNode swapped = json(perform(post("/api/v1/plans/{id}/meals/{mealId}/replace", planId, mealId), token, "{}")
                .andExpect(status().isOk()));
        long chosenRecipe = swapped.get("meals").get(0).at("/recipe/id").asLong();
        perform(post("/api/v1/plans/{id}/meals/{mealId}/lock", planId, mealId), token, """
                {"locked":true}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.meals[0].locked").value(true));

        JsonNode regenerated = json(perform(post("/api/v1/plans/{id}/regenerate", planId), token, "{}")
                .andExpect(status().isOk()));
        assertThat(regenerated.get("meals").get(0).at("/recipe/id").asLong()).isEqualTo(chosenRecipe);
        assertListMatchesPlan(token, planId, regenerated.at("/estimatedTotal/amount").asLong());

        perform(post("/api/v1/plans/{id}/meals/{mealId}/replace", planId, mealId), token, "{}")
                .andExpect(status().isConflict());
    }

    @Test
    void servingsChangeRecomputesAndShoppingTicksPersist() throws Exception {
        insertFixturePrices();
        String token = register("servings@kouzina.test");
        long householdId = createHouseholdWithTwoAdults(token);
        createBudget(token, householdId, 100_000);

        JsonNode plan = json(perform(post("/api/v1/households/{id}/plans", householdId), token, """
                {"startsOn":"2026-12-07","endsOn":"2026-12-07","slots":["DINNER"],"maxCookMinutes":45}
                """).andExpect(status().isCreated()));
        long planId = plan.get("id").asLong();
        long mealId = plan.get("meals").get(0).get("id").asLong();
        long mealCost = plan.at("/meals/0/estimatedCost/amount").asLong();

        JsonNode list = json(mockMvc.perform(get("/api/v1/plans/{id}/shopping-list", planId)
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk()));
        long listId = list.get("id").asLong();
        JsonNode first = list.get("items").get(0);
        perform(patch("/api/v1/shopping-lists/{id}/items/{itemId}", listId, first.get("id").asLong()), token, """
                {"purchased":true}
                """).andExpect(status().isOk());

        JsonNode bigger = json(perform(patch("/api/v1/plans/{id}/meals/{mealId}", planId, mealId), token, """
                {"servings":6}
                """).andExpect(status().isOk()));
        assertThat(bigger.at("/meals/0/estimatedCost/amount").asLong()).isGreaterThan(mealCost);
        JsonNode after = assertListMatchesPlan(token, planId, bigger.at("/estimatedTotal/amount").asLong());

        boolean stillTicked = false;
        for (JsonNode item : after.get("items")) {
            if (item.get("ingredientId").asLong() == first.get("ingredientId").asLong()) {
                stillTicked = item.get("purchased").asBoolean();
            }
        }
        assertThat(stillTicked).isTrue();
    }

    @Test
    void withoutApprovedPricesThePlannerRefusesAndSaysWhy() throws Exception {
        String token = register("noprice@kouzina.test");
        long householdId = createHouseholdWithTwoAdults(token);
        createBudget(token, householdId, 100_000);

        perform(post("/api/v1/households/{id}/plans", householdId), token, """
                {"startsOn":"2026-12-07","endsOn":"2026-12-13"}
                """)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NO_ELIGIBLE_RECIPES"));
    }

    @Test
    void recipesAreListedWithDetailAndNoInventedCost() throws Exception {
        String token = register("recipes@kouzina.test");

        JsonNode page = json(mockMvc.perform(get("/api/v1/recipes").param("size", "100")
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk()));
        assertThat(page.get("totalElements").asInt()).isEqualTo(59);
        for (JsonNode r : page.get("content")) {
            JsonNode image = r.get("image");
            assertThat(image.isObject()).as("every seeded recipe ships with a photo").isTrue();
            assertThat(image.get("url").asText()).startsWith("/recipes/");
            assertThat(image.get("credit").asText()).isNotBlank();
            assertThat(image.get("sourceUrl").asText()).startsWith("http");
            assertThat(image.get("license").asText()).isNotBlank();
            assertThat(image.get("licenseUrl").asText()).startsWith("https://creativecommons.org/");
        }

        JsonNode quickVegan = json(mockMvc.perform(get("/api/v1/recipes")
                .param("tag", "VEGAN").param("maxMinutes", "30").param("size", "100")
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk()));
        for (JsonNode r : quickVegan.get("content")) {
            assertThat(r.get("totalMinutes").asInt()).isLessThanOrEqualTo(30);
            assertThat(r.get("dietaryTags").toString()).contains("VEGAN");
        }

        long id = page.get("content").get(0).get("id").asLong();
        JsonNode detail = json(mockMvc.perform(get("/api/v1/recipes/{id}", id)
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk()));
        assertThat(detail.get("steps").size()).isGreaterThan(0);
        assertThat(detail.get("ingredients").size()).isGreaterThan(0);
        assertThat(detail.at("/image/url").asText())
                .isEqualTo(page.at("/content/0/image/url").asText());
        assertThat(detail.at("/image/credit").asText()).isNotBlank();
        assertThat(detail.hasNonNull("costPerServing")).as("no cost without approved prices").isFalse();
        assertThat(detail.get("missingPrices").size()).isGreaterThan(0);
    }

    @Test
    void budgetIntelligenceIsPersistedAndShortfallExplainsTheGap() throws Exception {
        insertFixturePrices();
        String token = register("intel@kouzina.test");
        long householdId = createHouseholdWithTwoAdults(token);
        createBudget(token, householdId, 100_000);

        JsonNode plan = json(perform(post("/api/v1/households/{id}/plans", householdId), token, """
                {"startsOn":"2026-12-07","endsOn":"2026-12-09","slots":["BREAKFAST","LUNCH","DINNER"],"maxCookMinutes":45,"singleStore":true}
                """).andExpect(status().isCreated()));
        assertThat(plan.get("singleStore").asBoolean()).isTrue();
        assertThat(plan.get("waste").get("amount").asLong()).isGreaterThanOrEqualTo(0);
        assertThat(plan.get("wastePercent").asInt()).isBetween(0, 100);
        assertThat(plan.get("seasonalScore").asInt()).isGreaterThanOrEqualTo(0);
        assertThat(plan.get("substitutions").isArray()).isTrue();
        assertThat(plan.hasNonNull("shortfall")).isFalse();
        assertThat(plan.get("warnings").toString()).doesNotContain("BUDGET_SHORTFALL");
        for (JsonNode meal : plan.get("meals")) {
            assertThat(meal.at("/recipe/imageUrl").asText()).startsWith("/recipes/");
        }

        long planId = plan.get("id").asLong();
        JsonNode reloaded = json(mockMvc.perform(get("/api/v1/plans/{id}", planId)
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk()));
        assertThat(reloaded.get("singleStore").asBoolean()).isTrue();
        assertThat(reloaded.at("/waste/amount").asLong()).isEqualTo(plan.at("/waste/amount").asLong());
        assertThat(reloaded.at("/wastePercent").asInt()).isEqualTo(plan.at("/wastePercent").asInt());

        // 2 MAD cannot cover three days for two adults: the gap and deterministic options must be explicit.
        String poorToken = register("shortfall@kouzina.test");
        long poorHousehold = createHouseholdWithTwoAdults(poorToken);
        createBudget(poorToken, poorHousehold, 200);
        JsonNode broken = json(perform(post("/api/v1/households/{id}/plans", poorHousehold), poorToken, """
                {"startsOn":"2026-12-07","endsOn":"2026-12-09","slots":["LUNCH","DINNER"],"maxCookMinutes":45}
                """).andExpect(status().isCreated()));
        assertThat(broken.get("feasibility").asText()).isEqualTo("INFEASIBLE");
        assertThat(broken.hasNonNull("shortfall")).isTrue();
        assertThat(broken.at("/shortfall/gap/amount").asLong()).isPositive();
        assertThat(broken.at("/shortfall/options/0/code").asText()).isEqualTo("INCREASE_BUDGET");
        assertThat(broken.at("/shortfall/options/0/saves/amount").asLong())
                .isEqualTo(broken.at("/shortfall/gap/amount").asLong());
        assertThat(broken.get("warnings").toString()).contains("BUDGET_SHORTFALL");
    }

    // --- helpers -------------------------------------------------------------------------------------------------

    private JsonNode assertListMatchesPlan(String token, long planId, long planTotal) throws Exception {
        JsonNode list = json(mockMvc.perform(get("/api/v1/plans/{id}/shopping-list", planId)
                .header("Authorization", "Bearer " + token)).andExpect(status().isOk()));
        assertThat(list.at("/estimatedTotal/amount").asLong()).isEqualTo(planTotal);
        long sum = 0;
        Set<Long> ingredients = new HashSet<>();
        for (JsonNode item : list.get("items")) {
            sum += item.at("/total/amount").asLong();
            assertThat(ingredients.add(item.get("ingredientId").asLong())).as("one line per ingredient").isTrue();
            if (item.get("packCount").asInt() > 0) {
                assertThat(item.at("/total/amount").asLong())
                        .isEqualTo(item.get("packCount").asLong() * item.at("/unitPrice/amount").asLong());
            }
        }
        assertThat(sum).isEqualTo(planTotal);
        assertThat(list.get("unpricedCount").asInt()).isZero();
        return list;
    }

    private String register(String email) throws Exception {
        JsonNode body = json(mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"correct-horse-battery","displayName":"Test","locale":"fr"}
                        """.formatted(email))).andExpect(status().isCreated()));
        return body.get("accessToken").asText();
    }

    private long createHouseholdWithTwoAdults(String token) throws Exception {
        JsonNode household = json(perform(post("/api/v1/households"), token, """
                {"name":"Foyer test"}
                """).andExpect(status().isCreated()));
        long id = household.get("id").asLong();
        perform(post("/api/v1/households/{id}/members", id), token, """
                {"displayName":"Partenaire","ageGroup":"ADULT"}
                """).andExpect(status().isCreated());
        return id;
    }

    private void createBudget(String token, long householdId, long centimes) throws Exception {
        perform(post("/api/v1/households/{id}/budgets", householdId), token, """
                {"amountCentimes":%d,"periodType":"WEEKLY","startsOn":"2026-12-07","endsOn":"2026-12-13","reservePercent":8}
                """.formatted(centimes)).andExpect(status().isCreated());
    }

    private ResultActions perform(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
            String token, String body) throws Exception {
        return mockMvc.perform(builder.header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    /**
     * TEST FIXTURE ONLY: plausible Casablanca prices (MAD per kg / L, or per piece), approved and dated 2026-12-01.
     * These are never seeded into the application database.
     */
    private void insertFixturePrices() {
        jdbc.update("""
                insert into product_prices (product_id, store_id, price_centimes, currency, observed_on, source,
                                            verification, status, note)
                select p.id, p.store_id,
                       greatest(1, round(case when i.base_unit = 'PIECE' then v.c * p.pack_size
                                              else v.c * p.pack_size / 1000 end))::bigint,
                       'MAD', date '2026-12-01', 'ADMIN', 'VERIFIED', 'APPROVED', 'test fixture'
                from products p
                join ingredients i on i.id = p.ingredient_id
                join (values
                    ('tomato', 600), ('onion', 500), ('potato', 500), ('carrot', 500), ('zucchini', 600),
                    ('eggplant', 600), ('bell_pepper', 800), ('spinach', 1000), ('cabbage', 400),
                    ('cauliflower', 600), ('broccoli', 1500), ('scallion', 1000), ('leek', 600), ('celery', 800),
                    ('turnip', 500), ('canned_tomato', 2500), ('lemon', 2500), ('dates', 4000), ('chickpea', 1800),
                    ('lentil', 1600), ('broad_bean', 1500), ('rice', 1400), ('couscous', 1600), ('semolina', 1000),
                    ('pasta', 1400), ('flour', 800), ('chicken_breast', 6000), ('chicken_liver', 4000),
                    ('beef', 11000), ('lamb', 12000), ('salmon', 18000), ('sardines', 1500), ('shrimp', 12000),
                    ('tuna', 9000), ('eggs', 130), ('tofu', 6000), ('milk', 800), ('yogurt', 2000), ('cheese', 8000),
                    ('butter', 9000), ('olive_oil', 7000), ('argan_oil', 40000), ('cumin', 8000), ('paprika', 6000),
                    ('turmeric', 6000), ('cinnamon', 8000), ('harissa', 4000), ('ginger', 8000), ('honey', 12000),
                    ('olive', 3000), ('preserved_lemon', 300), ('garlic', 3000), ('parsley', 2000),
                    ('coriander', 2000), ('mint', 2000), ('salt', 300), ('black_pepper', 15000),
                    ('vegetable_oil', 1800), ('sugar', 800), ('green_tea', 10000), ('bread', 150),
                    ('white_beans', 2000), ('peas', 2500), ('prunes', 6000), ('raisins', 6000), ('almonds', 12000),
                    ('vermicelli', 1600), ('barley_grits', 1200), ('yeast', 6000), ('white_fish', 4000), ('jben', 6000)
                ) as v(code, c) on v.code = i.code
                where p.store_id is not null and p.active
                """);
    }
}
