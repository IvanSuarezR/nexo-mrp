package bo.edu.uagrm.nexomrp.saas.model;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Un ajuste de la plataforma (clave y valor) que el Super Admin cambia sin desplegar. */
@Entity
@Table(name = "plataforma_ajuste")
public class AjustePlataforma {

    @Id
    @Column(name = "clave", length = 60)
    private String clave;

    @Column(name = "valor", columnDefinition = "text")
    private String valor;

    @Column(name = "actualizado_en", nullable = false)
    private OffsetDateTime actualizadoEn;

    @Column(name = "actualizado_por", length = 150)
    private String actualizadoPor;

    protected AjustePlataforma() {
    }

    public AjustePlataforma(String clave) {
        this.clave = clave;
    }

    public String getValor() {
        return valor;
    }

    public void actualizar(String valor, String usuario) {
        this.valor = valor;
        this.actualizadoPor = usuario;
        this.actualizadoEn = OffsetDateTime.now(ZoneOffset.UTC);
    }
}
