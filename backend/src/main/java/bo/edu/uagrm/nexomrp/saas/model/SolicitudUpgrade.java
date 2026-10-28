package bo.edu.uagrm.nexomrp.saas.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "solicitud_upgrade",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_solicitud_upgrade_referencia_pago",
                columnNames = "referencia_pago"))
public class SolicitudUpgrade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_solicitud_upgrade")
    private Long id;

    @Column(name = "id_empresa", nullable = false)
    private Long idEmpresa;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_plan_solicitado", nullable = false)
    private PlanSuscripcion planSolicitado;

    @Column(name = "periodicidad", nullable = false, length = 20)
    private String periodicidad;

    @Column(name = "monto", nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(name = "metodo_pago", nullable = false, length = 20)
    private String metodoPago;

    @Column(name = "referencia_pago", nullable = false, length = 60)
    private String referenciaPago;

    @Column(name = "estado", nullable = false, length = 30)
    private String estado = "PENDIENTE_VERIFICACION";

    @Column(name = "fecha_solicitud", nullable = false)
    private OffsetDateTime fechaSolicitud = OffsetDateTime.now(ZoneOffset.UTC);

    @Column(name = "fecha_resolucion")
    private OffsetDateTime fechaResolucion;

    @Column(name = "motivo_rechazo", length = 500)
    private String motivoRechazo;

    public SolicitudUpgrade() {
    }

    public SolicitudUpgrade(
            Long idEmpresa,
            PlanSuscripcion planSolicitado,
            String periodicidad,
            BigDecimal monto,
            String metodoPago,
            String referenciaPago) {
        this.idEmpresa = idEmpresa;
        this.planSolicitado = planSolicitado;
        this.periodicidad = periodicidad;
        this.monto = monto;
        this.metodoPago = metodoPago;
        this.referenciaPago = referenciaPago;
    }

    public Long getId() {
        return id;
    }

    public Long getIdEmpresa() {
        return idEmpresa;
    }

    public PlanSuscripcion getPlanSolicitado() {
        return planSolicitado;
    }

    public String getPeriodicidad() {
        return periodicidad;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public String getMetodoPago() {
        return metodoPago;
    }

    public String getReferenciaPago() {
        return referenciaPago;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public OffsetDateTime getFechaSolicitud() {
        return fechaSolicitud;
    }

    public OffsetDateTime getFechaResolucion() {
        return fechaResolucion;
    }

    public void setFechaResolucion(OffsetDateTime fechaResolucion) {
        this.fechaResolucion = fechaResolucion;
    }

    public String getMotivoRechazo() {
        return motivoRechazo;
    }

    public void setMotivoRechazo(String motivoRechazo) {
        this.motivoRechazo = motivoRechazo;
    }
}
