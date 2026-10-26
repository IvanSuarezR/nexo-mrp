package bo.edu.uagrm.nexomrp.saas.model;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "saas_pago_auditoria")
public class PagoAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_auditoria")
    private Long id;

    @Column(name = "id_empresa", nullable = false)
    private Long idEmpresa;

    @Column(name = "id_suscripcion", nullable = false)
    private Long idSuscripcion;

    @Column(name = "id_solicitud_upgrade")
    private Long idSolicitudUpgrade;

    @Column(name = "id_usuario")
    private Long idUsuario;

    @Column(name = "ip_origen", nullable = false, length = 45)
    private String ipOrigen;

    @Column(name = "accion", nullable = false, length = 20)
    private String accion;

    @Column(name = "estado_anterior", nullable = false, length = 30)
    private String estadoAnterior;

    @Column(name = "estado_nuevo", nullable = false, length = 30)
    private String estadoNuevo;

    @Column(name = "estado_pago_anterior", length = 30)
    private String estadoPagoAnterior;

    @Column(name = "estado_pago_nuevo", length = 30)
    private String estadoPagoNuevo;

    @Column(name = "motivo", length = 500)
    private String motivo;

    @Column(name = "fecha_utc", nullable = false)
    private OffsetDateTime fechaUtc = OffsetDateTime.now(ZoneOffset.UTC);

    public PagoAuditoria() {
    }

    public PagoAuditoria(
            Long idEmpresa,
            Long idSuscripcion,
            Long idUsuario,
            String ipOrigen,
            String accion,
            String estadoAnterior,
            String estadoNuevo,
            String estadoPagoAnterior,
            String estadoPagoNuevo,
            String motivo) {
        this(idEmpresa, idSuscripcion, null, idUsuario, ipOrigen, accion,
                estadoAnterior, estadoNuevo, estadoPagoAnterior, estadoPagoNuevo, motivo);
    }

    public PagoAuditoria(
            Long idEmpresa,
            Long idSuscripcion,
            Long idSolicitudUpgrade,
            Long idUsuario,
            String ipOrigen,
            String accion,
            String estadoAnterior,
            String estadoNuevo,
            String estadoPagoAnterior,
            String estadoPagoNuevo,
            String motivo) {
        this.idEmpresa = idEmpresa;
        this.idSuscripcion = idSuscripcion;
        this.idSolicitudUpgrade = idSolicitudUpgrade;
        this.idUsuario = idUsuario;
        this.ipOrigen = ipOrigen;
        this.accion = accion;
        this.estadoAnterior = estadoAnterior;
        this.estadoNuevo = estadoNuevo;
        this.estadoPagoAnterior = estadoPagoAnterior;
        this.estadoPagoNuevo = estadoPagoNuevo;
        this.motivo = motivo;
    }

    public Long getId() {
        return id;
    }

    public Long getIdEmpresa() {
        return idEmpresa;
    }

    public Long getIdSuscripcion() {
        return idSuscripcion;
    }

    public Long getIdSolicitudUpgrade() {
        return idSolicitudUpgrade;
    }

    public Long getIdUsuario() {
        return idUsuario;
    }

    public String getIpOrigen() {
        return ipOrigen;
    }

    public String getAccion() {
        return accion;
    }

    public String getEstadoAnterior() {
        return estadoAnterior;
    }

    public String getEstadoNuevo() {
        return estadoNuevo;
    }

    public String getEstadoPagoAnterior() {
        return estadoPagoAnterior;
    }

    public String getEstadoPagoNuevo() {
        return estadoPagoNuevo;
    }

    public String getMotivo() {
        return motivo;
    }

    public OffsetDateTime getFechaUtc() {
        return fechaUtc;
    }
}
