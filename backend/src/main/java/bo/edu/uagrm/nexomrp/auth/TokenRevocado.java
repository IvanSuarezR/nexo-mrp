package bo.edu.uagrm.nexomrp.auth;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "token_revocado")
public class TokenRevocado {

    @Id
    @Column(name = "jti", length = 64)
    private String jti;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    protected TokenRevocado() {
    }

    public TokenRevocado(String jti, Instant expiraEn) {
        this.jti = jti;
        this.expiraEn = expiraEn;
    }

    public String getJti() {
        return jti;
    }

    public Instant getExpiraEn() {
        return expiraEn;
    }
}
