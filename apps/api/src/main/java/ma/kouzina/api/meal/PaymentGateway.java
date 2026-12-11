package ma.kouzina.api.meal;

import java.util.UUID;
import ma.kouzina.api.meal.MealModels.PaymentOutcome;

/** Production adapters use PSP hosted/tokenized fields and verified signed callbacks.
 * Never accept PAN/CVV or a client assertion of successful live payment. */
public interface PaymentGateway {
    record Receipt(boolean approved,String reference) { }
    Receipt charge(UUID orderId,long centimes,String currency,PaymentOutcome testOutcome);
}
