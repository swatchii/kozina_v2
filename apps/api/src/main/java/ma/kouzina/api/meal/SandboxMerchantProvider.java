package ma.kouzina.api.meal;

import java.math.BigDecimal;
import java.util.*;
import ma.kouzina.api.meal.MealModels.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Deliberately synthetic fixtures. Never imported into approved catalog prices. */
@Component
@ConditionalOnProperty(name="app.marketplace.mode", havingValue="sandbox")
public class SandboxMerchantProvider implements MerchantProvider {
    private static final Set<String> MENU = Set.of("bissara", "harira", "omelette-tomates",
            "tajine-poulet-legumes", "couscous-legumes", "lentilles-marocaine", "salade-marocaine-oeufs", "tajine-sardines",
            "pates-tomate", "soupe-legumes", "tortilla-pommes-de-terre");
    @Override public Market snapshot(List<Meal> meals) {
        List<Grocer> grocers = new ArrayList<>();
        for (int n=0; n<2; n++) {
            Merchant merchant = n==0 ? new Merchant("demo-grocery-centre", "Demo · Épicerie Centre",33.5900,-7.6200,25,1000,200)
                    : new Merchant("demo-grocery-maarif", "Demo · Marché Maârif",33.5800,-7.6400,35,700,150);
            Map<String,Pack> packs = new TreeMap<>();
            for (Meal meal : meals) for (Ingredient i : meal.ingredients()) {
                BigDecimal size = switch(i.unit()) { case "G", "ML" -> BigDecimal.valueOf(100); default -> BigDecimal.ONE; };
                // Fixture amounts only, deliberately unrelated to actual Casablanca prices.
                long cents = switch(i.code()) {
                    case "beef", "lamb", "salmon", "shrimp" -> 1400;
                    case "chicken_breast", "sardines", "tuna" -> 700;
                    case "olive_oil" -> 1000;
                    default -> 100 + Math.floorMod(i.code().hashCode(), 250);
                };
                packs.put(i.code(), new Pack(i.code(),size,cents + n*25,500));
            }
            grocers.add(new Grocer(merchant,Map.copyOf(packs)));
        }
        List<Menu> menus = new ArrayList<>();
        for (Meal meal : meals) if (MENU.contains(meal.slug())) {
            menus.add(new Menu("demo-centre-"+meal.id(),new Merchant("demo-table-centre","Demo · Table Centre",33.5880,-7.6140,30,1200,200),
                    meal,1800+Math.floorMod(meal.slug().hashCode(),1600),30));
            menus.add(new Menu("demo-anfa-"+meal.id(),new Merchant("demo-table-anfa","Demo · Table Anfa",33.5990,-7.6500,40,800,200),
                    meal,2100+Math.floorMod(meal.slug().hashCode(),1400),30));
        }
        return new Market(true,"CASABLANCA_SYNTHETIC_FIXTURES_V1",List.copyOf(grocers),List.copyOf(menus));
    }
}
