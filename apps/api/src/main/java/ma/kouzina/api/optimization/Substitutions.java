package ma.kouzina.api.optimization;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Curated, conservative ingredient substitution graph (docs/BUDGET-ENGINE.md step 4).
 *
 * <p>Every rule swaps one ingredient for another with the same base unit, one for one. Rules are only ever used
 * when a plan is still over budget, they must strictly lower the basket cost, and every accepted swap is returned in
 * {@link EngineModels.PlanResult#substitutions()} so the user sees it. Nothing here is a price.</p>
 */
public final class Substitutions {

    public record Rule(String fromCode, String toCode, boolean plantBased) {
    }

    private static final List<Rule> RULES = List.of(
            // Proteins: animal-to-animal and animal-to-plant.
            new Rule("chicken_breast", "sardines", false),
            new Rule("chicken_breast", "tofu", true),
            new Rule("chicken_liver", "chicken_breast", false),
            new Rule("beef", "sardines", false),
            new Rule("beef", "lentil", true),
            new Rule("lamb", "chicken_breast", false),
            new Rule("salmon", "sardines", false),
            new Rule("shrimp", "sardines", false),
            new Rule("tuna", "sardines", false),
            new Rule("sardines", "lentil", true),
            new Rule("sardines", "chickpea", true),
            // Plant proteins and pulses.
            new Rule("lentil", "chickpea", true),
            new Rule("chickpea", "broad_bean", true),
            // Grains.
            new Rule("rice", "couscous", true),
            new Rule("rice", "pasta", true),
            new Rule("couscous", "pasta", true),
            new Rule("semolina", "flour", true),
            // Vegetables.
            new Rule("tomato", "canned_tomato", true),
            new Rule("zucchini", "eggplant", true),
            new Rule("zucchini", "carrot", true),
            new Rule("eggplant", "zucchini", true),
            new Rule("carrot", "turnip", true),
            new Rule("turnip", "carrot", true),
            new Rule("cauliflower", "cabbage", true),
            new Rule("cabbage", "cauliflower", true));

    private static final Map<String, Set<String>> GLUTEN = Map.of(
            "GLUTEN_FREE", Set.of("bread", "flour", "semolina", "couscous", "pasta"));

    private static final Set<String> DAIRY = Set.of("milk", "yogurt", "cheese", "butter");

    private static final Set<String> HIGH_CARB = Set.of("bread", "flour", "semolina", "couscous", "pasta", "rice",
            "sugar", "potato", "dates");

    private Substitutions() {
    }

    public static List<Rule> forCode(String fromCode) {
        return RULES.stream().filter(rule -> rule.fromCode().equals(fromCode)).toList();
    }

    /**
     * Diet check for a substitute. Allergens are handled by the caller through the user's excluded ingredient ids;
     * here we only enforce the dietary preferences that a code alone can settle.
     */
    public static boolean dietAllowed(Set<String> requiredTags, Rule rule) {
        if (requiredTags == null) {
            return true;
        }
        if (requiresPlant(requiredTags) && !rule.plantBased()) {
            return false;
        }
        for (Map.Entry<String, Set<String>> entry : GLUTEN.entrySet()) {
            if (requiredTags.contains(entry.getKey()) && entry.getValue().contains(rule.toCode())) {
                return false;
            }
        }
        if (requiredTags.contains("LACTOSE_FREE") && DAIRY.contains(rule.toCode())) {
            return false;
        }
        return !requiredTags.contains("LOW_CARB") || !HIGH_CARB.contains(rule.toCode());
    }

    private static boolean requiresPlant(Set<String> tags) {
        return tags.contains("VEGETARIAN") || tags.contains("VEGAN");
    }
}
