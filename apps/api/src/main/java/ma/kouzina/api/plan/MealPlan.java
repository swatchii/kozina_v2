package ma.kouzina.api.plan;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import ma.kouzina.api.household.Household;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "meal_plans")
public class MealPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false)
    private Household household;

    @Column(name = "budget_id")
    private Long budgetId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Column(nullable = false, length = 10)
    private String status = "DRAFT";

    @Column(nullable = false, length = 15)
    private String source = "DETERMINISTIC";

    @Column(nullable = false)
    private long seed;

    @Column(name = "budget_centimes", nullable = false)
    private long budgetCentimes;

    @Column(nullable = false, length = 3)
    private String currency = "MAD";

    @Column(name = "reserve_percent", nullable = false, precision = 4, scale = 2)
    private BigDecimal reservePercent;

    @Column(name = "reserve_centimes", nullable = false)
    private long reserveCentimes;

    @Column(name = "estimated_total_centimes", nullable = false)
    private long estimatedTotalCentimes;

    @Column(nullable = false, length = 30)
    private String feasibility;

    /** JSON array of {code, message}; written only by PlanService. */
    @Column(nullable = false, columnDefinition = "text")
    private String warnings = "[]";

    /** Comma-separated slots in display order, e.g. "BREAKFAST,LUNCH,DINNER". */
    @Column(nullable = false, length = 60)
    private String slots;

    @Column(name = "max_cook_minutes", nullable = false)
    private Integer maxCookMinutes;

    /** Default servings per meal, reused when the plan is regenerated. */
    @Column(nullable = false)
    private Integer servings;

    @Column(name = "single_store", nullable = false)
    private boolean singleStore;

    @Column(name = "waste_centimes", nullable = false)
    private long wasteCentimes;

    @Column(name = "waste_percent", nullable = false)
    private int wastePercent;

    @Column(name = "seasonal_score", nullable = false)
    private int seasonalScore;

    /** JSON array of engine substitutions; written only by PlannerService. */
    @Column(nullable = false, columnDefinition = "text")
    private String substitutions = "[]";

    /** JSON shortfall report, null when the plan fits the budget. */
    @Column(columnDefinition = "text")
    private String shortfall;

    @Column(name = "planning_mode", nullable = false, length = 20)
    private String planningMode = "STANDARD";

    @Column(name = "store_id")
    private Long storeId;

    @OneToMany(mappedBy = "plan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("mealDate asc, position asc, id asc")
    private List<Meal> meals = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public List<String> getSlotList() {
        return Arrays.asList(slots.split(","));
    }

    public Long getId() {
        return id;
    }

    public Household getHousehold() {
        return household;
    }

    public void setHousehold(Household household) {
        this.household = household;
    }

    public Long getBudgetId() {
        return budgetId;
    }

    public void setBudgetId(Long budgetId) {
        this.budgetId = budgetId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LocalDate getStartsOn() {
        return startsOn;
    }

    public void setStartsOn(LocalDate startsOn) {
        this.startsOn = startsOn;
    }

    public LocalDate getEndsOn() {
        return endsOn;
    }

    public void setEndsOn(LocalDate endsOn) {
        this.endsOn = endsOn;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public long getSeed() {
        return seed;
    }

    public void setSeed(long seed) {
        this.seed = seed;
    }

    public long getBudgetCentimes() {
        return budgetCentimes;
    }

    public void setBudgetCentimes(long budgetCentimes) {
        this.budgetCentimes = budgetCentimes;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public BigDecimal getReservePercent() {
        return reservePercent;
    }

    public void setReservePercent(BigDecimal reservePercent) {
        this.reservePercent = reservePercent;
    }

    public long getReserveCentimes() {
        return reserveCentimes;
    }

    public void setReserveCentimes(long reserveCentimes) {
        this.reserveCentimes = reserveCentimes;
    }

    public long getEstimatedTotalCentimes() {
        return estimatedTotalCentimes;
    }

    public void setEstimatedTotalCentimes(long estimatedTotalCentimes) {
        this.estimatedTotalCentimes = estimatedTotalCentimes;
    }

    public String getFeasibility() {
        return feasibility;
    }

    public void setFeasibility(String feasibility) {
        this.feasibility = feasibility;
    }

    public String getWarnings() {
        return warnings;
    }

    public void setWarnings(String warnings) {
        this.warnings = warnings;
    }

    public String getSlots() {
        return slots;
    }

    public void setSlots(String slots) {
        this.slots = slots;
    }

    public Integer getMaxCookMinutes() {
        return maxCookMinutes;
    }

    public void setMaxCookMinutes(Integer maxCookMinutes) {
        this.maxCookMinutes = maxCookMinutes;
    }

    public Integer getServings() {
        return servings;
    }

    public void setServings(Integer servings) {
        this.servings = servings;
    }

    public boolean isSingleStore() {
        return singleStore;
    }

    public void setSingleStore(boolean singleStore) {
        this.singleStore = singleStore;
    }

    public long getWasteCentimes() {
        return wasteCentimes;
    }

    public void setWasteCentimes(long wasteCentimes) {
        this.wasteCentimes = wasteCentimes;
    }

    public int getWastePercent() {
        return wastePercent;
    }

    public void setWastePercent(int wastePercent) {
        this.wastePercent = wastePercent;
    }

    public int getSeasonalScore() {
        return seasonalScore;
    }

    public void setSeasonalScore(int seasonalScore) {
        this.seasonalScore = seasonalScore;
    }

    public String getSubstitutions() {
        return substitutions;
    }

    public void setSubstitutions(String substitutions) {
        this.substitutions = substitutions;
    }

    public String getShortfall() {
        return shortfall;
    }

    public void setShortfall(String shortfall) {
        this.shortfall = shortfall;
    }

    public String getPlanningMode() {
        return planningMode;
    }

    public void setPlanningMode(String planningMode) {
        this.planningMode = planningMode;
    }

    public Long getStoreId() {
        return storeId;
    }

    public void setStoreId(Long storeId) {
        this.storeId = storeId;
    }

    public List<Meal> getMeals() {
        return meals;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
