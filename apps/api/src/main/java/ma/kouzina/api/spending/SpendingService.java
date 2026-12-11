package ma.kouzina.api.spending;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import ma.kouzina.api.common.error.ApiException;
import ma.kouzina.api.common.error.ErrorCode;
import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.household.HouseholdService;
import ma.kouzina.api.plan.MealPlanRepository;
import ma.kouzina.api.shopping.ShoppingListRepository;
import ma.kouzina.api.spending.SpendingModels.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Transactional(readOnly=true)
public class SpendingService {
    private final SpendingRepository repository;
    private final HouseholdService households;
    private final ShoppingListRepository lists;
    private final MealPlanRepository plans;
    private final Clock clock;
    public SpendingService(SpendingRepository repository,HouseholdService households,ShoppingListRepository lists,MealPlanRepository plans,Clock clock) {
        this.repository=repository;this.households=households;this.lists=lists;this.plans=plans;this.clock=clock;
    }
    public LocalDate today() { return LocalDate.now(clock.withZone(ZoneId.of("Africa/Casablanca"))); }
    @Transactional public Receipt shopping(long user,long listId,long itemId,Purchase purchase) {
        var list=lists.findById(listId).orElseThrow(()->ApiException.notFound("Shopping list not found."));
        var household=households.requireMembership(list.getHouseholdId(),user);
        var item=lists.findItem(listId,itemId).orElseThrow(()->ApiException.notFound("Shopping item not found."));
        if(item.isRemoved()) throw ApiException.conflict("Restore this item before recording a purchase.");
        String key=SpendingModels.shoppingKey(listId,item.getIngredient()==null?null:item.getIngredient().getId(),itemId);
        var receipt=record(user,household.getId(),household.getCurrency(),key,"SHOPPING",item.getUnit(),
                item.isCustom()?item.getCustomName():item.getIngredient().getCode(),purchase);
        // A checkbox represents completion only; the ledger stores the actual transactions independently.
        item.setPurchased(false);
        return receipt;
    }
    @Transactional public Receipt dining(long user,long planId,long mealId,Purchase purchase) {
        var plan=plans.findById(planId).orElseThrow(()->ApiException.notFound("Plan not found."));
        households.requireMembership(plan.getHousehold().getId(),user);
        var meal=plan.getMeals().stream().filter(m->m.getId().equals(mealId)).findFirst().orElseThrow(()->ApiException.notFound("Meal not found."));
        if(!meal.isDiningOut()) throw ApiException.conflict("This meal is not dining out.");
        String key="dining:"+planId+":"+meal.getMealDate()+":"+meal.getSlot()+":"+meal.getPosition();
        return record(user,plan.getHousehold().getId(),plan.getCurrency(),key,"DINING","PIECE",
                meal.getRestaurantName()==null?"Dining out":meal.getRestaurantName(),purchase);
    }
    private Receipt record(long user,long household,String currency,String key,String kind,String unit,String description,Purchase p) {
        LocalDate today=today();
        if(p.occurredOn().isAfter(today)||p.occurredOn().isBefore(LocalDate.of(2000,1,1)))
            throw new ApiException(ErrorCode.VALIDATION_FAILED,HttpStatus.BAD_REQUEST,"Purchase date must be between 2000-01-01 and today.");
        Receipt proposed=new Receipt(UUID.randomUUID(),key,kind,Money.of(p.totalCentimes(),currency),p.quantity(),unit,p.occurredOn(),description);
        repository.insert(household,user,p,proposed);
        var stored=repository.existing(user,p.idempotencyKey()).orElseThrow(); var r=stored.receipt();
        if(stored.householdId()!=household||!r.sourceKey().equals(key)||!r.total().equals(proposed.total())
                ||r.quantity().compareTo(p.quantity())!=0||!r.occurredOn().equals(p.occurredOn()))
            throw ApiException.conflict("Idempotency key already used for a different purchase.");
        return r;
    }
    public List<Receipt> shoppingReceipts(long user,long listId) {
        var list=lists.findById(listId).orElseThrow(()->ApiException.notFound("Shopping list not found."));
        households.requireMembership(list.getHouseholdId(),user);
        return repository.forPrefix(list.getHouseholdId(),"shopping:"+listId+":");
    }
    public List<Receipt> diningReceipts(long user,long planId) {
        var plan=plans.findById(planId).orElseThrow(()->ApiException.notFound("Plan not found."));
        households.requireMembership(plan.getHousehold().getId(),user);
        return repository.forPrefix(plan.getHousehold().getId(),"dining:"+planId+":");
    }
    @Transactional public void voidReceipt(long user,UUID id) {
        var stored=repository.find(id).orElseThrow(()->ApiException.notFound("Purchase not found."));
        households.requireMembership(stored.householdId(),user);
        repository.voidReceipt(id,clock.instant());
    }
}
