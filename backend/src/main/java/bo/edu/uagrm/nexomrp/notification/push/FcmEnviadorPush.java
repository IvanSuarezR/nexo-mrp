package bo.edu.uagrm.nexomrp.notification.push;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Firebase Cloud Messaging por su API HTTP v1. En Cloud Run el token sale del servidor de metadatos con la
 * cuenta de servicio del backend (igual que Cloud Storage); en desarrollo se pasa uno de
 * {@code gcloud auth print-access-token} en {@code PUSH_TOKEN_ACCESO}.
 */
@Component
public class FcmEnviadorPush implements EnviadorPush {

    private static final Logger LOGGER = LoggerFactory.getLogger(FcmEnviadorPush.class);
    private static final String METADATOS =
            "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token";
    /** Canal de Android que crea la app; con prioridad alta el aviso suena y aparece arriba. */
    static final String CANAL_ANDROID = "nexomrp_alertas";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final JsonMapper json;
    private final String proyecto;
    private final String tokenFijo;
    private String token;
    private Instant expiraToken = Instant.EPOCH;

    public FcmEnviadorPush(PushProperties propiedades, JsonMapper json) {
        this.json = json;
        this.proyecto = propiedades.proyecto() == null ? "" : propiedades.proyecto().trim();
        this.tokenFijo = propiedades.tokenAcceso() == null || propiedades.tokenAcceso().isBlank()
                ? null : propiedades.tokenAcceso().trim();
        if (proyecto.isEmpty()) {
            LOGGER.info("Avisos push apagados: falta FCM_PROYECTO. Las alertas siguen en la web y en la app.");
        } else {
            LOGGER.info("Avisos push con Firebase Cloud Messaging en el proyecto {}", proyecto);
        }
    }

    @Override
    public boolean activo() {
        return !proyecto.isEmpty();
    }

    @Override
    public Resultado enviar(String tokenDispositivo, MensajePush mensaje) {
        if (!activo()) {
            return Resultado.ERROR;
        }
        try {
            HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create(
                            "https://fcm.googleapis.com/v1/projects/" + proyecto + "/messages:send"))
                    .header("Authorization", "Bearer " + token())
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .timeout(Duration.ofSeconds(15))
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpo(tokenDispositivo, mensaje)));
            if (tokenFijo != null) {
                // Con el token de una persona (gcloud), Google cobra la cuota al proyecto que se indica aquí.
                peticion.header("x-goog-user-project", proyecto);
            }
            HttpResponse<String> respuesta = http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
            int estado = respuesta.statusCode();
            if (estado / 100 == 2) {
                return Resultado.ENVIADO;
            }
            if (tokenInvalido(estado, respuesta.body())) {
                return Resultado.TOKEN_INVALIDO;
            }
            if (estado == 401) {
                synchronized (this) {
                    token = null;
                }
            }
            LOGGER.warn("Firebase respondió {} al enviar un aviso: {}", estado, resumen(respuesta.body()));
            return Resultado.ERROR;
        } catch (IOException e) {
            LOGGER.warn("Sin conexión con Firebase al enviar un aviso: {}", e.getMessage());
            return Resultado.ERROR;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Resultado.ERROR;
        }
    }

    /** Mensaje con notificación (la muestra Android aunque la app esté cerrada) y datos para abrir la pantalla. */
    String cuerpo(String tokenDispositivo, MensajePush mensaje) {
        Map<String, Object> notificacion = new LinkedHashMap<>();
        notificacion.put("title", recortar(mensaje.titulo(), 120));
        notificacion.put("body", recortar(mensaje.cuerpo(), 400));
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("ruta", mensaje.ruta() == null ? "/notificaciones" : mensaje.ruta());
        Map<String, Object> android = new LinkedHashMap<>();
        android.put("priority", mensaje.critico() ? "HIGH" : "NORMAL");
        android.put("notification", Map.of("channel_id", CANAL_ANDROID, "tag", recortar(mensaje.titulo(), 60)));
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("token", tokenDispositivo);
        message.put("notification", notificacion);
        message.put("data", datos);
        message.put("android", android);
        return json.writeValueAsString(Map.of("message", message));
    }

    /**
     * El teléfono ya no recibe con ese token: 404 {@code UNREGISTERED} o 400 por token mal formado. Un 404 sin ese
     * código (por ejemplo, un proyecto sin Firebase) no borra nada: es un problema del servidor, no del teléfono.
     */
    static boolean tokenInvalido(int estado, String cuerpo) {
        String texto = cuerpo == null ? "" : cuerpo;
        if (estado == 404) {
            return texto.contains("UNREGISTERED");
        }
        return estado == 400 && (texto.contains("UNREGISTERED")
                || texto.contains("registration token is not a valid"));
    }

    private synchronized String token() throws IOException, InterruptedException {
        if (tokenFijo != null) {
            return tokenFijo;
        }
        if (token == null || Instant.now().isAfter(expiraToken)) {
            HttpResponse<String> respuesta = http.send(HttpRequest.newBuilder(URI.create(METADATOS))
                    .header("Metadata-Flavor", "Google").GET().build(), HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() != 200) {
                throw new IOException("El servidor de metadatos respondió " + respuesta.statusCode());
            }
            JsonNode datos = json.readTree(respuesta.body());
            token = datos.path("access_token").asString();
            expiraToken = Instant.now().plusSeconds(Math.max(60, datos.path("expires_in").asLong(300) - 60));
        }
        return token;
    }

    private static String recortar(String texto, int maximo) {
        if (texto == null) {
            return "";
        }
        return texto.length() <= maximo ? texto : texto.substring(0, maximo - 1) + "…";
    }

    private static String resumen(String cuerpo) {
        return cuerpo == null ? "" : cuerpo.substring(0, Math.min(300, cuerpo.length()));
    }
}
