package bo.edu.uagrm.nexomrp.compras.orden;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import bo.edu.uagrm.nexomrp.compras.Proveedor;
import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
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
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/** Orden de compra a un proveedor (HU-26), con su aprobación (HU-28) y lo recibido (HU-27). */
@Entity
@Table(name = "orden_compra")
public class OrdenCompra extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_orden_compra")
    private Long id;

    @Column(name = "codigo", nullable = false, length = 30)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_proveedor", nullable = false)
    private Proveedor proveedor;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoOrdenCompra estado = EstadoOrdenCompra.BORRADOR;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;

    @Column(name = "fecha_entrega", nullable = false)
    private LocalDate fechaEntrega;

    @Column(name = "observaciones", length = 500)
    private String observaciones;

    /** Motivo del rechazo o de la cancelación. */
    @Column(name = "motivo", length = 500)
    private String motivo;

    @Column(name = "creado_por", length = 150)
    private String creadoPor;

    @Column(name = "enviado_por", length = 150)
    private String enviadoPor;

    @Column(name = "fecha_envio")
    private Instant fechaEnvio;

    @Column(name = "aprobado_por", length = 150)
    private String aprobadoPor;

    @Column(name = "fecha_aprobacion")
    private Instant fechaAprobacion;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    @OneToMany(mappedBy = "orden", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<OrdenCompraLinea> lineas = new ArrayList<>();

    protected OrdenCompra() {
    }

    public OrdenCompra(String codigo, Proveedor proveedor, LocalDate fechaEmision, LocalDate fechaEntrega) {
        this.codigo = codigo;
        this.proveedor = proveedor;
        this.fechaEmision = fechaEmision;
        this.fechaEntrega = fechaEntrega;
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

    public void agregarLinea(OrdenCompraLinea linea) {
        linea.setOrden(this);
        lineas.add(linea);
    }

    public BigDecimal total() {
        return lineas.stream().map(OrdenCompraLinea::importe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public boolean tieneRecepciones() {
        return lineas.stream().anyMatch(l -> l.getCantidadRecibida().signum() > 0);
    }

    public boolean completa() {
        return lineas.stream().allMatch(l -> l.pendiente().signum() == 0);
    }

    public void enviar(String usuario) {
        estado = EstadoOrdenCompra.POR_APROBAR;
        enviadoPor = usuario;
        fechaEnvio = Instant.now();
        motivo = null;
    }

    public void aprobar(String usuario) {
        estado = EstadoOrdenCompra.APROBADA;
        aprobadoPor = usuario;
        fechaAprobacion = Instant.now();
    }

    public void rechazar(String usuario, String motivoRechazo) {
        estado = EstadoOrdenCompra.RECHAZADA;
        aprobadoPor = usuario;
        fechaAprobacion = Instant.now();
        motivo = motivoRechazo;
    }

    public void cancelar(String motivoCancelacion) {
        estado = EstadoOrdenCompra.CANCELADA;
        motivo = motivoCancelacion;
    }

    public void actualizarRecepcion() {
        estado = completa() ? EstadoOrdenCompra.RECIBIDA : EstadoOrdenCompra.PARCIAL;
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public Proveedor getProveedor() { return proveedor; }
    public void setProveedor(Proveedor proveedor) { this.proveedor = proveedor; }
    public EstadoOrdenCompra getEstado() { return estado; }
    public void setEstado(EstadoOrdenCompra estado) { this.estado = estado; }
    public LocalDate getFechaEmision() { return fechaEmision; }
    public LocalDate getFechaEntrega() { return fechaEntrega; }
    public void setFechaEntrega(LocalDate fechaEntrega) { this.fechaEntrega = fechaEntrega; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    public String getMotivo() { return motivo; }
    public String getCreadoPor() { return creadoPor; }
    public void setCreadoPor(String creadoPor) { this.creadoPor = creadoPor; }
    public String getEnviadoPor() { return enviadoPor; }
    public Instant getFechaEnvio() { return fechaEnvio; }
    public String getAprobadoPor() { return aprobadoPor; }
    public Instant getFechaAprobacion() { return fechaAprobacion; }
    public Instant getCreadoEn() { return creadoEn; }
    public List<OrdenCompraLinea> getLineas() { return lineas; }
}
