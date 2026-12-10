package ma.kouzina.api.plan;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import ma.kouzina.api.recipe.Recipe;

@Entity
@Table(name = "meals")
public class Meal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "meal_plan_id", nullable = false)
    private MealPlan plan;

    @Column(name = "meal_date", nullable = false)
    private LocalDate mealDate;

    @Column(nullable = false, length = 10)
    private String slot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipe_id")
    private Recipe recipe;

    @Column(name = "meal_type", nullable = false, length = 20)
    private String mealType = "RECIPE";

    @Column(name = "dining_out_cost_centimes")
    private Long diningOutCostCentimes;

    @Column(name = "restaurant_external_id", length = 120)
    private String restaurantExternalId;

    @Column(name = "restaurant_name")
    private String restaurantName;

    @Column(name = "restaurant_cuisine", length = 120)
    private String restaurantCuisine;

    @Column(name = "restaurant_address", length = 500)
    private String restaurantAddress;

    @Column(name = "restaurant_lat")
    private Double restaurantLat;

    @Column(name = "restaurant_lon")
    private Double restaurantLon;

    @Column(name = "restaurant_url", length = 500)
    private String restaurantUrl;

    @Column(name = "restaurant_source", length = 40)
    private String restaurantSource;

    @Column(nullable = false)
    private Integer servings;

    @Column(nullable = false)
    private boolean locked;

    @Column(name = "estimated_cost_centimes", nullable = false)
    private long estimatedCostCentimes;

    @Column(nullable = false)
    private Integer position = 0;

    public Long getId() {
        return id;
    }

    public MealPlan getPlan() {
        return plan;
    }

    public void setPlan(MealPlan plan) {
        this.plan = plan;
    }

    public LocalDate getMealDate() {
        return mealDate;
    }

    public void setMealDate(LocalDate mealDate) {
        this.mealDate = mealDate;
    }

    public String getSlot() {
        return slot;
    }

    public void setSlot(String slot) {
        this.slot = slot;
    }

    public Recipe getRecipe() {
        return recipe;
    }

    public void setRecipe(Recipe recipe) {
        this.recipe = recipe;
    }

    public Integer getServings() {
        return servings;
    }

    public void setServings(Integer servings) {
        this.servings = servings;
    }

    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public long getEstimatedCostCentimes() {
        return estimatedCostCentimes;
    }

    public void setEstimatedCostCentimes(long estimatedCostCentimes) {
        this.estimatedCostCentimes = estimatedCostCentimes;
    }

    public Integer getPosition() {
        return position;
    }

    public void setPosition(Integer position) {
        this.position = position;
    }

    public String getMealType() { return mealType; }
    public void setMealType(String mealType) { this.mealType = mealType; }
    public Long getDiningOutCostCentimes() { return diningOutCostCentimes; }
    public void setDiningOutCostCentimes(Long diningOutCostCentimes) { this.diningOutCostCentimes = diningOutCostCentimes; }
    public String getRestaurantExternalId() { return restaurantExternalId; }
    public void setRestaurantExternalId(String restaurantExternalId) { this.restaurantExternalId = restaurantExternalId; }
    public String getRestaurantName() { return restaurantName; }
    public void setRestaurantName(String restaurantName) { this.restaurantName = restaurantName; }
    public String getRestaurantCuisine() { return restaurantCuisine; }
    public void setRestaurantCuisine(String restaurantCuisine) { this.restaurantCuisine = restaurantCuisine; }
    public String getRestaurantAddress() { return restaurantAddress; }
    public void setRestaurantAddress(String restaurantAddress) { this.restaurantAddress = restaurantAddress; }
    public Double getRestaurantLat() { return restaurantLat; }
    public void setRestaurantLat(Double restaurantLat) { this.restaurantLat = restaurantLat; }
    public Double getRestaurantLon() { return restaurantLon; }
    public void setRestaurantLon(Double restaurantLon) { this.restaurantLon = restaurantLon; }
    public String getRestaurantUrl() { return restaurantUrl; }
    public void setRestaurantUrl(String restaurantUrl) { this.restaurantUrl = restaurantUrl; }
    public String getRestaurantSource() { return restaurantSource; }
    public void setRestaurantSource(String restaurantSource) { this.restaurantSource = restaurantSource; }
    public boolean isDiningOut() { return "DINING_OUT".equals(mealType); }
}
