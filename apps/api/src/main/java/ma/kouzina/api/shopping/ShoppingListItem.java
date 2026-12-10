package ma.kouzina.api.shopping;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import ma.kouzina.api.catalog.Ingredient;
import ma.kouzina.api.catalog.Product;

@Entity
@Table(name = "shopping_list_items")
public class ShoppingListItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shopping_list_id", nullable = false)
    private ShoppingList shoppingList;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ingredient_id")
    private Ingredient ingredient;

    @Column(name = "custom_name", length = 160)
    private String customName;

    @Column(name = "is_custom", nullable = false)
    private boolean custom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "required_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal requiredQty;

    @Column(name = "pantry_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal pantryQty;

    @Column(name = "purchase_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal purchaseQty;

    @Column(name = "pack_count", nullable = false)
    private Integer packCount;

    @Column(nullable = false, length = 8)
    private String unit;

    @Column(name = "estimated_unit_price_centimes")
    private Long estimatedUnitPriceCentimes;

    @Column(name = "estimated_total_centimes", nullable = false)
    private long estimatedTotalCentimes;

    @Column(name = "actual_total_centimes")
    private Long actualTotalCentimes;

    @Column(nullable = false)
    private boolean priced;

    @Column(nullable = false)
    private boolean purchased;

    @Column(nullable = false)
    private boolean removed;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    public Long getId() {
        return id;
    }

    public ShoppingList getShoppingList() {
        return shoppingList;
    }

    public void setShoppingList(ShoppingList shoppingList) {
        this.shoppingList = shoppingList;
    }

    public Ingredient getIngredient() {
        return ingredient;
    }

    public void setIngredient(Ingredient ingredient) {
        this.ingredient = ingredient;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public BigDecimal getRequiredQty() {
        return requiredQty;
    }

    public void setRequiredQty(BigDecimal requiredQty) {
        this.requiredQty = requiredQty;
    }

    public BigDecimal getPantryQty() {
        return pantryQty;
    }

    public void setPantryQty(BigDecimal pantryQty) {
        this.pantryQty = pantryQty;
    }

    public BigDecimal getPurchaseQty() {
        return purchaseQty;
    }

    public void setPurchaseQty(BigDecimal purchaseQty) {
        this.purchaseQty = purchaseQty;
    }

    public Integer getPackCount() {
        return packCount;
    }

    public void setPackCount(Integer packCount) {
        this.packCount = packCount;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public Long getEstimatedUnitPriceCentimes() {
        return estimatedUnitPriceCentimes;
    }

    public void setEstimatedUnitPriceCentimes(Long estimatedUnitPriceCentimes) {
        this.estimatedUnitPriceCentimes = estimatedUnitPriceCentimes;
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

    public boolean isPriced() {
        return priced;
    }

    public void setPriced(boolean priced) {
        this.priced = priced;
    }

    public boolean isPurchased() {
        return purchased;
    }

    public void setPurchased(boolean purchased) {
        this.purchased = purchased;
    }

    public boolean isRemoved() {
        return removed;
    }

    public void setRemoved(boolean removed) {
        this.removed = removed;
    }

    public String getCustomName() {
        return customName;
    }

    public void setCustomName(String customName) {
        this.customName = customName;
    }

    public boolean isCustom() {
        return custom;
    }

    public void setCustom(boolean custom) {
        this.custom = custom;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}
