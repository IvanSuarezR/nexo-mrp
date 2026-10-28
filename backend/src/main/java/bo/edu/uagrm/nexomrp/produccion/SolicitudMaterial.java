package bo.edu.uagrm.nexomrp.produccion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrp;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "solicitud_material")
public class SolicitudMaterial extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_solicitud_material")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo_fabricar", nullable = false)
    private Articulo articuloFabricar;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_orden_planificada")
    private OrdenPlanificadaMrp ordenPlanificada;

    @Column(name = "cantidad_planificada", nullable = false, precision = 14, scale = 4)
    private java.math.BigDecimal cantidadPlanificada;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoSolicitudMaterial estado = EstadoSolicitudMaterial.PENDIENTE;

    @Column(name = "creada_en", nullable = false, updatable = false)
    private Instant creadaEn;

    @OneToMany(mappedBy = "solicitud", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SolicitudMaterialDetalle> detalles = new ArrayList<>();

    @PrePersist
    void marcarCreacion() {
        if (creadaEn == null) {
            creadaEn = Instant.now();
        }
    }

    public void agregarDetalle(SolicitudMaterialDetalle detalle) {
        detalles.add(detalle);
        detalle.setSolicitud(this);
    }

    public Long getId() { return id; }
    public Articulo getArticuloFabricar() { return articuloFabricar; }
    public void setArticuloFabricar(Articulo articuloFabricar) { this.articuloFabricar = articuloFabricar; }
    public OrdenPlanificadaMrp getOrdenPlanificada() { return ordenPlanificada; }
    public void setOrdenPlanificada(OrdenPlanificadaMrp ordenPlanificada) { this.ordenPlanificada = ordenPlanificada; }
    public java.math.BigDecimal getCantidadPlanificada() { return cantidadPlanificada; }
    public void setCantidadPlanificada(java.math.BigDecimal cantidadPlanificada) {
        this.cantidadPlanificada = cantidadPlanificada;
    }
    public EstadoSolicitudMaterial getEstado() { return estado; }
    public void setEstado(EstadoSolicitudMaterial estado) { this.estado = estado; }
    public Instant getCreadaEn() { return creadaEn; }
    public List<SolicitudMaterialDetalle> getDetalles() { return detalles; }
}
