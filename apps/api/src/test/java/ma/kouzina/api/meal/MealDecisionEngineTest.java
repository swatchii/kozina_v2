package ma.kouzina.api.meal;

import java.math.BigDecimal;
import java.util.*;
import ma.kouzina.api.meal.MealModels.*;
import ma.kouzina.api.optimization.EngineModels.ProteinGroup;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class MealDecisionEngineTest {
    private final MealDecisionEngine engine=new MealDecisionEngine();
    private final Meal lentils=new Meal(1,"lentils","Lentils","MOROCCAN",35,Set.of("VEGAN"),Set.of(),ProteinGroup.LEGUME,100,
            List.of(new Ingredient(1,"lentil","G",new BigDecimal("120"))));
    private final Merchant shop=new Merchant("g","Demo grocer",33.59,-7.62,20,500,100);
    private Market market(long packPrice) {
        return new Market(true,"test",List.of(new Grocer(shop,Map.of("lentil",new Pack("lentil",new BigDecimal("100"),packPrice,100)))),
                List.of(new Menu("m",new Merchant("r","Demo restaurant",33.591,-7.621,15,500,100),lentils,1800,10)));
    }
    private Criteria criteria(long budget,int cook,int ready,Priority priority) {
        return new Criteria(budget,2,cook,ready,10,33.59,-7.62,priority,Set.of("VEGAN"),Set.of(),Set.of(),80,ProteinGroup.LEGUME,null,false,null);
    }
    @Test void packRoundingPantryAndAllFeesAreIncluded() {
        Result r=engine.solve(criteria(5000,60,120,Priority.COST),List.of(lentils),market(200),Map.of("lentil",new BigDecimal("100")));
        var options=r.recommendations().getFirst().options();
        var cook=options.stream().filter(o->o.mode()==Mode.COOK).findFirst().orElseThrow();
        var delivery=options.stream().filter(o->o.mode()==Mode.INGREDIENTS).findFirst().orElseThrow();
        assertThat(cook.totalCentimes()).isEqualTo(400);assertThat(cook.basket().getFirst().packs()).isEqualTo(2);
        assertThat(delivery.totalCentimes()).isEqualTo(1000);assertThat(delivery.readyMinutes()).isEqualTo(55);
        assertThat(delivery.differenceFromCookCentimes()).isEqualTo(600);
    }
    @Test void budgetIsHardAndExplainsMinimumFeasibleBudget() {
        Result r=engine.solve(criteria(1,60,120,Priority.TIME),List.of(lentils),market(200),Map.of());
        assertThat(r.recommendations()).isEmpty();assertThat(r.minimumBudgetCentimes()).isEqualTo(600);
        assertThat(r.rejected()).containsKey("BUDGET");
    }
    @Test void timePriorityCanChooseDeliveryAndCookingLimitDoesNotBlockPreparedFood() {
        var r=engine.solve(criteria(5000,0,20,Priority.TIME),List.of(lentils),market(200),Map.of());
        assertThat(r.recommendations().getFirst().options()).allMatch(o->o.mode()==Mode.PREPARED && o.cookMinutes()==0);
    }
    @Test void restrictionsCannotBeOverriddenByPriceOrSimilarity() {
        Meal unsafe=new Meal(2,"unsafe","Unsafe","MOROCCAN",1,Set.of("VEGAN"),Set.of("GLUTEN"),ProteinGroup.LEGUME,100,lentils.ingredients());
        var c=new Criteria(5000,2,60,120,10,33.59,-7.62,Priority.COST,Set.of("VEGAN"),Set.of("GLUTEN"),Set.of(),80,null,null,false,null);
        var badMarket=new Market(true,"test",List.of(),List.of(new Menu("unsafe",shop,unsafe,1,100)));
        assertThat(engine.solve(c,List.of(lentils,unsafe),badMarket,Map.of()).recommendations()).isEmpty();
        var excluded=new Criteria(5000,2,60,120,10,33.59,-7.62,Priority.COST,Set.of(),Set.of(),Set.of("lentil"),0,null,null,false,null);
        assertThat(engine.solve(excluded,List.of(lentils),market(200),Map.of()).recommendations()).isEmpty();
    }
    @Test void incompletePricesAndInsufficientStockFailClosed() {
        var incomplete=new Market(true,"test",List.of(new Grocer(shop,Map.of())),List.of());
        assertThat(engine.solve(criteria(5000,60,120,Priority.COST),List.of(lentils),incomplete,Map.of()).recommendations()).isEmpty();
        var noStock=new Market(true,"test",List.of(new Grocer(shop,Map.of("lentil",new Pack("lentil",BigDecimal.ONE,1,1)))),List.of());
        assertThat(engine.solve(criteria(5000,60,120,Priority.COST),List.of(lentils),noStock,Map.of()).recommendations()).isEmpty();
    }
    @Test void unavailableProviderNeverFallsBackToFakePrices() {
        var r=engine.solve(criteria(5000,60,120,Priority.COST),List.of(lentils),new Market(false,"unavailable",List.of(),List.of()),Map.of());
        assertThat(r.sandbox()).isFalse();assertThat(r.recommendations()).isEmpty();
    }
    @Test void haversineUsesKilometresAndDistanceIsHard() {
        assertThat(MealDecisionEngine.distanceKm(33.59,-7.62,33.60,-7.62)).isBetween(1.10,1.12);
        var remote=new Market(true,"test",List.of(),List.of(new Menu("far",new Merchant("far","Far",34.5,-7.62,1,0,0),lentils,1,100)));
        assertThat(engine.solve(criteria(5000,60,120,Priority.COST),List.of(lentils),remote,Map.of()).recommendations()).isEmpty();
    }
    @Test void rankingIsDeterministicAndMarksDominatedChoices() {
        var a=engine.solve(criteria(5000,60,120,Priority.COST),List.of(lentils),market(200),Map.of());
        var b=engine.solve(criteria(5000,60,120,Priority.COST),List.of(lentils),market(200),Map.of());
        assertThat(a).isEqualTo(b);assertThat(a.recommendations().getFirst().options().getFirst().mode()).isEqualTo(Mode.COOK);
        assertThat(a.recommendations().getFirst().options()).anyMatch(o->!o.paretoEfficient());
    }
    @Test void keepsNearestRestaurantEvenWhenItIsNotAmongThreeBestScores() {
        List<Menu> menus=new ArrayList<>();
        for(int n=1;n<=4;n++) menus.add(new Menu("menu"+n,
                new Merchant("r"+n,"Demo "+n,33.59+.05/n,-7.62,15,0,0),lentils,n==4?15000:100*n,100));
        var result=engine.solve(criteria(50000,60,120,Priority.COST),List.of(lentils),new Market(true,"test",List.of(),menus),Map.of());
        assertThat(result.recommendations().getFirst().options()).extracting(Option::key).contains("prepared:menu4");
    }
    @Test void unrelatedDishesWithUnknownProteinDoNotBecomeRestaurantMatches() {
        Meal a=new Meal(10,"a","Pasta","MOROCCAN",20,Set.of(),Set.of(),ProteinGroup.NONE,0,
                List.of(new Ingredient(3,"pasta","G",BigDecimal.TEN)));
        Meal b=new Meal(11,"b","Fruit","MOROCCAN",20,Set.of(),Set.of(),ProteinGroup.NONE,0,
                List.of(new Ingredient(4,"apple","G",BigDecimal.TEN)));
        assertThat(MealDecisionEngine.similarity(a,b)).isEqualTo(15);
        var market=new Market(true,"test",List.of(),List.of(new Menu("fruit",shop,b,1,100)));
        var c=new Criteria(5000,2,60,120,10,33.59,-7.62,Priority.COST,Set.of(),Set.of(),Set.of(),0,null,null,false,null);
        assertThat(engine.solve(c,List.of(a),market,Map.of()).recommendations()).isEmpty();
    }
}
