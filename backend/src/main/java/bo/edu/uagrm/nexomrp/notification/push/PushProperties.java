package bo.edu.uagrm.nexomrp.notification.push;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Avisos push con Firebase Cloud Messaging (HU-46).
 *
 * @param proyecto    proyecto de Firebase (el mismo de Google Cloud). Vacío: los avisos push quedan apagados.
 * @param tokenAcceso token OAuth para desarrollo ({@code gcloud auth print-access-token}); en Cloud Run se deja
 *                    vacío y se usa la cuenta de servicio del servidor de metadatos, igual que Cloud Storage.
 */
@ConfigurationProperties(prefix = "app.push")
public record PushProperties(
        @DefaultValue("") String proyecto,
        @DefaultValue("") String tokenAcceso) {
}
