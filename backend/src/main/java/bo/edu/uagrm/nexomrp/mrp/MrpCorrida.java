package bo.edu.uagrm.nexomrp.mrp;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "mrp_corrida")
public class MrpCorrida {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_corrida")
    private Long id;

    @org.hibernate.annotations.TenantId
    @Column(name = "id_empresa", nullable = false)
    private Long empresaId;

    @Column(name = "codigo", nullable = false, length = 50)
    private String codigo;

    @Column(name = "fecha_ejecucion")
    private Instant fechaEjecucion;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private TipoCorrida tipo = TipoCorrida.OFICIAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoCorrida estado = EstadoCorrida.COMPLETADA;

    @Column(name = "observaciones", columnDefinition = "TEXT")
    private String observaciones;

    public MrpCorrida() {
    }

    public MrpCorrida(Long empresaId, String codigo, TipoCorrida tipo, EstadoCorrida estado, String observaciones) {
        this.empresaId = empresaId;
        this.codigo = codigo;
        this.tipo = tipo != null ? tipo : TipoCorrida.OFICIAL;
        this.estado = estado != null ? estado : EstadoCorrida.COMPLETADA;
        this.observaciones = observaciones;
    }

    @PrePersist
    void onCreate() {
        if (fechaEjecucion == null) {
            fechaEjecucion = Instant.now();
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

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public Instant getFechaEjecucion() {
        return fechaEjecucion;
    }

    public void setFechaEjecucion(Instant fechaEjecucion) {
        this.fechaEjecucion = fechaEjecucion;
    }

    public TipoCorrida getTipo() {
        return tipo;
    }

    public void setTipo(TipoCorrida tipo) {
        this.tipo = tipo;
    }

    public EstadoCorrida getEstado() {
        return estado;
    }

    public void setEstado(EstadoCorrida estado) {
        this.estado = estado;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
    }
}
