package bo.edu.uagrm.nexomrp.auth;

import java.time.Instant;

import bo.edu.uagrm.nexomrp.security.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "password_recovery_token")
public class PasswordRecoveryToken {

    @Id
    @Column(name = "id_usuario")
    private Long idUsuario;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(name = "codigo_hash", nullable = false, length = 64)
    private String codigoHash;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    @Column(name = "consumido_en")
    private Instant consumidoEn;

    @Column(name = "intentos", nullable = false)
    private int intentos;

    @Column(name = "ultimo_envio_en", nullable = false)
    private Instant ultimoEnvioEn;

    protected PasswordRecoveryToken() {}

    public PasswordRecoveryToken(String codigoHash, Usuario usuario, Instant ahora, Instant expiraEn) {
        this.codigoHash = codigoHash;
        this.usuario = usuario;
        this.creadoEn = ahora;
        this.ultimoEnvioEn = ahora;
        this.expiraEn = expiraEn;
        this.intentos = 0;
    }

    public Long getIdUsuario() { return idUsuario; }
    public Usuario getUsuario() { return usuario; }
    public String getCodigoHash() { return codigoHash; }
    public Instant getCreadoEn() { return creadoEn; }
    public Instant getExpiraEn() { return expiraEn; }
    public Instant getConsumidoEn() { return consumidoEn; }
    public int getIntentos() { return intentos; }
    public Instant getUltimoEnvioEn() { return ultimoEnvioEn; }

    public void reemplazarCodigo(String hash, Instant ahora, Instant expira) {
        this.codigoHash = hash;
        this.creadoEn = ahora;
        this.ultimoEnvioEn = ahora;
        this.expiraEn = expira;
        this.consumidoEn = null;
        this.intentos = 0;
    }
}
