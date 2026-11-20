package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.Instant;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import bo.edu.uagrm.nexomrp.security.Usuario;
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
import jakarta.persistence.Table;

@Entity
@Table(name = "movimiento_inventario")
public class MovimientoInventario extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_movimiento")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_almacen", nullable = false)
    private Almacen almacen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_ubicacion")
    private Ubicacion ubicacion;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private TipoMovimiento tipo;

    @Column(name = "cantidad", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidad;

    @Column(name = "fecha")
    private Instant fecha;

    @Column(name = "motivo", nullable = false)
    private String motivo;

    /** Sprint 3: quién originó el movimiento (Kárdex con el origen). Los manuales quedan como MANUAL. */
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "origen", nullable = false, length = 30)
    private OrigenMovimiento origen = OrigenMovimiento.MANUAL;

    /** Código del documento que lo originó: OP-2026-0004, OC-2026-0012, TI-2026-0001. */
    @Column(name = "referencia", length = 60)
    private String referencia;

    /** HU-14: lote del movimiento (artículos que controlan lote) y su vencimiento. */
    @Column(name = "lote", length = 60)
    private String lote;

    @Column(name = "fecha_vencimiento")
    private java.time.LocalDate fechaVencimiento;

    public MovimientoInventario() {
    }

    public MovimientoInventario(Articulo articulo, Almacen almacen, Usuario usuario, Ubicacion ubicacion,
                                TipoMovimiento tipo, BigDecimal cantidad, String motivo) {
        this.articulo = articulo;
        this.almacen = almacen;
        this.usuario = usuario;
        this.ubicacion = ubicacion;
        this.tipo = tipo;
        this.cantidad = cantidad;
        this.motivo = motivo;
    }

    @PrePersist
    void onCreate() {
        if (fecha == null) {
            fecha = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Articulo getArticulo() {
        return articulo;
    }

    public void setArticulo(Articulo articulo) {
        this.articulo = articulo;
    }

    public Almacen getAlmacen() {
        return almacen;
    }

    public void setAlmacen(Almacen almacen) {
        this.almacen = almacen;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public Ubicacion getUbicacion() {
        return ubicacion;
    }

    public void setUbicacion(Ubicacion ubicacion) {
        this.ubicacion = ubicacion;
    }

    public TipoMovimiento getTipo() {
        return tipo;
    }

    public void setTipo(TipoMovimiento tipo) {
        this.tipo = tipo;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public void setCantidad(BigDecimal cantidad) {
        this.cantidad = cantidad;
    }

    public Instant getFecha() {
        return fecha;
    }

    public void setFecha(Instant fecha) {
        this.fecha = fecha;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public OrigenMovimiento getOrigen() {
        return origen;
    }

    public void setOrigen(OrigenMovimiento origen) {
        this.origen = origen;
    }

    public String getReferencia() {
        return referencia;
    }

    public String getLote() {
        return lote;
    }

    public void setLote(String lote) {
        this.lote = lote;
    }

    public java.time.LocalDate getFechaVencimiento() {
        return fechaVencimiento;
    }

    public void setFechaVencimiento(java.time.LocalDate fechaVencimiento) {
        this.fechaVencimiento = fechaVencimiento;
    }

    public void setReferencia(String referencia) {
        this.referencia = referencia;
    }
}
