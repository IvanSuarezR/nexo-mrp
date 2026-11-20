package bo.edu.uagrm.nexomrp.catalog;

import java.math.BigDecimal;
import java.time.Instant;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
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
@Table(
    name = "articulo",
    uniqueConstraints = @UniqueConstraint(name = "uq_articulo_empresa_codigo", columnNames = {"id_empresa", "codigo"})
)
public class Articulo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_articulo")
    private Long id;

    @org.hibernate.annotations.TenantId
    @Column(name = "id_empresa", nullable = false, updatable = false)
    private Long idEmpresa;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_unidad", nullable = false)
    private UnidadMedida unidadMedida;

    @Column(name = "codigo", nullable = false, length = 50)
    private String codigo;

    @Column(name = "descripcion", nullable = false)
    private String descripcion;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 30)
    private TipoArticulo tipo;

    @Enumerated(EnumType.STRING)
    @Column(name = "origen", nullable = false, length = 20)
    private OrigenArticulo origen = OrigenArticulo.COMPRADO;

    @Column(name = "lead_time", nullable = false)
    private Integer leadTime = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "clasificacion_abc", nullable = false, length = 1)
    private ClasificacionAbc clasificacionAbc = ClasificacionAbc.C;

    @Column(name = "low_level_code", nullable = false)
    private Integer lowLevelCode = 0;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "consumo_anual", nullable = false, precision = 14, scale = 4)
    private BigDecimal consumoAnual = BigDecimal.ZERO;

    @Column(name = "abc_manual", nullable = false)
    private boolean abcManual = false;

    @Column(name = "creado_en")
    private Instant creadoEn;

    /** HU-14: el artículo se recibe y se despacha por lote, con su vencimiento (primero el que vence antes). */
    @Column(name = "controla_lote", nullable = false)
    private boolean controlaLote = false;

    public Articulo() {
    }

    public Articulo(UnidadMedida unidadMedida, String codigo, String descripcion, TipoArticulo tipo, OrigenArticulo origen, Integer leadTime, BigDecimal consumoAnual) {
        this.unidadMedida = unidadMedida;
        this.codigo = codigo;
        this.descripcion = descripcion;
        this.tipo = tipo;
        this.origen = origen != null ? origen : OrigenArticulo.COMPRADO;
        this.leadTime = leadTime != null ? leadTime : 0;
        this.consumoAnual = consumoAnual != null ? consumoAnual : BigDecimal.ZERO;
        this.idEmpresa = TenantContext.getTenantId();
    }

    public Articulo(Long idEmpresa, UnidadMedida unidadMedida, String codigo, String descripcion, TipoArticulo tipo, OrigenArticulo origen, Integer leadTime, BigDecimal consumoAnual) {
        this.idEmpresa = idEmpresa != null ? idEmpresa : TenantContext.getTenantId();
        this.unidadMedida = unidadMedida;
        this.codigo = codigo;
        this.descripcion = descripcion;
        this.tipo = tipo;
        this.origen = origen != null ? origen : OrigenArticulo.COMPRADO;
        this.leadTime = leadTime != null ? leadTime : 0;
        this.consumoAnual = consumoAnual != null ? consumoAnual : BigDecimal.ZERO;
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = Instant.now();
        }
        if (idEmpresa == null) {
            Long tenantId = TenantContext.getTenantId();
            if (tenantId != null) {
                this.idEmpresa = tenantId;
            } else {
                var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.isAuthenticated()
                        && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
                    throw new IllegalStateException("No se puede persistir Articulo sin un contexto de tenant activo en una petición autenticada");
                }
                this.idEmpresa = TenantContext.requireTenantId();
            }
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getIdEmpresa() {
        return idEmpresa;
    }

    public void setIdEmpresa(Long idEmpresa) {
        this.idEmpresa = idEmpresa;
    }

    public Long getEmpresaId() {
        return idEmpresa;
    }

    public void setEmpresaId(Long empresaId) {
        this.idEmpresa = empresaId;
    }

    public UnidadMedida getUnidadMedida() {
        return unidadMedida;
    }

    public void setUnidadMedida(UnidadMedida unidadMedida) {
        this.unidadMedida = unidadMedida;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public TipoArticulo getTipo() {
        return tipo;
    }

    public void setTipo(TipoArticulo tipo) {
        this.tipo = tipo;
    }

    public OrigenArticulo getOrigen() {
        return origen;
    }

    public void setOrigen(OrigenArticulo origen) {
        this.origen = origen;
    }

    public Integer getLeadTime() {
        return leadTime;
    }

    public void setLeadTime(Integer leadTime) {
        this.leadTime = leadTime;
    }

    public ClasificacionAbc getClasificacionAbc() {
        return clasificacionAbc;
    }

    public void setClasificacionAbc(ClasificacionAbc clasificacionAbc) {
        this.clasificacionAbc = clasificacionAbc;
    }

    public Integer getLowLevelCode() {
        return lowLevelCode;
    }

    public void setLowLevelCode(Integer lowLevelCode) {
        this.lowLevelCode = lowLevelCode;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public BigDecimal getConsumoAnual() {
        return consumoAnual;
    }

    public void setConsumoAnual(BigDecimal consumoAnual) {
        this.consumoAnual = consumoAnual;
    }

    public boolean isAbcManual() {
        return abcManual;
    }

    public boolean isControlaLote() {
        return controlaLote;
    }

    public void setControlaLote(boolean controlaLote) {
        this.controlaLote = controlaLote;
    }

    public void setAbcManual(boolean abcManual) {
        this.abcManual = abcManual;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(Instant creadoEn) {
        this.creadoEn = creadoEn;
    }
}
