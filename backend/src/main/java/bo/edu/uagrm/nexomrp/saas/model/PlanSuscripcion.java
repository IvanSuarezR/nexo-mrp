package bo.edu.uagrm.nexomrp.saas.model;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "plan_suscripcion")
public class PlanSuscripcion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_plan")
    private Long id;

    @Column(name = "nombre", nullable = false, unique = true, length = 50)
    private String nombre;

    @Column(name = "descripcion", length = 300)
    private String descripcion;

    /** {@code false}: retirado del catálogo; las empresas que ya lo tienen lo conservan. */
    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "max_usuarios")
    private Integer maxUsuarios;

    @Column(name = "max_articulos")
    private Integer maxArticulos;

    @Column(name = "max_almacenes")
    private Integer maxAlmacenes;

    @Column(name = "backups_automaticos", nullable = false)
    private boolean backupsAutomaticos = false;

    @Column(name = "reportes_voz_ia", nullable = false)
    private boolean reportesVozIa = false;

    @Column(name = "precio_mensual", nullable = false, precision = 10, scale = 2)
    private BigDecimal precioMensual = BigDecimal.ZERO;

    @Column(name = "precio_anual", precision = 10, scale = 2)
    private BigDecimal precioAnual = BigDecimal.ZERO;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "plan_modulo", joinColumns = @JoinColumn(name = "id_plan"))
    @Column(name = "modulo", length = 50, nullable = false)
    private Set<String> modulos = new HashSet<>();

    public PlanSuscripcion() {
    }

    public PlanSuscripcion(String nombre, Integer maxUsuarios, Integer maxArticulos, Integer maxAlmacenes,
            boolean backupsAutomaticos, boolean reportesVozIa, BigDecimal precioMensual) {
        this(nombre, maxUsuarios, maxArticulos, maxAlmacenes, backupsAutomaticos, reportesVozIa, precioMensual, BigDecimal.ZERO);
    }

    public PlanSuscripcion(String nombre, Integer maxUsuarios, Integer maxArticulos, Integer maxAlmacenes,
            boolean backupsAutomaticos, boolean reportesVozIa, BigDecimal precioMensual, BigDecimal precioAnual) {
        this.nombre = nombre;
        this.maxUsuarios = maxUsuarios;
        this.maxArticulos = maxArticulos;
        this.maxAlmacenes = maxAlmacenes;
        this.backupsAutomaticos = backupsAutomaticos;
        this.reportesVozIa = reportesVozIa;
        this.precioMensual = precioMensual;
        this.precioAnual = precioAnual != null ? precioAnual : BigDecimal.ZERO;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    /** Como lo lee una persona: BASICO → Básico, CORPORATIVO_PLUS → Corporativo plus. */
    public String getNombreLegible() {
        String limpio = nombre == null ? "" : nombre.trim().replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
        if ("basico".equals(limpio)) {
            return "Básico";
        }
        return limpio.isEmpty() ? limpio : Character.toUpperCase(limpio.charAt(0)) + limpio.substring(1);
    }

    /** Un plan sin precio: no pide pago y no vence. */
    public boolean esGratis() {
        return precioMensual == null || precioMensual.signum() == 0;
    }

    public Integer getMaxUsuarios() {
        return maxUsuarios;
    }

    public void setMaxUsuarios(Integer maxUsuarios) {
        this.maxUsuarios = maxUsuarios;
    }

    public Integer getMaxArticulos() {
        return maxArticulos;
    }

    public void setMaxArticulos(Integer maxArticulos) {
        this.maxArticulos = maxArticulos;
    }

    public Integer getMaxAlmacenes() {
        return maxAlmacenes;
    }

    public void setMaxAlmacenes(Integer maxAlmacenes) {
        this.maxAlmacenes = maxAlmacenes;
    }

    public boolean isBackupsAutomaticos() {
        return backupsAutomaticos;
    }

    public void setBackupsAutomaticos(boolean backupsAutomaticos) {
        this.backupsAutomaticos = backupsAutomaticos;
    }

    public boolean isReportesVozIa() {
        return reportesVozIa;
    }

    public void setReportesVozIa(boolean reportesVozIa) {
        this.reportesVozIa = reportesVozIa;
    }

    public BigDecimal getPrecioMensual() {
        return precioMensual;
    }

    public void setPrecioMensual(BigDecimal precioMensual) {
        this.precioMensual = precioMensual;
    }

    public BigDecimal getPrecioAnual() {
        return precioAnual;
    }

    public void setPrecioAnual(BigDecimal precioAnual) {
        this.precioAnual = precioAnual;
    }

    public Set<String> getModulos() {
        return modulos;
    }

    public void setModulos(Set<String> modulos) {
        if (this.modulos == null) {
            this.modulos = new HashSet<>();
        }
        this.modulos.clear();
        if (modulos != null) {
            this.modulos.addAll(modulos);
        }
    }
}
