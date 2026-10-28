package bo.edu.uagrm.nexomrp.produccion;

import java.math.BigDecimal;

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
@Table(name = "solicitud_material_detalle")
public class SolicitudMaterialDetalle extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_solicitud_material_detalle")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud_material", nullable = false)
    private SolicitudMaterial solicitud;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @Column(name = "cantidad_solicitada", nullable = false, precision = 19, scale = 4)
    private BigDecimal cantidadSolicitada;

    @Column(name = "cantidad_entregada", nullable = false, precision = 19, scale = 4)
    private BigDecimal cantidadEntregada = BigDecimal.ZERO;

    public Long getId() { return id; }
    public SolicitudMaterial getSolicitud() { return solicitud; }
    public void setSolicitud(SolicitudMaterial solicitud) { this.solicitud = solicitud; }
    public Articulo getArticulo() { return articulo; }
    public void setArticulo(Articulo articulo) { this.articulo = articulo; }
    public BigDecimal getCantidadSolicitada() { return cantidadSolicitada; }
    public void setCantidadSolicitada(BigDecimal cantidadSolicitada) {
        this.cantidadSolicitada = cantidadSolicitada;
    }
    public BigDecimal getCantidadEntregada() { return cantidadEntregada; }
    public void setCantidadEntregada(BigDecimal cantidadEntregada) {
        this.cantidadEntregada = cantidadEntregada;
    }
}
