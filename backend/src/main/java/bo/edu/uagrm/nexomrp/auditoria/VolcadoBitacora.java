package bo.edu.uagrm.nexomrp.auditoria;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Último registro de cada cadena ya copiado a los archivos cifrados. Se bloquea con SELECT ... FOR
 * UPDATE al copiar, así dos instancias del backend no escriben el mismo tramo.
 */
@Entity
@Table(name = "bitacora_volcado")
public class VolcadoBitacora {

    @Id
    @Column(name = "clave", length = 40)
    private String clave;

    @Column(name = "ultimo_id", nullable = false)
    private long ultimoId;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected VolcadoBitacora() {
    }

    VolcadoBitacora(String clave) {
        this.clave = clave;
        this.ultimoId = 0;
        this.actualizadoEn = Instant.now();
    }

    long getUltimoId() {
        return ultimoId;
    }

    void avanzar(long ultimoId) {
        this.ultimoId = ultimoId;
        this.actualizadoEn = Instant.now();
    }
}
