package ma.kouzina.api.meal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import ma.kouzina.api.meal.MealModels.*;
import ma.kouzina.api.optimization.EngineModels.ProteinGroup;

/** Exact enumeration for ONE meal from a finite provider snapshot (not a weekly global solver).
 * Feasibility is independent of the objective; no soft preference can relax a hard constraint. */
public final class MealDecisionEngine {
    private static final Comparator<Option> RANK = Comparator.comparingDouble(Option::objective)
            .thenComparingLong(Option::totalCentimes).thenComparing(Option::key);
    public Result solve(Criteria c, List<Meal> meals, Market market, Map<String,BigDecimal> pantry) {
        List<Recommendation> result = new ArrayList<>();
        Map<String,Integer> rejected = new TreeMap<>();
        int evaluated = 0; long minimum = Long.MAX_VALUE;
        for (Meal meal : meals) {
            if (!eligible(meal,c)) { reject(rejected,"REQUIREMENTS"); continue; }
            List<Option> candidates = new ArrayList<>();
            List<Grocer> pickup = market.grocers();
            if (meal.cookMinutes() <= c.maxCookMinutes()) {
                // Complete basket at one store, pack rounding after pantry deduction.
                for (Grocer g : pickup) addBasket(c,meal,g,false,market.sandbox(),pantry,candidates,rejected);
                for (Grocer g : market.grocers()) addBasket(c,meal,g,true,market.sandbox(),pantry,candidates,rejected);
            } else reject(rejected,"COOK_TIME");
            for (Menu m : market.menus()) {
                if (!eligible(m.meal(),c) || m.stock()<c.servings()) continue;
                int similarity = similarity(meal,m.meal());
                if (similarity < 50) continue;
                Merchant merchant=m.merchant(); double distance=distanceKm(c.latitude(),c.longitude(),merchant.latitude(),merchant.longitude());
                if(distance>c.maxDistanceKm()) { reject(rejected,"DISTANCE"); continue; }
                candidates.add(option(c,"prepared:"+m.id(),Mode.PREPARED,m.meal().name(),merchant,
                        Math.multiplyExact(m.pricePerServingCentimes(),c.servings()),0,merchant.deliveryMinutes(),distance,similarity,market.sandbox(),List.of()));
            }
            evaluated += candidates.size();
            List<Option> feasible = new ArrayList<>();
            long cookCost=candidates.stream().filter(o->o.mode()==Mode.COOK).mapToLong(Option::totalCentimes).min().orElse(-1);
            for (Option o : candidates) {
                if(o.readyMinutes()>c.maxReadyMinutes()) { reject(rejected,"READY_TIME"); continue; }
                minimum=Math.min(minimum,o.totalCentimes());
                if(o.totalCentimes()>c.budgetCentimes()) { reject(rejected,"BUDGET"); continue; }
                feasible.add(copy(o,false,cookCost<0?null:o.totalCentimes()-cookCost));
            }
            List<Option> ranked=feasible.stream().map(o->copy(o,feasible.stream().noneMatch(p->dominates(p,o)),o.differenceFromCookCentimes()))
                    .sorted(RANK).toList();
            // Preserve the best score, nearest restaurant and closest recipe match before display truncation.
            List<Option> prepared=ranked.stream().filter(o->o.mode()==Mode.PREPARED).toList();
            Set<String> selectedRestaurants=new HashSet<>();
            if(!prepared.isEmpty()) {
                selectedRestaurants.add(prepared.getFirst().key());
                prepared.stream().min(Comparator.comparingDouble(Option::distanceKm).thenComparing(RANK))
                        .ifPresent(o->selectedRestaurants.add(o.key()));
                prepared.stream().min(Comparator.comparingInt(Option::similarityPercent).reversed().thenComparing(RANK))
                        .ifPresent(o->selectedRestaurants.add(o.key()));
            }
            Set<Mode> seen = new HashSet<>(); List<Option> display = new ArrayList<>();
            for(Option o:ranked) if(o.mode()==Mode.PREPARED ? selectedRestaurants.contains(o.key()) : seen.add(o.mode())) display.add(o);
            if(!display.isEmpty()) result.add(new Recommendation(meal.id(),meal.name(),meal.vegetableGrams(),meal.proteinGroup(),
                    meal.dietaryTags(),meal.allergens(),meal.ingredients(),List.copyOf(display)));
        }
        result.sort(Comparator.comparingDouble((Recommendation r)->r.options().getFirst().objective()).thenComparingLong(Recommendation::recipeId));
        return new Result(market.sandbox(),market.source(),"EXACT_FINITE_SINGLE_MEAL_V1",evaluated,Map.copyOf(rejected),
                minimum==Long.MAX_VALUE?0:minimum,List.copyOf(result));
    }
    private void addBasket(Criteria c, Meal meal, Grocer g, boolean delivery, boolean sandbox,
            Map<String,BigDecimal> pantry,List<Option> result,Map<String,Integer> rejected) {
        Merchant m=g.merchant(); double distance=distanceKm(c.latitude(),c.longitude(),m.latitude(),m.longitude());
        if(distance>c.maxDistanceKm()) { reject(rejected,"DISTANCE"); return; }
        List<BasketLine> lines=new ArrayList<>(); long subtotal=0;
        for(Ingredient i:meal.ingredients()) {
            BigDecimal required=i.quantity().multiply(BigDecimal.valueOf(c.servings()));
            BigDecimal owned=pantry.getOrDefault(i.code(),BigDecimal.ZERO).min(required);
            BigDecimal missing=required.subtract(owned).max(BigDecimal.ZERO);
            Pack p=g.packs().get(i.code());
            if(missing.signum()>0 && (p==null || p.size().signum()<=0)) { reject(rejected,"MISSING_PRICE"); return; }
            long count=missing.signum()==0?0:missing.divide(p.size(),0,RoundingMode.CEILING).longValueExact();
            if(p!=null && count>p.stock()) { reject(rejected,"STOCK"); return; }
            long cost=p==null?0:Math.multiplyExact(count,p.priceCentimes()); subtotal=Math.addExact(subtotal,cost);
            lines.add(new BasketLine(i.code(),i.unit(),required,owned,p==null?BigDecimal.ZERO:p.size(),count,cost));
        }
        if(delivery && lines.stream().noneMatch(l->l.packs()>0)) return;
        // COOK assumes groceries already accessible; travel is excluded and explicitly stated in UI.
        result.add(option(c,(delivery?"ingredients:":"cook:")+m.id(),delivery?Mode.INGREDIENTS:Mode.COOK,meal.name(),m,
                subtotal,meal.cookMinutes(),delivery?m.deliveryMinutes():0,distance,100,sandbox,List.copyOf(lines)));
    }
    private Option option(Criteria c,String key,Mode mode,String meal,Merchant merchant,long subtotal,int cook,int delivery,
            double distance,int similarity,boolean sandbox,List<BasketLine> lines) {
        long deliveryCost=mode==Mode.COOK?0:merchant.deliveryCentimes(), service=mode==Mode.COOK?0:merchant.serviceCentimes();
        long total=Math.addExact(subtotal,Math.addExact(deliveryCost,service)); int ready=cook+delivery;
        double[] w=switch(c.priority()) { case COST->new double[]{.75,.10,.10,.05}; case TIME->new double[]{.10,.75,.10,.05};
            case NEAREST->new double[]{.20,.15,.20,.45}; default->new double[]{.40,.30,.25,.05}; };
        double objective=w[0]*total/c.budgetCentimes()+w[1]*ready/c.maxReadyMinutes()+w[2]*(1-similarity/100.0)+w[3]*distance/c.maxDistanceKm();
        return new Option(key,mode,meal,merchant.id(),merchant.name(),subtotal,deliveryCost,service,total,cook,delivery,ready,
                Math.round(distance*100.0)/100.0,similarity,objective,false,0L,sandbox,lines);
    }
    static boolean eligible(Meal m,Criteria c) {
        return m.dietaryTags().containsAll(c.dietaryTags()) && Collections.disjoint(m.allergens(),c.excludedAllergens())
                && m.ingredients().stream().noneMatch(i->c.excludedIngredients().contains(i.code()))
                && m.vegetableGrams()>=c.minVegetableGrams() && (c.proteinGroup()==null||c.proteinGroup()==m.proteinGroup());
    }
    static int similarity(Meal a,Meal b) {
        if(a.id()==b.id()) return 100;
        Set<String> x=new HashSet<>(), y=new HashSet<>(); a.ingredients().forEach(i->x.add(i.code())); b.ingredients().forEach(i->y.add(i.code()));
        Set<String> union=new HashSet<>(x);union.addAll(y);x.retainAll(y);
        double jaccard=union.isEmpty()?0:(double)x.size()/union.size();
        return (int)Math.round(100*(.65*jaccard+.20*(a.proteinGroup()!=ProteinGroup.NONE
                && a.proteinGroup()==b.proteinGroup()?1:0)+.15*(a.cuisine().equals(b.cuisine())?1:0)));
    }
    static double distanceKm(double a,double b,double x,double y) {
        double lat=Math.toRadians(x-a),lon=Math.toRadians(y-b);
        double h=Math.pow(Math.sin(lat/2),2)+Math.cos(Math.toRadians(a))*Math.cos(Math.toRadians(x))*Math.pow(Math.sin(lon/2),2);
        return 6371*2*Math.asin(Math.sqrt(Math.min(1,h)));
    }
    private static boolean dominates(Option a,Option b) {
        return a.totalCentimes()<=b.totalCentimes() && a.readyMinutes()<=b.readyMinutes() && a.similarityPercent()>=b.similarityPercent()
                && a.distanceKm()<=b.distanceKm() && (a.totalCentimes()<b.totalCentimes()||a.readyMinutes()<b.readyMinutes()
                ||a.similarityPercent()>b.similarityPercent()||a.distanceKm()<b.distanceKm());
    }
    private static Option copy(Option o,boolean pareto,Long delta) {
        return new Option(o.key(),o.mode(),o.mealName(),o.merchantId(),o.merchantName(),o.subtotalCentimes(),o.deliveryCentimes(),o.serviceCentimes(),
                o.totalCentimes(),o.cookMinutes(),o.deliveryMinutes(),o.readyMinutes(),o.distanceKm(),o.similarityPercent(),o.objective(),pareto,delta,o.sandbox(),o.basket());
    }
    private static void reject(Map<String,Integer> rejected,String code) { rejected.merge(code,1,Integer::sum); }
}
