package ma.kouzina.api.user;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Array;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "user_preferences")
public class UserPreference {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "default_locale", nullable = false, length = 5)
    private String defaultLocale = "fr";

    @Column(name = "max_cook_minutes", nullable = false)
    private short maxCookMinutes = 45;

    @Column(name = "meals_per_day", nullable = false)
    private short mealsPerDay = 3;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Array(length = 16)
    @Column(nullable = false, columnDefinition = "text[]")
    private String[] equipment = new String[0];

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Array(length = 16)
    @Column(name = "preferred_cuisines", nullable = false, columnDefinition = "text[]")
    private String[] preferredCuisines = new String[0];

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "user_dietary_preferences", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "tag", nullable = false, length = 30)
    private Set<String> dietaryPreferences = new LinkedHashSet<>();

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getUserId() {
        return userId;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getDefaultLocale() {
        return defaultLocale;
    }

    public void setDefaultLocale(String defaultLocale) {
        this.defaultLocale = defaultLocale;
    }

    public short getMaxCookMinutes() {
        return maxCookMinutes;
    }

    public void setMaxCookMinutes(short maxCookMinutes) {
        this.maxCookMinutes = maxCookMinutes;
    }

    public short getMealsPerDay() {
        return mealsPerDay;
    }

    public void setMealsPerDay(short mealsPerDay) {
        this.mealsPerDay = mealsPerDay;
    }

    public String[] getEquipment() {
        return equipment;
    }

    public void setEquipment(String[] equipment) {
        this.equipment = equipment == null ? new String[0] : equipment;
    }

    public String[] getPreferredCuisines() {
        return preferredCuisines;
    }

    public void setPreferredCuisines(String[] preferredCuisines) {
        this.preferredCuisines = preferredCuisines == null ? new String[0] : preferredCuisines;
    }

    public Set<String> getDietaryPreferences() {
        return dietaryPreferences;
    }

    public void setDietaryPreferences(Set<String> dietaryPreferences) {
        this.dietaryPreferences = dietaryPreferences == null ? new LinkedHashSet<>() : dietaryPreferences;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
