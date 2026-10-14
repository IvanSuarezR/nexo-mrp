package bo.edu.uagrm.nexomrp.notification;

import java.time.Instant;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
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
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "notificacion", uniqueConstraints =
        @UniqueConstraint(name = "uq_notificacion_usuario_evento", columnNames = {"id_usuario", "clave_deduplicacion"}))
public class Notificacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_notificacion")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 30)
    private TipoNotificacion tipo;

    @Enumerated(EnumType.STRING)
    @Column(name = "severidad", nullable = false, length = 20)
    private SeveridadNotificacion severidad;

    @Column(name = "titulo", nullable = false, length = 160)
    private String titulo;

    @Column(name = "detalle", nullable = false, length = 1000)
    private String detalle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_articulo")
    private Articulo articulo;

    @Column(name = "origen", nullable = false, length = 80)
    private String origen;

    @Column(name = "referencia_evento", nullable = false, length = 160)
    private String referenciaEvento;

    @Column(name = "clave_deduplicacion", nullable = false, length = 220)
    private String claveDeduplicacion;

    @Column(name = "ruta_destino", length = 255)
    private String rutaDestino;

    @Column(name = "leida", nullable = false)
    private boolean leida;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;

    @Column(name = "leida_en")
    private Instant leidaEn;

    protected Notificacion() {
    }

    public Notificacion(Usuario usuario, TipoNotificacion tipo, SeveridadNotificacion severidad,
            String titulo, String detalle, Articulo articulo, String origen,
            String referenciaEvento, String claveDeduplicacion, String rutaDestino) {
        this.usuario = usuario;
        this.tipo = tipo;
        this.severidad = severidad;
        this.titulo = titulo;
        this.detalle = detalle;
        this.articulo = articulo;
        this.origen = origen;
        this.referenciaEvento = referenciaEvento;
        this.claveDeduplicacion = claveDeduplicacion;
        this.rutaDestino = rutaDestino;
    }

    @PrePersist
    void onCreate() {
        if (creadaEn == null) creadaEn = Instant.now();
    }

    public void marcarLeida() {
        if (!leida) {
            leida = true;
            leidaEn = Instant.now();
        }
    }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public TipoNotificacion getTipo() { return tipo; }
    public SeveridadNotificacion getSeveridad() { return severidad; }
    public String getTitulo() { return titulo; }
    public String getDetalle() { return detalle; }
    public Articulo getArticulo() { return articulo; }
    public String getOrigen() { return origen; }
    public String getReferenciaEvento() { return referenciaEvento; }
    public String getRutaDestino() { return rutaDestino; }
    public boolean isLeida() { return leida; }
    public Instant getCreadaEn() { return creadaEn; }
    public Instant getLeidaEn() { return leidaEn; }
}
