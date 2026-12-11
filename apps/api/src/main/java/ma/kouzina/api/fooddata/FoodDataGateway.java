package ma.kouzina.api.fooddata;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import ma.kouzina.api.fooddata.FoodDataModels.Provider;
import ma.kouzina.api.fooddata.FoodDataModels.Status;

/** Read-only boundary: no household, receipt, auth token or user identity is sent to these providers. */
public interface FoodDataGateway {
    JsonNode get(Provider provider, String path);
    String environment();

    final class Failure extends RuntimeException {
        final Status status;
        final Duration retryAfter;
        public Failure(Status status, Duration retryAfter) {
            super("Food data provider unavailable");
            this.status = status;
            this.retryAfter = retryAfter;
        }
    }
}
