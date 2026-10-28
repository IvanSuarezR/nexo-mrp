package bo.edu.uagrm.nexomrp.auditoria;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param clave            clave AES-256 en Base64 para cifrar los archivos de la bitácora. Sin clave
 *                         la bitácora sigue en la base de datos, pero no se escriben archivos.
 * @param bucket           bucket (o carpeta local) de los archivos cifrados.
 * @param intervaloVolcado cada cuánto se escriben al bucket los registros pendientes.
 * @param prefijo          carpeta inicial dentro del bucket, p. ej. para separar pruebas de producción.
 */
@ConfigurationProperties(prefix = "app.auditoria")
public record AuditoriaProperties(
        String clave,
        @DefaultValue("nexomrp-bitacora") String bucket,
        @DefaultValue("PT30S") Duration intervaloVolcado,
        @DefaultValue("") String prefijo) {
}
