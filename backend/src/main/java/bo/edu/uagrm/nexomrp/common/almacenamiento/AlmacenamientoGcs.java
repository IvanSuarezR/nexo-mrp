package bo.edu.uagrm.nexomrp.common.almacenamiento;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Google Cloud Storage por su API JSON. En Cloud Run el token sale del servidor de metadatos con la
 * cuenta de servicio del servicio; en desarrollo se puede pasar un token de {@code gcloud}.
 */
public class AlmacenamientoGcs implements AlmacenamientoObjetos {

    private static final String API = "https://storage.googleapis.com/storage/v1/b/";
    private static final String SUBIDA = "https://storage.googleapis.com/upload/storage/v1/b/";
    private static final String METADATOS =
            "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final JsonMapper json;
    private final String tokenFijo;
    private String token;
    private Instant expiraToken = Instant.EPOCH;

    public AlmacenamientoGcs(JsonMapper json, String tokenFijo) {
        this.json = json;
        this.tokenFijo = tokenFijo == null || tokenFijo.isBlank() ? null : tokenFijo.trim();
    }

    @Override
    public void guardar(String bucket, String nombre, byte[] contenido, String tipoContenido) {
        URI uri = URI.create(SUBIDA + bucket + "/o?uploadType=media&name=" + codificar(nombre));
        enviar(HttpRequest.newBuilder(uri)
                .header("Content-Type", tipoContenido == null ? "application/octet-stream" : tipoContenido)
                .POST(HttpRequest.BodyPublishers.ofByteArray(contenido)), "guardar " + nombre);
    }

    @Override
    public byte[] leer(String bucket, String nombre) {
        URI uri = URI.create(API + bucket + "/o/" + codificar(nombre) + "?alt=media");
        return enviar(HttpRequest.newBuilder(uri).GET(), "leer " + nombre);
    }

    @Override
    public List<ObjetoAlmacenado> listar(String bucket, String prefijo) {
        List<ObjetoAlmacenado> objetos = new ArrayList<>();
        String pagina = null;
        do {
            String url = API + bucket + "/o?prefix=" + codificar(prefijo)
                    + (pagina != null ? "&pageToken=" + codificar(pagina) : "");
            JsonNode respuesta = json.readTree(enviar(HttpRequest.newBuilder(URI.create(url)).GET(), "listar " + prefijo));
            for (JsonNode item : respuesta.path("items")) {
                objetos.add(new ObjetoAlmacenado(
                        item.path("name").asString(),
                        Long.parseLong(item.path("size").asString("0")),
                        Instant.parse(item.path("updated").asString(Instant.EPOCH.toString()))));
            }
            pagina = respuesta.hasNonNull("nextPageToken") ? respuesta.path("nextPageToken").asString() : null;
        } while (pagina != null);
        objetos.sort((a, b) -> a.nombre().compareTo(b.nombre()));
        return objetos;
    }

    @Override
    public void eliminar(String bucket, String nombre) {
        URI uri = URI.create(API + bucket + "/o/" + codificar(nombre));
        enviar(HttpRequest.newBuilder(uri).DELETE(), "eliminar " + nombre);
    }

    private byte[] enviar(HttpRequest.Builder peticion, String accion) {
        try {
            HttpResponse<byte[]> respuesta = http.send(
                    peticion.header("Authorization", "Bearer " + token()).timeout(Duration.ofSeconds(60)).build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (respuesta.statusCode() / 100 != 2) {
                throw new IllegalStateException("Cloud Storage respondió " + respuesta.statusCode() + " al "
                        + accion + ": " + new String(respuesta.body(), StandardCharsets.UTF_8));
            }
            return respuesta.body();
        } catch (IOException e) {
            throw new IllegalStateException("Sin conexión con Cloud Storage al " + accion, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Operación interrumpida al " + accion, e);
        }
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
            JsonNode cuerpo = json.readTree(respuesta.body());
            token = cuerpo.path("access_token").asString();
            expiraToken = Instant.now().plusSeconds(Math.max(60, cuerpo.path("expires_in").asLong(300) - 60));
        }
        return token;
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
