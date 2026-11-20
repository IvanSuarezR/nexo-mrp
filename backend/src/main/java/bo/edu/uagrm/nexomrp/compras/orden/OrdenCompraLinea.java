package bo.edu.uagrm.nexomrp.compras.orden;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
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
@Table(name = "orden_compra_linea")
public class OrdenCompraLinea extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_linea")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_orden_compra", nullable = false)
    private OrdenCompra orden;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @Column(name = "cantidad", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidad;

    @Column(name = "precio_unitario", nullable = false, precision = 14, scale = 4)
    private BigDecimal precioUnitario = BigDecimal.ZERO;

    @Column(name = "cantidad_recibida", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadRecibida = BigDecimal.ZERO;

    @Column(name = "fecha_requerida")
    private LocalDate fechaRequerida;

    @Column(name = "id_orden_planificada")
    private Long ordenPlanificadaId;

    protected OrdenCompraLinea() {
    }

    public OrdenCompraLinea(Articulo articulo, BigDecimal cantidad, BigDecimal precioUnitario) {
        this.articulo = articulo;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario == null ? BigDecimal.ZERO : precioUnitario;
    }

    public BigDecimal importe() {
        return cantidad.multiply(precioUnitario).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal pendiente() {
        return cantidad.subtract(cantidadRecibida).max(BigDecimal.ZERO);
    }

    public void recibir(BigDecimal cantidadRecibidaAhora) {
        cantidadRecibida = cantidadRecibida.add(cantidadRecibidaAhora);
    }

    public Long getId() { return id; }
    public OrdenCompra getOrden() { return orden; }
    void setOrden(OrdenCompra orden) { this.orden = orden; }
    public Articulo getArticulo() { return articulo; }
    public BigDecimal getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public BigDecimal getCantidadRecibida() { return cantidadRecibida; }
    public LocalDate getFechaRequerida() { return fechaRequerida; }
    public void setFechaRequerida(LocalDate fechaRequerida) { this.fechaRequerida = fechaRequerida; }
    public Long getOrdenPlanificadaId() { return ordenPlanificadaId; }
    public void setOrdenPlanificadaId(Long ordenPlanificadaId) { this.ordenPlanificadaId = ordenPlanificadaId; }
}
