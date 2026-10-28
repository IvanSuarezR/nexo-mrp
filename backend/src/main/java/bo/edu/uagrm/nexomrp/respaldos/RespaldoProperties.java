package bo.edu.uagrm.nexomrp.respaldos;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param bucket           bucket (o carpeta local) de los respaldos.
 * @param prefijo          carpeta inicial dentro del bucket.
 * @param tokenProgramador token que debe enviar Cloud Scheduler en {@code X-Programador-Token} para
 *                         disparar los respaldos automáticos; vacío desactiva ese endpoint.
 */
@ConfigurationProperties(prefix = "app.respaldos")
public record RespaldoProperties(
        @DefaultValue("nexomrp-respaldos") String bucket,
        @DefaultValue("") String prefijo,
        @DefaultValue("") String tokenProgramador) {
}
