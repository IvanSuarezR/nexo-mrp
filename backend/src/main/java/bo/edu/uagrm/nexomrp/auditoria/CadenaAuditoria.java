package bo.edu.uagrm.nexomrp.auditoria;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Cabeza de cada cadena de la bitácora. Se bloquea con SELECT ... FOR UPDATE al registrar, así dos
 * instancias del backend no pueden enlazar dos registros al mismo anterior.
 */
@Entity
@Table(name = "bitacora_cadena")
public class CadenaAuditoria {

    /** Hash de partida de toda cadena. */
    public static final String GENESIS = "0".repeat(64);

    @Id
    @Column(name = "clave", length = 40)
    private String clave;

    @Column(name = "ultimo_hash", nullable = false, length = 64)
    private String ultimoHash;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected CadenaAuditoria() {
    }

    CadenaAuditoria(String clave) {
        this.clave = clave;
        this.ultimoHash = GENESIS;
        this.actualizadoEn = Instant.now();
    }

    /** Clave de la cadena: una por empresa y una para la plataforma. */
    static String claveDe(Long idEmpresa) {
        return idEmpresa == null ? "PLATAFORMA" : "EMPRESA-" + idEmpresa;
    }

    /** Empresa de una clave de cadena; null para la plataforma. */
    static Long idEmpresaDe(String clave) {
        return clave.startsWith("EMPRESA-") ? Long.valueOf(clave.substring("EMPRESA-".length())) : null;
    }

    void avanzar(String hash) {
        this.ultimoHash = hash;
        this.actualizadoEn = Instant.now();
    }

    public String getClave() {
        return clave;
    }

    public String getUltimoHash() {
        return ultimoHash;
    }
}
