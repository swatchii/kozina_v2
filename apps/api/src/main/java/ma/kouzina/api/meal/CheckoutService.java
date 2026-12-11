package ma.kouzina.api.meal;

import java.time.Clock;
import java.util.*;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.meal.MealModels.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutService {
    private final MealDecisionService decisions;
    private final CheckoutRepository repository;
    private final PaymentGateway gateway;
    private final Clock clock;
    public CheckoutService(MealDecisionService decisions,CheckoutRepository repository,PaymentGateway gateway,Clock clock) {
        this.decisions=decisions;this.repository=repository;this.gateway=gateway;this.clock=clock;
    }
    @Transactional public Quote quote(long user,QuoteRequest request) {
        repository.lockUser(user);
        if(repository.activeQuotes(user,clock.instant())>=20) throw ApiException.conflict("Too many active quotes. Wait five minutes.");
        Quote quote=decisions.selection(user,request);
        if(!quote.option().sandbox()) throw ApiException.conflict("Live checkout is not configured.");
        repository.saveQuote(user,request.recipeId(),quote);return quote;
    }
    @Transactional public Order pay(long user,PayRequest request) {
        // Serializes concurrent retries for this user; DB uniqueness also guarantees one order per quote.
        repository.lockUser(user);
        String fingerprint=request.quoteId()+":"+request.outcome()+":"+request.deliveryArea();
        var previous=repository.replay(user,request.idempotencyKey());
        if(previous.isPresent()) {
            if(!previous.get().fingerprint().equals(fingerprint)) throw ApiException.conflict("Idempotency key already used for another request.");
            return previous.get().order();
        }
        var stored=repository.quote(request.quoteId(),user).orElseThrow(()->ApiException.notFound("Quote not found."));
        Quote q=stored.quote();
        if(!stored.expiresAt().isAfter(clock.instant())) throw ApiException.conflict("Quote expired. Refresh the comparison.");
        if(repository.consumed(q.id())) throw ApiException.conflict("Quote has already been checked out.");
        if(!q.option().sandbox()) throw ApiException.conflict("Live payments are not configured.");
        Quote fresh=decisions.selection(user,new QuoteRequest(q.criteria(),stored.recipeId(),q.option().key()));
        if(!fresh.option().equals(q.option())) throw ApiException.conflict("Offer changed. Request a new quote.");
        UUID id=UUID.randomUUID();
        var payment=gateway.charge(id,q.option().totalCentimes(),"MAD",request.outcome());
        Order order=new Order(id,q.id(),payment.approved()?"SANDBOX_PAID":"SANDBOX_DECLINED",q.option().totalCentimes(),"MAD",
                payment.reference(),request.deliveryArea(),clock.instant(),true,q.recipeName(),q.option());
        repository.saveOrder(user,request,order,fingerprint);return order;
    }
    @Transactional(readOnly=true) public List<Order> recent(long user) { return repository.recent(user); }
}
