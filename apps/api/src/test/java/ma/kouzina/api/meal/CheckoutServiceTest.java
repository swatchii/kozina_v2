package ma.kouzina.api.meal;

import java.time.*;
import java.util.*;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.meal.MealModels.*;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;

class CheckoutServiceTest {
    private final MealDecisionService decisions=mock(MealDecisionService.class);
    private final CheckoutRepository repository=mock(CheckoutRepository.class);
    private final PaymentGateway gateway=mock(PaymentGateway.class);
    private final Clock clock=Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"),ZoneOffset.UTC);
    private final CheckoutService service=new CheckoutService(decisions,repository,gateway,clock);
    private final UUID id=UUID.randomUUID();
    private final PayRequest request=new PayRequest(id,UUID.randomUUID(),PaymentOutcome.APPROVE,"CENTRE");
    private Quote quote(boolean sandbox,long total) {
        Option o=new Option("ingredients:g",Mode.INGREDIENTS,"Soup","g","Demo",total,0,0,total,10,20,30,1,100,.1,true,0L,sandbox,List.of());
        return new Quote(id,clock.instant().plusSeconds(300),null,"Soup",o);
    }
    @Test void changedPriceOrStockCannotBePaidFromOldQuote() {
        Quote q=quote(true,1000);
        when(repository.quote(id,1)).thenReturn(Optional.of(new CheckoutRepository.StoredQuote(1,q.expiresAt(),q)));
        when(decisions.selection(eq(1L),any())).thenReturn(quote(true,1100));
        assertThatThrownBy(()->service.pay(1,request)).isInstanceOf(ApiException.class).hasMessageContaining("Offer changed");
        verifyNoInteractions(gateway);
    }
    @Test void unavailableOfferFailsBeforePayment() {
        Quote q=quote(true,1000);
        when(repository.quote(id,1)).thenReturn(Optional.of(new CheckoutRepository.StoredQuote(1,q.expiresAt(),q)));
        when(decisions.selection(eq(1L),any())).thenThrow(ApiException.conflict("Offer unavailable"));
        assertThatThrownBy(()->service.pay(1,request)).isInstanceOf(ApiException.class);
        verifyNoInteractions(gateway);
    }
    @Test void liveQuoteCannotReachSandboxGateway() {
        Quote q=quote(false,1000);
        when(repository.quote(id,1)).thenReturn(Optional.of(new CheckoutRepository.StoredQuote(1,q.expiresAt(),q)));
        assertThatThrownBy(()->service.pay(1,request)).isInstanceOf(ApiException.class).hasMessageContaining("Live payments");
        verifyNoInteractions(gateway);
    }
    @Test void idempotentReplayDoesNotCallPaymentAgainEvenAfterExpiry() {
        Quote q=quote(true,1000);
        Order order=new Order(UUID.randomUUID(),id,"SANDBOX_PAID",1000,"MAD","sandbox-test","CENTRE",clock.instant(),true,"Soup",q.option());
        when(repository.replay(1,request.idempotencyKey())).thenReturn(Optional.of(new CheckoutRepository.StoredOrder(order,id+":APPROVE:CENTRE")));
        assertThat(service.pay(1,request)).isEqualTo(order); verifyNoInteractions(gateway,decisions);
    }
}
