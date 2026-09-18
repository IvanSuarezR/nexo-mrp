package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "articles")
public class Article {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 80)
    private String sku;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(length = 40)
    private String unit;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "safety_stock", precision = 19, scale = 4)
    private BigDecimal safetyStock = BigDecimal.ZERO;

    @Column(name = "reorder_point", precision = 19, scale = 4)
    private BigDecimal reorderPoint = BigDecimal.ZERO;

    @Column(name = "minimum_lot", precision = 19, scale = 4)
    private BigDecimal minimumLot = BigDecimal.ZERO;

    @Column(name = "lot_multiple", precision = 19, scale = 4)
    private BigDecimal lotMultiple = BigDecimal.ONE;

    @Enumerated(EnumType.STRING)
    @Column(name = "lot_sizing_policy", nullable = false, length = 40)
    private LotSizingPolicy lotSizingPolicy = LotSizingPolicy.LOT_FOR_LOT;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Article() {
    }

    public Article(String sku, String name, String unit) {
        this.sku = sku;
        this.name = name;
        this.unit = unit;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public BigDecimal getSafetyStock() {
        return safetyStock;
    }

    public void setSafetyStock(BigDecimal safetyStock) {
        this.safetyStock = safetyStock;
    }

    public BigDecimal getReorderPoint() {
        return reorderPoint;
    }

    public void setReorderPoint(BigDecimal reorderPoint) {
        this.reorderPoint = reorderPoint;
    }

    public BigDecimal getMinimumLot() {
        return minimumLot;
    }

    public void setMinimumLot(BigDecimal minimumLot) {
        this.minimumLot = minimumLot;
    }

    public BigDecimal getLotMultiple() {
        return lotMultiple;
    }

    public void setLotMultiple(BigDecimal lotMultiple) {
        this.lotMultiple = lotMultiple;
    }

    public LotSizingPolicy getLotSizingPolicy() {
        return lotSizingPolicy;
    }

    public void setLotSizingPolicy(LotSizingPolicy lotSizingPolicy) {
        this.lotSizingPolicy = lotSizingPolicy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
