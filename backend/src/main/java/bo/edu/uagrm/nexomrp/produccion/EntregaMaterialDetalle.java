package bo.edu.uagrm.nexomrp.produccion;

import java.math.BigDecimal;

import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "entrega_material_detalle")
public class EntregaMaterialDetalle extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_entrega_material_detalle")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_entrega_material", nullable = false)
    private EntregaMaterial entrega;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud_material_detalle", nullable = false)
    private SolicitudMaterialDetalle detalleSolicitud;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_movimiento", nullable = false)
    private MovimientoInventario movimiento;

    @Column(name = "cantidad", nullable = false, precision = 19, scale = 4)
    private BigDecimal cantidad;

    public Long getId() { return id; }
    public EntregaMaterial getEntrega() { return entrega; }
    public void setEntrega(EntregaMaterial entrega) { this.entrega = entrega; }
    public SolicitudMaterialDetalle getDetalleSolicitud() { return detalleSolicitud; }
    public void setDetalleSolicitud(SolicitudMaterialDetalle detalleSolicitud) {
        this.detalleSolicitud = detalleSolicitud;
    }
    public MovimientoInventario getMovimiento() { return movimiento; }
    public void setMovimiento(MovimientoInventario movimiento) { this.movimiento = movimiento; }
    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cantidad; }
}
