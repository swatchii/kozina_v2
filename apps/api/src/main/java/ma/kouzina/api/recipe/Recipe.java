package ma.kouzina.api.recipe;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "recipes")
public class Recipe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String slug;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    @Column(nullable = false, length = 40)
    private String cuisine;

    @Column(columnDefinition = "text")
    private String description;

    @Column(nullable = false)
    private Integer servings;

    @Column(name = "prep_minutes", nullable = false)
    private Integer prepMinutes;

    @Column(name = "cook_minutes", nullable = false)
    private Integer cookMinutes;

    @Column(nullable = false, length = 10)
    private String difficulty;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "image_credit", length = 320)
    private String imageCredit;

    @Column(name = "image_source_url", length = 500)
    private String imageSourceUrl;

    @Column(name = "image_license", length = 60)
    private String imageLicense;

    @Column(name = "image_license_url", length = 500)
    private String imageLicenseUrl;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "is_public", nullable = false)
    private boolean isPublic;

    @Column(nullable = false, length = 30)
    private String source;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "recipe", fetch = FetchType.LAZY)
    @OrderBy("id asc")
    @BatchSize(size = 50)
    private List<RecipeIngredient> ingredients = new ArrayList<>();

    @OneToMany(mappedBy = "recipe", fetch = FetchType.LAZY)
    @OrderBy("position asc")
    @BatchSize(size = 50)
    private List<RecipeStep> steps = new ArrayList<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "recipe_meal_slots", joinColumns = @JoinColumn(name = "recipe_id"))
    @Column(name = "slot", nullable = false, length = 10)
    @BatchSize(size = 50)
    private Set<String> slots = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "recipe_dietary_tags", joinColumns = @JoinColumn(name = "recipe_id"))
    @Column(name = "tag", nullable = false, length = 30)
    @BatchSize(size = 50)
    private Set<String> dietaryTags = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "recipe_allergens", joinColumns = @JoinColumn(name = "recipe_id"))
    @Column(name = "allergen", nullable = false, length = 30)
    @BatchSize(size = 50)
    private Set<String> allergens = new LinkedHashSet<>();

    public Long getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getName() {
        return name;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public String getCuisine() {
        return cuisine;
    }

    public String getDescription() {
        return description;
    }

    public Integer getServings() {
        return servings;
    }

    public Integer getPrepMinutes() {
        return prepMinutes;
    }

    public Integer getCookMinutes() {
        return cookMinutes;
    }

    public int getTotalMinutes() {
        return prepMinutes + cookMinutes;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getImageCredit() {
        return imageCredit;
    }

    public String getImageSourceUrl() {
        return imageSourceUrl;
    }

    public String getImageLicense() {
        return imageLicense;
    }

    public String getImageLicenseUrl() {
        return imageLicenseUrl;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public boolean isPublic() {
        return isPublic;
    }

    public String getSource() {
        return source;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<RecipeIngredient> getIngredients() {
        return ingredients;
    }

    public List<RecipeStep> getSteps() {
        return steps;
    }

    public Set<String> getSlots() {
        return slots;
    }

    public Set<String> getDietaryTags() {
        return dietaryTags;
    }

    public Set<String> getAllergens() {
        return allergens;
    }
}
