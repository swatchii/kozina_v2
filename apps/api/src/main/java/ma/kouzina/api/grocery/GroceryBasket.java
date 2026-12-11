package ma.kouzina.api.grocery;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "grocery_baskets")
public class GroceryBasket {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id", nullable = false)
    private Long userId;
    @Column(name="meal_plan_id")
    private Long mealPlanId;
    public Long getMealPlanId() { return mealPlanId; }
    public void setMealPlanId(Long id) { mealPlanId=id; }
    @Column(length = 120)
    private String name;
    @Column(name = "budget_centimes", nullable = false)
    private long budgetCentimes;
    @Column(nullable = false, length = 3)
    private String currency = "MAD";
    @Column(name = "estimated_total_centimes", nullable = false)
    private long estimatedTotalCentimes;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
    @OneToMany(mappedBy = "basket", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC, id ASC")
    private List<GroceryBasketItem> items = new ArrayList<>();

    @PrePersist void prePersist() { var now = OffsetDateTime.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void preUpdate() { updatedAt = OffsetDateTime.now(); }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public long getBudgetCentimes() { return budgetCentimes; }
    public void setBudgetCentimes(long budgetCentimes) { this.budgetCentimes = budgetCentimes; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public long getEstimatedTotalCentimes() { return estimatedTotalCentimes; }
    public void setEstimatedTotalCentimes(long estimatedTotalCentimes) { this.estimatedTotalCentimes = estimatedTotalCentimes; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public List<GroceryBasketItem> getItems() { return items; }
}
