package ma.kouzina.api.shopping;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "shopping_lists")
public class ShoppingList {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meal_plan_id", nullable = false)
    private Long mealPlanId;

    @Column(name = "household_id", nullable = false)
    private Long householdId;

    @Column(nullable = false, length = 12)
    private String status = "DRAFT";

    @Column(name = "estimated_total_centimes", nullable = false)
    private long estimatedTotalCentimes;

    @Column(name = "actual_total_centimes")
    private Long actualTotalCentimes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Long getId() {
        return id;
    }

    public Long getMealPlanId() {
        return mealPlanId;
    }

    public void setMealPlanId(Long mealPlanId) {
        this.mealPlanId = mealPlanId;
    }

    public Long getHouseholdId() {
        return householdId;
    }

    public void setHouseholdId(Long householdId) {
        this.householdId = householdId;
    }

    public String getStatus() {
        return status;
    }

    public long getEstimatedTotalCentimes() {
        return estimatedTotalCentimes;
    }

    public void setEstimatedTotalCentimes(long estimatedTotalCentimes) {
        this.estimatedTotalCentimes = estimatedTotalCentimes;
    }

    public Long getActualTotalCentimes() {
        return actualTotalCentimes;
    }
}
