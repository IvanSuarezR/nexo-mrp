package bo.edu.uagrm.nexomrp.compras;

import java.math.BigDecimal;

import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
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
@Table(name = "recepcion_compra_detalle")
public class RecepcionCompraDetalle extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_recepcion_compra_detalle")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_recepcion_compra", nullable = false)
    private RecepcionCompra recepcion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_orden_compra_detalle", nullable = false)
    private OrdenCompraDetalle detalleOrden;

    @Column(name = "cantidad", nullable = false, precision = 19, scale = 4)
    private BigDecimal cantidad;

    public Long getId() { return id; }
    public RecepcionCompra getRecepcion() { return recepcion; }
    public void setRecepcion(RecepcionCompra recepcion) { this.recepcion = recepcion; }
    public OrdenCompraDetalle getDetalleOrden() { return detalleOrden; }
    public void setDetalleOrden(OrdenCompraDetalle detalleOrden) { this.detalleOrden = detalleOrden; }
    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cantidad; }
}
