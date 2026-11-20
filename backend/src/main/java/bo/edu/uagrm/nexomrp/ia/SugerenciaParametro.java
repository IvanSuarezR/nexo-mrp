package bo.edu.uagrm.nexomrp.ia;

import java.math.BigDecimal;
import java.time.Instant;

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

/** HU-35: parámetros de planificación sugeridos para un artículo, con los que tenía al calcularse. */
@Entity
@Table(name = "sugerencia_parametro")
public class SugerenciaParametro extends TenantEntity {

    public enum Estado { PENDIENTE, ACEPTADA, DESCARTADA }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_sugerencia")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private Estado estado = Estado.PENDIENTE;

    @Column(name = "stock_seguridad_actual", nullable = false, precision = 14, scale = 4)
    private BigDecimal stockSeguridadActual;
    @Column(name = "punto_reorden_actual", nullable = false, precision = 14, scale = 4)
    private BigDecimal puntoReordenActual;
    @Column(name = "lote_minimo_actual", nullable = false, precision = 14, scale = 4)
    private BigDecimal loteMinimoActual;
    @Column(name = "stock_seguridad_sugerido", nullable = false, precision = 14, scale = 4)
    private BigDecimal stockSeguridadSugerido;
    @Column(name = "punto_reorden_sugerido", nullable = false, precision = 14, scale = 4)
    private BigDecimal puntoReordenSugerido;
    @Column(name = "lote_minimo_sugerido", nullable = false, precision = 14, scale = 4)
    private BigDecimal loteMinimoSugerido;
    @Column(name = "demanda_semanal", nullable = false, precision = 14, scale = 4)
    private BigDecimal demandaSemanal;
    @Column(name = "nivel_servicio", nullable = false)
    private Integer nivelServicio;
    @Column(name = "motivo", nullable = false, length = 500)
    private String motivo;
    @Column(name = "motor", nullable = false, length = 60)
    private String motor;
    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;
    @Column(name = "resuelta_por", length = 150)
    private String resueltaPor;
    @Column(name = "resuelta_en")
    private Instant resueltaEn;

    protected SugerenciaParametro() {
    }

    public SugerenciaParametro(Articulo articulo, BigDecimal ssActual, BigDecimal ropActual, BigDecimal loteActual,
            AlgoritmosLocales.Parametros sugerido, String motor) {
        this.articulo = articulo;
        this.stockSeguridadActual = ssActual;
        this.puntoReordenActual = ropActual;
        this.loteMinimoActual = loteActual;
        this.stockSeguridadSugerido = BigDecimal.valueOf(sugerido.stockSeguridad());
        this.puntoReordenSugerido = BigDecimal.valueOf(sugerido.puntoReorden());
        this.loteMinimoSugerido = BigDecimal.valueOf(sugerido.loteMinimo());
        this.demandaSemanal = BigDecimal.valueOf(sugerido.demandaSemanal());
        this.nivelServicio = sugerido.nivelServicio();
        this.motivo = sugerido.motivo().length() > 500 ? sugerido.motivo().substring(0, 500) : sugerido.motivo();
        this.motor = motor;
    }

    @PrePersist
    void alCrear() {
        creadaEn = Instant.now();
    }

    public void resolver(Estado nuevo, String usuario) {
        estado = nuevo;
        resueltaPor = usuario;
        resueltaEn = Instant.now();
    }

    public Long getId() { return id; }
    public Articulo getArticulo() { return articulo; }
    public Estado getEstado() { return estado; }
    public BigDecimal getStockSeguridadActual() { return stockSeguridadActual; }
    public BigDecimal getPuntoReordenActual() { return puntoReordenActual; }
    public BigDecimal getLoteMinimoActual() { return loteMinimoActual; }
    public BigDecimal getStockSeguridadSugerido() { return stockSeguridadSugerido; }
    public BigDecimal getPuntoReordenSugerido() { return puntoReordenSugerido; }
    public BigDecimal getLoteMinimoSugerido() { return loteMinimoSugerido; }
    public BigDecimal getDemandaSemanal() { return demandaSemanal; }
    public Integer getNivelServicio() { return nivelServicio; }
    public String getMotivo() { return motivo; }
    public String getMotor() { return motor; }
    public Instant getCreadaEn() { return creadaEn; }
    public String getResueltaPor() { return resueltaPor; }
    public Instant getResueltaEn() { return resueltaEn; }
}
