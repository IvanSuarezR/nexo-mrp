package bo.edu.uagrm.nexomrp.mrp;

import java.time.Instant;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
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
@Table(name = "mensaje_excepcion_mrp")
public class MensajeExcepcionMrp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_mensaje")
    private Long id;

    @org.hibernate.annotations.TenantId
    @Column(name = "id_empresa", nullable = false)
    private Long empresaId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_corrida")
    private MrpCorrida corrida;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @Column(name = "tipo_excepcion", nullable = false, length = 50)
    private String tipoExcepcion;

    @Enumerated(EnumType.STRING)
    @Column(name = "severidad", nullable = false, length = 20, columnDefinition = "VARCHAR(20) DEFAULT 'ADVERTENCIA'")
    private SeveridadExcepcionMrp severidad = SeveridadExcepcionMrp.ADVERTENCIA;

    @Column(name = "descripcion", nullable = false, columnDefinition = "TEXT")
    private String descripcion;

    @Column(name = "fecha_generacion")
    private Instant fechaGeneracion;

    @Column(name = "resuelto", nullable = false)
    private boolean resuelto = false;

    public MensajeExcepcionMrp() {
    }

    public MensajeExcepcionMrp(Long empresaId, MrpCorrida corrida, Articulo articulo, String tipoExcepcion,
            SeveridadExcepcionMrp severidad, String descripcion) {
        this.empresaId = empresaId;
        this.corrida = corrida;
        this.articulo = articulo;
        this.tipoExcepcion = tipoExcepcion;
        this.severidad = severidad;
        this.descripcion = descripcion;
    }

    @PrePersist
    void onCreate() {
        if (fechaGeneracion == null) {
            fechaGeneracion = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public void setEmpresaId(Long empresaId) {
        this.empresaId = empresaId;
    }

    public MrpCorrida getCorrida() {
        return corrida;
    }

    public void setCorrida(MrpCorrida corrida) {
        this.corrida = corrida;
    }

    public Articulo getArticulo() {
        return articulo;
    }

    public void setArticulo(Articulo articulo) {
        this.articulo = articulo;
    }

    public String getTipoExcepcion() {
        return tipoExcepcion;
    }

    public void setTipoExcepcion(String tipoExcepcion) {
        this.tipoExcepcion = tipoExcepcion;
    }

    public SeveridadExcepcionMrp getSeveridad() {
        return severidad;
    }

    public void setSeveridad(SeveridadExcepcionMrp severidad) {
        this.severidad = severidad;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public Instant getFechaGeneracion() {
        return fechaGeneracion;
    }

    public void setFechaGeneracion(Instant fechaGeneracion) {
        this.fechaGeneracion = fechaGeneracion;
    }

    public boolean isResuelto() {
        return resuelto;
    }

    public void setResuelto(boolean resuelto) {
        this.resuelto = resuelto;
    }
}
