package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "registro_regularizacion_lote",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_reg_lote_empresa_clave",
        columnNames = {"id_empresa", "clave_idempotencia"}
    )
)
public class RegistroRegularizacionLote extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_registro")
    private Long id;

    @Column(name = "clave_idempotencia", nullable = false, length = 64)
    private String claveIdempotencia;

    @Column(name = "hash_solicitud", nullable = false, length = 64)
    private String hashSolicitud;

    @Column(name = "referencia_grupo", nullable = false)
    private UUID referenciaGrupo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_almacen", nullable = false)
    private Almacen almacen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_lote_origen", nullable = false)
    private Lote loteOrigen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_lote_destino", nullable = false)
    private Lote loteDestino;

    @Column(name = "cantidad", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidad;

    @Column(name = "estado_operacion", nullable = false, length = 20)
    private String estadoOperacion = "PROCESANDO";

    @Column(name = "respuesta_json", columnDefinition = "TEXT")
    private String respuestaJson;

    @Column(name = "creado_por", length = 100)
    private String creadoPor;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    public RegistroRegularizacionLote() {
    }

    public RegistroRegularizacionLote(String claveIdempotencia, String hashSolicitud, UUID referenciaGrupo,
                                      Articulo articulo, Almacen almacen, Lote loteOrigen, Lote loteDestino,
                                      BigDecimal cantidad, String creadoPor) {
        this.claveIdempotencia = claveIdempotencia;
        this.hashSolicitud = hashSolicitud;
        this.referenciaGrupo = referenciaGrupo;
        this.articulo = articulo;
        this.almacen = almacen;
        this.loteOrigen = loteOrigen;
        this.loteDestino = loteDestino;
        this.cantidad = cantidad;
        this.creadoPor = creadoPor;
        this.estadoOperacion = "PROCESANDO";
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getClaveIdempotencia() {
        return claveIdempotencia;
    }

    public void setClaveIdempotencia(String claveIdempotencia) {
        this.claveIdempotencia = claveIdempotencia;
    }

    public String getHashSolicitud() {
        return hashSolicitud;
    }

    public void setHashSolicitud(String hashSolicitud) {
        this.hashSolicitud = hashSolicitud;
    }

    public UUID getReferenciaGrupo() {
        return referenciaGrupo;
    }

    public void setReferenciaGrupo(UUID referenciaGrupo) {
        this.referenciaGrupo = referenciaGrupo;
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

    public Lote getLoteOrigen() {
        return loteOrigen;
    }

    public void setLoteOrigen(Lote loteOrigen) {
        this.loteOrigen = loteOrigen;
    }

    public Lote getLoteDestino() {
        return loteDestino;
    }

    public void setLoteDestino(Lote loteDestino) {
        this.loteDestino = loteDestino;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public void setCantidad(BigDecimal cantidad) {
        this.cantidad = cantidad;
    }

    public String getEstadoOperacion() {
        return estadoOperacion;
    }

    public void setEstadoOperacion(String estadoOperacion) {
        this.estadoOperacion = estadoOperacion;
    }

    public String getRespuestaJson() {
        return respuestaJson;
    }

    public void setRespuestaJson(String respuestaJson) {
        this.respuestaJson = respuestaJson;
    }

    public String getCreadoPor() {
        return creadoPor;
    }

    public void setCreadoPor(String creadoPor) {
        this.creadoPor = creadoPor;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(Instant creadoEn) {
        this.creadoEn = creadoEn;
    }
}
