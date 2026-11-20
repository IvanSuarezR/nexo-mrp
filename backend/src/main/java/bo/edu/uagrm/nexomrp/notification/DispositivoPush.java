package bo.edu.uagrm.nexomrp.notification;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * Teléfono que recibe avisos push (HU-46). No extiende {@code TenantEntity}: el token es único en toda la
 * plataforma y un mismo teléfono puede pasar a otra cuenta, de esta u otra empresa; el registro se reasigna
 * en vez de chocar con una fila que el filtro de empresa no deja ver.
 */
@Entity
@Table(name = "dispositivo_push")
public class DispositivoPush {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_dispositivo")
    private Long id;

    /** Vacío para el Super Admin, que no pertenece a ninguna empresa (V66). */
    @Column(name = "id_empresa")
    private Long idEmpresa;

    @Column(name = "id_usuario", nullable = false)
    private Long idUsuario;

    @Column(name = "token", nullable = false, length = 512, unique = true)
    private String token;

    @Column(name = "plataforma", nullable = false, length = 20)
    private String plataforma;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected DispositivoPush() {
    }

    public DispositivoPush(Long idEmpresa, Long idUsuario, String token, String plataforma) {
        this.idEmpresa = idEmpresa;
        this.idUsuario = idUsuario;
        this.token = token;
        this.plataforma = plataforma;
    }

    @PrePersist
    void alCrear() {
        creadoEn = Instant.now();
        actualizadoEn = creadoEn;
    }

    @PreUpdate
    void alActualizar() {
        actualizadoEn = Instant.now();
    }

    /** El mismo teléfono inició sesión con otra cuenta: los avisos pasan a esa cuenta. */
    public void reasignar(Long idEmpresa, Long idUsuario, String plataforma) {
        this.idEmpresa = idEmpresa;
        this.idUsuario = idUsuario;
        this.plataforma = plataforma;
        this.actualizadoEn = Instant.now();
    }

    public Long getId() { return id; }
    public Long getIdEmpresa() { return idEmpresa; }
    public Long getIdUsuario() { return idUsuario; }
    public String getToken() { return token; }
    public String getPlataforma() { return plataforma; }
    public Instant getCreadoEn() { return creadoEn; }
    public Instant getActualizadoEn() { return actualizadoEn; }
}
