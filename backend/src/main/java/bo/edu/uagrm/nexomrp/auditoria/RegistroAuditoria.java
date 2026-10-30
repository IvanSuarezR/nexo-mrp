package bo.edu.uagrm.nexomrp.auditoria;

import java.time.Instant;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Registro de la caja negra (HU-50). Inmutable: Hibernate nunca lo actualiza y en PostgreSQL un
 * disparador rechaza UPDATE, DELETE y TRUNCATE. Cada registro se enlaza con el anterior de su cadena
 * (una por empresa y otra para la plataforma) mediante {@link #getHashAnterior()}.
 */
@Entity
@Immutable
@Table(name = "bitacora_auditoria")
public class RegistroAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_registro")
    private Long id;

    @Column(name = "id_empresa")
    private Long idEmpresa;

    @Column(name = "usuario", length = 150)
    private String usuario;

    @Column(name = "fecha", nullable = false)
    private Instant fecha;

    @Column(name = "ip", nullable = false, length = 45)
    private String ip;

    @Column(name = "agente", length = 255)
    private String agente;

    @Column(name = "metodo", nullable = false, length = 10)
    private String metodo;

    @Column(name = "ruta", nullable = false, length = 255)
    private String ruta;

    @Column(name = "operacion", nullable = false, length = 40)
    private String operacion;

    @Column(name = "accion", length = 150)
    private String accion;

    @Column(name = "entidad", length = 80)
    private String entidad;

    @Column(name = "id_entidad", length = 80)
    private String idEntidad;

    @Column(name = "resultado", nullable = false)
    private int resultado;

    @Column(name = "datos", columnDefinition = "text")
    private String datos;

    @Column(name = "hash_anterior", nullable = false, length = 64)
    private String hashAnterior;

    @Column(name = "hash", nullable = false, length = 64, unique = true)
    private String hash;

    protected RegistroAuditoria() {
    }

    RegistroAuditoria(EventoAuditoria evento, String hashAnterior, String hash) {
        this.idEmpresa = evento.idEmpresa();
        this.usuario = evento.usuario();
        this.fecha = evento.fecha();
        this.ip = evento.ip();
        this.agente = evento.agente();
        this.metodo = evento.metodo();
        this.ruta = evento.ruta();
        this.operacion = evento.operacion();
        this.accion = evento.accion();
        this.entidad = evento.entidad();
        this.idEntidad = evento.idEntidad();
        this.resultado = evento.resultado();
        this.datos = evento.datos();
        this.hashAnterior = hashAnterior;
        this.hash = hash;
    }

    /** Datos del registro tal como se encadenaron, para volver a calcular su hash. */
    EventoAuditoria comoEvento() {
        return new EventoAuditoria(idEmpresa, usuario, fecha, ip, agente, metodo, ruta, operacion, accion,
                entidad, idEntidad, resultado, datos);
    }

    public Long getId() {
        return id;
    }

    public Long getIdEmpresa() {
        return idEmpresa;
    }

    public String getUsuario() {
        return usuario;
    }

    public Instant getFecha() {
        return fecha;
    }

    public String getIp() {
        return ip;
    }

    public String getAgente() {
        return agente;
    }

    public String getMetodo() {
        return metodo;
    }

    public String getRuta() {
        return ruta;
    }

    public String getOperacion() {
        return operacion;
    }

    public String getAccion() {
        return accion;
    }

    public String getEntidad() {
        return entidad;
    }

    public String getIdEntidad() {
        return idEntidad;
    }

    public int getResultado() {
        return resultado;
    }

    public String getDatos() {
        return datos;
    }

    public String getHashAnterior() {
        return hashAnterior;
    }

    public String getHash() {
        return hash;
    }
}
