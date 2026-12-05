package ma.kouzina.api.budget;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import ma.kouzina.api.household.Household;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "budgets")
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "household_id", nullable = false)
    private Household household;

    @Column(name = "amount_centimes", nullable = false)
    private Long amountCentimes;

    @Column(nullable = false, length = 3)
    private String currency = "MAD";

    @Column(name = "period_type", nullable = false, length = 10)
    private String periodType = "WEEKLY";

    @Column(name = "starts_on", nullable = false)
    private java.time.LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private java.time.LocalDate endsOn;

    @Column(name = "reserve_percent", nullable = false, precision = 4, scale = 2)
    private java.math.BigDecimal reservePercent = java.math.BigDecimal.valueOf(8);
    @Column(nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public Household getHousehold() {
        return household;
    }

    public void setHousehold(Household household) {
        this.household = household;
    }

    public Long getHouseholdId() {
        return household.getId();
    }

    public Long getAmountCentimes() {
        return amountCentimes;
    }

    public void setAmountCentimes(Long amountCentimes) {
        this.amountCentimes = amountCentimes;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getPeriodType() {
        return periodType;
    }

    public void setPeriodType(String periodType) {
        this.periodType = periodType;
    }

    public java.time.LocalDate getStartsOn() {
        return startsOn;
    }

    public void setStartsOn(java.time.LocalDate startsOn) {
        this.startsOn = startsOn;
    }

    public java.time.LocalDate getEndsOn() {
        return endsOn;
    }

    public void setEndsOn(java.time.LocalDate endsOn) {
        this.endsOn = endsOn;
    }

    public java.math.BigDecimal getReservePercent() {
        return reservePercent;
    }

    public void setReservePercent(java.math.BigDecimal reservePercent) {
        this.reservePercent = reservePercent;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
