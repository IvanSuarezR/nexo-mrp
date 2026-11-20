package bo.edu.uagrm.nexomrp.produccion;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/** Orden de producción (HU-30): fabricar una cantidad de un artículo con su lista de materiales vigente. */
@Entity
@Table(name = "orden_produccion")
public class OrdenProduccion extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_orden_produccion")
    private Long id;

    @Column(name = "codigo", nullable = false, length = 30)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @Column(name = "cantidad_planificada", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadPlanificada;

    @Column(name = "cantidad_producida", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadProducida = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoOrdenProduccion estado = EstadoOrdenProduccion.PLANIFICADA;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @Column(name = "fecha_entrega", nullable = false)
    private LocalDate fechaEntrega;

    /** Null: los componentes salen de cualquier almacén activo, primero del que tiene más stock. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_almacen_componentes")
    private Almacen almacenComponentes;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_almacen_destino", nullable = false)
    private Almacen almacenDestino;

    @Column(name = "id_bom")
    private Long bomId;

    @Column(name = "id_orden_planificada")
    private Long ordenPlanificadaId;

    @Column(name = "observaciones", length = 500)
    private String observaciones;

    @Column(name = "motivo_anulacion", length = 500)
    private String motivoAnulacion;

    @Column(name = "creado_por", length = 150)
    private String creadoPor;

    @Column(name = "liberado_por", length = 150)
    private String liberadoPor;

    @Column(name = "fecha_liberacion")
    private Instant fechaLiberacion;

    @Column(name = "cerrado_por", length = 150)
    private String cerradoPor;

    @Column(name = "fecha_cierre")
    private Instant fechaCierre;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected OrdenProduccion() {
    }

    public OrdenProduccion(String codigo, Articulo articulo, BigDecimal cantidadPlanificada, LocalDate fechaInicio,
            LocalDate fechaEntrega, Almacen almacenComponentes, Almacen almacenDestino) {
        this.codigo = codigo;
        this.articulo = articulo;
        this.cantidadPlanificada = cantidadPlanificada;
        this.fechaInicio = fechaInicio;
        this.fechaEntrega = fechaEntrega;
        this.almacenComponentes = almacenComponentes;
        this.almacenDestino = almacenDestino;
    }

    @PrePersist
    void alCrear() {
        creadoEn = Instant.now();
        actualizadoEn = creadoEn;
    }

    @PreUpdate
    void alActualizar() {
        actualizadoEn = Instant.now();
    }

    /** Lo que falta producir; nunca negativo. */
    public BigDecimal pendiente() {
        return cantidadPlanificada.subtract(cantidadProducida).max(BigDecimal.ZERO);
    }

    public void liberar(String usuario) {
        estado = EstadoOrdenProduccion.LIBERADA;
        liberadoPor = usuario;
        fechaLiberacion = Instant.now();
    }

    public void registrarProduccion(BigDecimal cantidad, boolean definitivo, String usuario) {
        cantidadProducida = cantidadProducida.add(cantidad);
        if (definitivo || cantidadProducida.compareTo(cantidadPlanificada) >= 0) {
            estado = EstadoOrdenProduccion.CERRADA;
            cerradoPor = usuario;
            fechaCierre = Instant.now();
        } else {
            estado = EstadoOrdenProduccion.EN_PROCESO;
        }
    }

    public void cerrarSinCompletar(String usuario) {
        estado = EstadoOrdenProduccion.CERRADA;
        cerradoPor = usuario;
        fechaCierre = Instant.now();
    }

    public void anular(String motivo, String usuario) {
        estado = EstadoOrdenProduccion.ANULADA;
        motivoAnulacion = motivo;
        cerradoPor = usuario;
        fechaCierre = Instant.now();
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public Articulo getArticulo() { return articulo; }
    public BigDecimal getCantidadPlanificada() { return cantidadPlanificada; }
    public void setCantidadPlanificada(BigDecimal cantidadPlanificada) { this.cantidadPlanificada = cantidadPlanificada; }
    public BigDecimal getCantidadProducida() { return cantidadProducida; }
    public EstadoOrdenProduccion getEstado() { return estado; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(LocalDate fechaInicio) { this.fechaInicio = fechaInicio; }
    public LocalDate getFechaEntrega() { return fechaEntrega; }
    public void setFechaEntrega(LocalDate fechaEntrega) { this.fechaEntrega = fechaEntrega; }
    public Almacen getAlmacenComponentes() { return almacenComponentes; }
    public void setAlmacenComponentes(Almacen almacenComponentes) { this.almacenComponentes = almacenComponentes; }
    public Almacen getAlmacenDestino() { return almacenDestino; }
    public void setAlmacenDestino(Almacen almacenDestino) { this.almacenDestino = almacenDestino; }
    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }
    public Long getOrdenPlanificadaId() { return ordenPlanificadaId; }
    public void setOrdenPlanificadaId(Long ordenPlanificadaId) { this.ordenPlanificadaId = ordenPlanificadaId; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    public String getMotivoAnulacion() { return motivoAnulacion; }
    public String getCreadoPor() { return creadoPor; }
    public void setCreadoPor(String creadoPor) { this.creadoPor = creadoPor; }
    public String getLiberadoPor() { return liberadoPor; }
    public Instant getFechaLiberacion() { return fechaLiberacion; }
    public String getCerradoPor() { return cerradoPor; }
    public Instant getFechaCierre() { return fechaCierre; }
    public Instant getCreadoEn() { return creadoEn; }
}
