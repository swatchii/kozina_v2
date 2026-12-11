package ma.kouzina.api.meal;

import java.util.UUID;
import ma.kouzina.api.meal.MealModels.PaymentOutcome;
import org.springframework.stereotype.Component;

/** Local simulator only. No network calls, card data, money movement or merchant dispatch. */
@Component
public class SandboxPaymentGateway implements PaymentGateway {
    @Override public Receipt charge(UUID orderId,long centimes,String currency,PaymentOutcome outcome) {
        if(centimes<0 || !"MAD".equals(currency)) throw new IllegalArgumentException("Invalid payment amount/currency");
        return new Receipt(outcome==PaymentOutcome.APPROVE,"sandbox-"+orderId);
    }
}
