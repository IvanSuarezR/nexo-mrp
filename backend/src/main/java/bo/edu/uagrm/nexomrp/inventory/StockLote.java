package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.Instant;

import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "stock_lote",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_stock_lote_empresa_lote_almacen",
        columnNames = {"id_empresa", "id_lote", "id_almacen"}
    )
)
public class StockLote extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_stock_lote")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_lote", nullable = false)
    private Lote lote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_almacen", nullable = false)
    private Almacen almacen;

    @Column(name = "cantidad_disponible", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadDisponible = BigDecimal.ZERO;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    public StockLote() {
    }

    public StockLote(Lote lote, Almacen almacen, BigDecimal cantidadDisponible) {
        this.lote = lote;
        this.almacen = almacen;
        this.cantidadDisponible = cantidadDisponible != null ? cantidadDisponible : BigDecimal.ZERO;
    }

    @PrePersist
    void onCreate() {
        if (actualizadoEn == null) {
            actualizadoEn = Instant.now();
        }
    }

    @PreUpdate
    void onUpdate() {
        actualizadoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Lote getLote() {
        return lote;
    }

    public void setLote(Lote lote) {
        this.lote = lote;
    }

    public Almacen getAlmacen() {
        return almacen;
    }

    public void setAlmacen(Almacen almacen) {
        this.almacen = almacen;
    }

    public BigDecimal getCantidadDisponible() {
        return cantidadDisponible;
    }

    public void setCantidadDisponible(BigDecimal cantidadDisponible) {
        this.cantidadDisponible = cantidadDisponible;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }

    public void setActualizadoEn(Instant actualizadoEn) {
        this.actualizadoEn = actualizadoEn;
    }
}
