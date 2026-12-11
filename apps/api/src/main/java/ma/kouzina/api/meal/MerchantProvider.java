package ma.kouzina.api.meal;

import java.util.List;
import ma.kouzina.api.meal.MealModels.*;

/** Provider boundary: one batched, server-side snapshot; no client supplied prices or URLs.
 * A live adapter must supply verified composition/allergens, pack inventory, fees and timestamps,
 * enforce HTTPS/host allowlists and timeouts, and fail closed when its feed is unavailable. */
public interface MerchantProvider {
    Market snapshot(List<Meal> meals);
}
