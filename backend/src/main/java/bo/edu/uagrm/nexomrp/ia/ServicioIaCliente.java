package bo.edu.uagrm.nexomrp.ia;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cliente del servicio de IA en Python (Sprint 3, {@code servicio-ia/}). Sin {@code ANALITICA_URL}, o si el servicio no
 * contesta en 15 s (por ejemplo, despertando en Cloud Run), responde {@link AlgoritmosLocales} con las mismas fórmulas.
 * Cada respuesta dice quién calculó: la pantalla lo muestra.
 */
@Component
public class ServicioIaCliente {

    private static final Logger LOGGER = LoggerFactory.getLogger(ServicioIaCliente.class);
    public static final String MOTOR_PYTHON = "Servicio de IA (Python)";
    public static final String MOTOR_LOCAL = "Cálculo local del servidor";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json;
    private final String url;

    public ServicioIaCliente(@Value("${app.ia.url:}") String url, JsonMapper json) {
        this.url = url == null ? "" : url.trim().replaceAll("/+$", "");
        this.json = json;
        LOGGER.info(this.url.isEmpty() ? "IA: sin ANALITICA_URL, se calcula en el servidor"
                : "IA: servicio de Python en {}", this.url);
    }

    public record Resultado<T>(T datos, String motor) {
    }

    public Resultado<Map<String, AlgoritmosLocales.Pronostico>> pronosticar(Map<String, double[]> series, int semanas) {
        if (!url.isEmpty()) {
            try {
                List<Map<String, Object>> lista = new ArrayList<>();
                series.forEach((clave, valores) -> lista.add(Map.of("clave", clave, "valores", valores)));
                JsonNode r = enviar("/pronostico", Map.of("series", lista, "semanas", semanas));
                Map<String, AlgoritmosLocales.Pronostico> datos = new LinkedHashMap<>();
                for (JsonNode s : r.path("series")) {
                    datos.put(s.path("clave").asString(), new AlgoritmosLocales.Pronostico(numeros(s.path("valores")),
                            numeros(s.path("inferior")), numeros(s.path("superior")), s.path("metodo").asString(),
                            s.hasNonNull("alfa") ? s.path("alfa").asDouble() : null,
                            s.hasNonNull("beta") ? s.path("beta").asDouble() : null,
                            s.hasNonNull("errorMedio") ? s.path("errorMedio").asDouble() : null));
                }
                return new Resultado<>(datos, MOTOR_PYTHON);
            } catch (Exception e) {
                LOGGER.warn("El servicio de IA no respondió el pronóstico; se calcula en el servidor: {}", e.getMessage());
            }
        }
        Map<String, AlgoritmosLocales.Pronostico> datos = new LinkedHashMap<>();
        series.forEach((clave, valores) -> datos.put(clave, AlgoritmosLocales.pronosticar(valores, semanas)));
        return new Resultado<>(datos, MOTOR_LOCAL);
    }

    public record EntradaParametros(String clave, double[] consumoSemanal, int plazoDias, String claseAbc) {
    }

    public Resultado<Map<String, AlgoritmosLocales.Parametros>> sugerirParametros(List<EntradaParametros> entradas) {
        if (!url.isEmpty()) {
            try {
                List<Map<String, Object>> lista = entradas.stream().map(e -> Map.<String, Object>of("clave", e.clave(),
                        "consumo_semanal", e.consumoSemanal(), "plazo_dias", e.plazoDias(),
                        "clase_abc", e.claseAbc() == null ? "C" : e.claseAbc())).toList();
                JsonNode r = enviar("/parametros", lista);
                Map<String, AlgoritmosLocales.Parametros> datos = new LinkedHashMap<>();
                for (JsonNode s : r.path("sugerencias")) {
                    datos.put(s.path("clave").asString(), new AlgoritmosLocales.Parametros(
                            s.path("stockSeguridad").asDouble(), s.path("puntoReorden").asDouble(),
                            s.path("loteMinimo").asDouble(), s.path("demandaSemanal").asDouble(),
                            s.path("desvioSemanal").asDouble(), s.path("nivelServicio").asInt(),
                            s.path("motivo").asString()));
                }
                return new Resultado<>(datos, MOTOR_PYTHON);
            } catch (Exception e) {
                LOGGER.warn("El servicio de IA no respondió los parámetros; se calcula en el servidor: {}", e.getMessage());
            }
        }
        Map<String, AlgoritmosLocales.Parametros> datos = new LinkedHashMap<>();
        for (EntradaParametros e : entradas) {
            AlgoritmosLocales.Parametros p = AlgoritmosLocales.sugerirParametros(e.consumoSemanal(), e.plazoDias(),
                    e.claseAbc());
            if (p != null) {
                datos.put(e.clave(), p);
            }
        }
        return new Resultado<>(datos, MOTOR_LOCAL);
    }

    public record AnomaliaSerie(String clave, AlgoritmosLocales.Anomalia anomalia) {
    }

    public Resultado<List<AnomaliaSerie>> detectarAnomalias(Map<String, double[]> series, int ultimas) {
        if (!url.isEmpty()) {
            try {
                List<Map<String, Object>> lista = new ArrayList<>();
                series.forEach((clave, valores) -> lista.add(Map.of("clave", clave, "valores", valores)));
                JsonNode r = enviar("/anomalias", Map.of("series", lista, "ultimas", ultimas));
                List<AnomaliaSerie> datos = new ArrayList<>();
                for (JsonNode a : r.path("anomalias")) {
                    datos.add(new AnomaliaSerie(a.path("clave").asString(), new AlgoritmosLocales.Anomalia(
                            a.path("indice").asInt(), a.path("valor").asDouble(), a.path("esperado").asDouble(),
                            a.path("puntaje").asDouble(), a.path("tipo").asString())));
                }
                return new Resultado<>(datos, MOTOR_PYTHON);
            } catch (Exception e) {
                LOGGER.warn("El servicio de IA no respondió las anomalías; se calcula en el servidor: {}", e.getMessage());
            }
        }
        List<AnomaliaSerie> datos = new ArrayList<>();
        series.forEach((clave, valores) -> AlgoritmosLocales.detectarAnomalias(valores, ultimas)
                .forEach(a -> datos.add(new AnomaliaSerie(clave, a))));
        return new Resultado<>(datos, MOTOR_LOCAL);
    }

    private JsonNode enviar(String ruta, Object cuerpo) throws Exception {
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(url + ruta))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(cuerpo)))
                .build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() / 100 != 2) {
            throw new IllegalStateException("respondió " + r.statusCode());
        }
        return json.readTree(r.body());
    }

    private static double[] numeros(JsonNode lista) {
        double[] v = new double[lista.size()];
        for (int i = 0; i < v.length; i++) {
            v[i] = lista.get(i).asDouble();
        }
        return v;
    }
}
