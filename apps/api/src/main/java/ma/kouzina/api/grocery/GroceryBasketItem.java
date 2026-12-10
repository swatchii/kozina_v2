package ma.kouzina.api.grocery;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "grocery_basket_items")
public class GroceryBasketItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "basket_id", nullable = false)
    private GroceryBasket basket;
    @Column(name = "product_id")
    private Long productId;
    @Column(name = "ingredient_id")
    private Long ingredientId;
    @Column(nullable = false, length = 160)
    private String name;
    @Column(nullable = false, length = 40)
    private String category = "OTHER";
    @Column(nullable = false, length = 16)
    private String unit = "PIECE";
    @Column(name = "pack_size", nullable = false, precision = 12, scale = 3)
    private BigDecimal packSize = BigDecimal.ONE;
    @Column(nullable = false)
    private int packs = 1;
    @Column(name = "purchase_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal purchaseQty = BigDecimal.ONE;
    @Column(name = "unit_price_centimes")
    private Long unitPriceCentimes;
    @Column(name = "line_total_centimes", nullable = false)
    private long lineTotalCentimes;
    @Column(nullable = false)
    private boolean priced = true;
    @Column(name = "estimated_price", nullable = false)
    private boolean estimatedPrice = false;
    @Column(name = "image_slug", length = 160)
    private String imageSlug;
    @Column(nullable = false)
    private boolean purchased = false;
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public Long getId() { return id; }
    public GroceryBasket getBasket() { return basket; }
    public void setBasket(GroceryBasket basket) { this.basket = basket; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getIngredientId() { return ingredientId; }
    public void setIngredientId(Long ingredientId) { this.ingredientId = ingredientId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public BigDecimal getPackSize() { return packSize; }
    public void setPackSize(BigDecimal packSize) { this.packSize = packSize; }
    public int getPacks() { return packs; }
    public void setPacks(int packs) { this.packs = packs; }
    public BigDecimal getPurchaseQty() { return purchaseQty; }
    public void setPurchaseQty(BigDecimal purchaseQty) { this.purchaseQty = purchaseQty; }
    public Long getUnitPriceCentimes() { return unitPriceCentimes; }
    public void setUnitPriceCentimes(Long unitPriceCentimes) { this.unitPriceCentimes = unitPriceCentimes; }
    public long getLineTotalCentimes() { return lineTotalCentimes; }
    public void setLineTotalCentimes(long lineTotalCentimes) { this.lineTotalCentimes = lineTotalCentimes; }
    public boolean isPriced() { return priced; }
    public void setPriced(boolean priced) { this.priced = priced; }
    public boolean isEstimatedPrice() { return estimatedPrice; }
    public void setEstimatedPrice(boolean estimatedPrice) { this.estimatedPrice = estimatedPrice; }
    public String getImageSlug() { return imageSlug; }
    public void setImageSlug(String imageSlug) { this.imageSlug = imageSlug; }
    public boolean isPurchased() { return purchased; }
    public void setPurchased(boolean purchased) { this.purchased = purchased; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
