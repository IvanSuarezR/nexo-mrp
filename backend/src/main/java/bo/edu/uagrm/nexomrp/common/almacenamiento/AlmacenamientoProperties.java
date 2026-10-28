package bo.edu.uagrm.nexomrp.common.almacenamiento;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param proveedor      {@code local} (disco) o {@code gcs} (Google Cloud Storage).
 * @param directorioLocal raíz de los "buckets" cuando el proveedor es local.
 * @param gcsTokenAcceso token OAuth para desarrollo ({@code gcloud auth print-access-token}); en Cloud
 *                       Run se deja vacío y se usa la cuenta de servicio del servidor de metadatos.
 */
@ConfigurationProperties(prefix = "app.almacenamiento")
public record AlmacenamientoProperties(
        @DefaultValue("local") String proveedor,
        @DefaultValue("data/almacenamiento") String directorioLocal,
        String gcsTokenAcceso) {
}
