package ma.kouzina.api.meal;

import java.util.List;
import ma.kouzina.api.meal.MealModels.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UnavailableMerchantProvider {
    @Bean @ConditionalOnMissingBean(MerchantProvider.class)
    MerchantProvider unavailableMerchants() {
        return meals -> new Market(false,"NO_LIVE_PROVIDER_CONFIGURED",List.of(),List.of());
    }
}
