package bo.edu.uagrm.nexomrp.auth;

import java.time.Instant;

import bo.edu.uagrm.nexomrp.security.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "password_recovery_token")
public class PasswordRecoveryToken {

    @Id
    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    @Column(name = "consumido_en")
    private Instant consumidoEn;

    protected PasswordRecoveryToken() {
    }

    public PasswordRecoveryToken(String tokenHash, Usuario usuario, Instant creadoEn, Instant expiraEn) {
        this.tokenHash = tokenHash;
        this.usuario = usuario;
        this.creadoEn = creadoEn;
        this.expiraEn = expiraEn;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Instant getExpiraEn() {
        return expiraEn;
    }

    public Instant getConsumidoEn() {
        return consumidoEn;
    }
}
