package ma.kouzina.api.grocery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class GroceryBasketApiIntegrationTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate jdbc;
    private static final LocalDate TODAY=LocalDate.now(ZoneId.of("Africa/Casablanca"));
    private record Fixture(String token,long household,long budget,JsonNode plan) { }
    private JsonNode send(String url,String token,String body) throws Exception {
        return json.readTree(mvc.perform(post(url).header("Authorization",token.isBlank()?"":"Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString());
    }
    private JsonNode read(String url,String token) throws Exception {
        return json.readTree(mvc.perform(get(url).header("Authorization","Bearer "+token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }
    private String token() throws Exception {
        return send("/api/v1/auth/register","", "{\"email\":\""+UUID.randomUUID()+"@example.test\",\"password\":\"correct-horse-battery\",\"displayName\":\"Test household\"}")
                .get("accessToken").asText();
    }
    private Fixture fixture() throws Exception {
        jdbc.update("""
            INSERT INTO product_prices(product_id,store_id,price_centimes,currency,observed_on,source,verification,status,note)
            SELECT p.id,p.store_id,greatest(1,round(CASE WHEN i.base_unit='PIECE' THEN 500*p.pack_size ELSE 500*p.pack_size/1000 END))::bigint,
            'MAD',current_date,'ADMIN','VERIFIED','APPROVED','TEST-ONLY price fixture'
            FROM products p JOIN ingredients i ON i.id=p.ingredient_id WHERE p.active AND p.store_id IS NOT NULL
            """);
        String t=token();long hh=read("/api/v1/households",t).get(0).get("id").asLong();
        long budget=send("/api/v1/households/"+hh+"/budgets",t,"{\"amountCentimes\":100000,\"startsOn\":\""+TODAY+"\",\"endsOn\":\""+TODAY.plusDays(2)+"\",\"reservePercent\":8}")
                .get("id").asLong();
        JsonNode plan=send("/api/v1/households/"+hh+"/plans",t,"{\"name\":\"Meal-linked test\",\"startsOn\":\""+TODAY+"\",\"endsOn\":\""+TODAY.plusDays(2)+"\",\"slots\":[\"LUNCH\"],\"servings\":2,\"maxCookMinutes\":120}");
        return new Fixture(t,hh,budget,plan);
    }
    private JsonNode basket(Fixture f) throws Exception { return send("/api/v1/grocery-baskets/generate",f.token(),"{\"mealPlanId\":"+f.plan().get("id")+"}"); }
    private JsonNode summary(Fixture f) throws Exception { return read("/api/v1/budgets/"+f.budget()+"/summary",f.token()); }
    private String purchase(UUID key,long amount,String quantity,LocalDate date) {
        return "{\"idempotencyKey\":\""+key+"\",\"totalCentimes\":"+amount+",\"quantity\":"+quantity+",\"occurredOn\":\""+date+"\"}";
    }
    @Test void quantitiesMatchMealsAndRefreshAfterPortionChangesWithoutFillingBudget() throws Exception {
        Fixture f=fixture();JsonNode b=basket(f);long planId=f.plan().get("id").asLong();
        assertThat(b.get("mealCount").asInt()).isEqualTo(3);assertThat(b.get("totalPortions").asInt()).isEqualTo(6);
        assertThat(b.get("days").asInt()).isEqualTo(3);assertThat(b.get("unpricedCount").asInt()).isZero();
        assertThat(b.at("/estimatedTotal/amount").asLong()).isLessThan(b.at("/budget/amount").asLong());assertQuantities(b,planId);
        long mealId=f.plan().get("meals").get(0).get("id").asLong();
        mvc.perform(patch("/api/v1/plans/"+planId+"/meals/"+mealId).header("Authorization","Bearer "+f.token()).contentType(MediaType.APPLICATION_JSON).content("{\"servings\":4}"))
                .andExpect(status().isOk());
        JsonNode updated=read("/api/v1/grocery-baskets/"+b.get("id"),f.token());
        assertThat(updated.get("totalPortions").asInt()).isEqualTo(8);assertQuantities(updated,planId);
        assertThat(basket(f).get("id")).isEqualTo(b.get("id"));
    }
    private void assertQuantities(JsonNode b,long planId) {
        for(JsonNode item:b.get("items")) {
            BigDecimal required=jdbc.queryForObject("""
                SELECT sum(ri.quantity*m.servings) FROM meals m JOIN recipe_ingredients ri ON ri.recipe_id=m.recipe_id
                WHERE m.meal_plan_id=? AND m.meal_type<>'DINING_OUT' AND NOT ri.optional AND ri.ingredient_id=?
                """,BigDecimal.class,planId,item.get("ingredientId").asLong());
            assertThat(item.get("requiredQty").decimalValue()).isEqualByComparingTo(required);
            assertThat(item.get("purchaseQty").decimalValue()).isGreaterThanOrEqualTo(required.subtract(item.get("pantryQty").decimalValue()));
            assertThat(item.get("usedByMeals").size()).isPositive();
        }
    }
    @Test void actualAmountsAreIdempotentSupportPartialPurchasesAndSurviveRegeneration() throws Exception {
        Fixture f=fixture();JsonNode b=basket(f);long plan=f.plan().get("id").asLong();
        JsonNode list=read("/api/v1/plans/"+plan+"/shopping-list",f.token()),item=list.get("items").get(0);
        String url="/api/v1/shopping-lists/"+list.get("id")+"/items/"+item.get("id")+"/purchases";
        UUID key=UUID.randomUUID();String body=purchase(key,1234,"0.001",TODAY);
        JsonNode receipt=send(url,f.token(),body);assertThat(send(url,f.token(),body).get("id")).isEqualTo(receipt.get("id"));
        mvc.perform(post(url).header("Authorization","Bearer "+f.token()).contentType(MediaType.APPLICATION_JSON).content(purchase(key,1235,"0.001",TODAY)))
                .andExpect(status().isConflict());
        assertThat(summary(f).get("spent").asLong()).isEqualTo(1234);assertThat(summary(f).get("remaining").asLong()).isEqualTo(98766);
        JsonNode bought=read("/api/v1/plans/"+plan+"/shopping-list",f.token());
        assertThat(bought.at("/purchasedTotal/amount").asLong()).isEqualTo(1234);
        assertThat(bought.get("items").get(0).get("outstandingQty").decimalValue()).isPositive();
        send("/api/v1/plans/"+plan+"/regenerate",f.token(),"{}");
        assertThat(read("/api/v1/grocery-baskets/"+b.get("id"),f.token()).at("/actualTotal/amount").asLong()).isEqualTo(1234);
        assertThat(summary(f).get("spent").asLong()).isEqualTo(1234);
        for(int n=0;n<2;n++) mvc.perform(delete("/api/v1/expenses/"+receipt.get("id").asText()).header("Authorization","Bearer "+f.token())).andExpect(status().isNoContent());
        assertThat(summary(f).get("spent").asLong()).isZero();
    }
    @Test void filtersBudgetDatesAndHouseholdsAndRejectsInvalidActualAmounts() throws Exception {
        Fixture f=fixture();JsonNode b=basket(f);String outsider=token();
        long list=b.get("shoppingListId").asLong(),item=b.get("items").get(0).get("id").asLong();
        String url="/api/v1/shopping-lists/"+list+"/items/"+item+"/purchases";
        send(url,f.token(),purchase(UUID.randomUUID(),999,"1",TODAY.minusDays(1)));
        assertThat(summary(f).get("spent").asLong()).isZero();
        mvc.perform(post(url).header("Authorization","Bearer "+outsider).contentType(MediaType.APPLICATION_JSON).content(purchase(UUID.randomUUID(),1,"1",TODAY)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/shopping-lists/"+list+"/purchases").header("Authorization","Bearer "+outsider)).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/grocery-baskets/generate").header("Authorization","Bearer "+outsider).contentType(MediaType.APPLICATION_JSON).content("{\"mealPlanId\":"+f.plan().get("id")+"}"))
                .andExpect(status().isNotFound());
        for(String bad:new String[]{purchase(UUID.randomUUID(),-1,"1",TODAY),purchase(UUID.randomUUID(),1,"0",TODAY),purchase(UUID.randomUUID(),1,"1",TODAY.plusDays(1)),
                purchase(UUID.randomUUID(),1,"1",TODAY).replace("\"totalCentimes\":1,",""),purchase(UUID.randomUUID(),1,"1",TODAY).replace("\"totalCentimes\":1,","\"totalCentimes\":1.5,")})
            mvc.perform(post(url).header("Authorization","Bearer "+f.token()).contentType(MediaType.APPLICATION_JSON).content(bad)).andExpect(status().isBadRequest());
    }
    @Test void diningEstimateIsNotSpendingAndMixedPlanPortionsAndRegenerationWork() throws Exception {
        Fixture f=fixture();long plan=f.plan().get("id").asLong(),meal=f.plan().get("meals").get(0).get("id").asLong();
        send("/api/v1/plans/"+plan+"/meals/"+meal+"/dining-out",f.token(),"{\"name\":\"Test restaurant\",\"estimatedCostCentimes\":2000}");
        assertThat(summary(f).get("spent").asLong()).isZero();
        send("/api/v1/plans/"+plan+"/meals/"+meal+"/purchases",f.token(),purchase(UUID.randomUUID(),1800,"2",TODAY));
        assertThat(summary(f).get("spent").asLong()).isEqualTo(1800);
        mvc.perform(patch("/api/v1/plans/"+plan+"/meals/"+meal).header("Authorization","Bearer "+f.token()).contentType(MediaType.APPLICATION_JSON).content("{\"servings\":3}"))
                .andExpect(status().isOk());
        send("/api/v1/plans/"+plan+"/regenerate",f.token(),"{}");
        assertThat(summary(f).get("spent").asLong()).isEqualTo(1800);assertThat(basket(f).get("mealCount").asInt()).isEqualTo(2);
    }
    @Test void requiresPlanAndProtectsRequiredIngredientQuantities() throws Exception {
        Fixture f=fixture();
        mvc.perform(post("/api/v1/grocery-baskets/generate").header("Authorization","Bearer "+f.token()).contentType(MediaType.APPLICATION_JSON).content("{\"budgetCentimes\":10000}"))
                .andExpect(status().isBadRequest());
        JsonNode b=basket(f);long id=b.get("id").asLong(),item=b.get("items").get(0).get("id").asLong();
        mvc.perform(delete("/api/v1/grocery-baskets/"+id+"/items/"+item).header("Authorization","Bearer "+f.token())).andExpect(status().isConflict());
        mvc.perform(patch("/api/v1/shopping-lists/"+b.get("shoppingListId")+"/items/"+item).header("Authorization","Bearer "+f.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"purchaseQty\":1}")).andExpect(status().isConflict());
    }
    @Test void legacyCheckboxIsExplicitlyUnconfirmedRatherThanInventingAnActualCost() throws Exception {
        Fixture f=fixture();JsonNode b=basket(f);long item=b.get("items").get(0).get("id").asLong();
        mvc.perform(patch("/api/v1/shopping-lists/"+b.get("shoppingListId")+"/items/"+item).header("Authorization","Bearer "+f.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"purchased\":true}")).andExpect(status().isOk());
        assertThat(summary(f).get("spent").asLong()).isZero();assertThat(summary(f).get("unconfirmedPurchases").asInt()).isEqualTo(1);
    }
    @Test void buyingExactlyWhatMealsNeedDoesNotRequireBuyingUnusedPackRemainders() throws Exception {
        Fixture f=fixture();JsonNode b=basket(f),selected=null;
        for(JsonNode i:b.get("items")) if(i.get("purchaseQty").decimalValue().compareTo(i.get("requiredQty").decimalValue())>0) {selected=i;break;}
        assertThat(selected).isNotNull();
        String quantity=selected.get("requiredQty").decimalValue().subtract(selected.get("pantryQty").decimalValue()).toPlainString();
        send("/api/v1/shopping-lists/"+b.get("shoppingListId")+"/items/"+selected.get("id")+"/purchases",f.token(),purchase(UUID.randomUUID(),500,quantity,TODAY));
        JsonNode refreshed=read("/api/v1/plans/"+f.plan().get("id")+"/shopping-list",f.token());
        for(JsonNode i:refreshed.get("items")) if(i.get("ingredientId").asLong()==selected.get("ingredientId").asLong()) {
            assertThat(i.get("outstandingQty").decimalValue()).isEqualByComparingTo(BigDecimal.ZERO);assertThat(i.get("purchased").asBoolean()).isTrue();
        }
    }
    @Test void unpricedExtraItemsCannotMakeACompleteBudgetClaim() throws Exception {
        Fixture f=fixture();JsonNode b=basket(f);
        JsonNode list=send("/api/v1/shopping-lists/"+b.get("shoppingListId")+"/items",f.token(),"{\"name\":\"Unpriced extra\",\"quantity\":1,\"unit\":\"PIECE\"}");
        assertThat(list.get("unpricedCount").asInt()).isEqualTo(1);
        assertThat(read("/api/v1/grocery-baskets/"+b.get("id"),f.token()).get("unpricedCount").asInt()).isEqualTo(1);
    }
}
