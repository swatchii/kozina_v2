package ma.kouzina.api.catalog;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@BatchSize(size = 50)
@Table(name = "ingredients")
public class Ingredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60, unique = true)
    private String code;

    @Column(nullable = false, length = 30)
    private String category;

    @Column(name = "base_unit", nullable = false, length = 8)
    private String baseUnit;

    private Short shelfLifeDays;

    @Column(length = 20)
    private String storage;

    @Column(name = "is_staple", nullable = false)
    private boolean isStaple;

    @OneToMany(mappedBy = "ingredient")
    private Set<IngredientTranslation> translations = new LinkedHashSet<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getBaseUnit() {
        return baseUnit;
    }

    public void setBaseUnit(String baseUnit) {
        this.baseUnit = baseUnit;
    }

    public Short getShelfLifeDays() {
        return shelfLifeDays;
    }

    public void setShelfLifeDays(Short shelfLifeDays) {
        this.shelfLifeDays = shelfLifeDays;
    }

    public String getStorage() {
        return storage;
    }

    public void setStorage(String storage) {
        this.storage = storage;
    }

    public boolean isStaple() {
        return isStaple;
    }

    public void setStaple(boolean staple) {
        this.isStaple = staple;
    }

    public Set<IngredientTranslation> getTranslations() {
        return translations;
    }

    public void setTranslations(Set<IngredientTranslation> translations) {
        this.translations = translations;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
