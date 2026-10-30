package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeCampoMetadato;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeConsultaRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeEntidadMetadato;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeFiltro;
import tools.jackson.databind.json.JsonMapper;

/**
 * Traductor opcional de una frase a una consulta QBE con un modelo de lenguaje.
 *
 * <p>Solo traduce: el modelo devuelve el mismo objeto que arma el intérprete local (entidad,
 * filtros y orden), nunca SQL ni una respuesta redactada. Lo que devuelve se valida contra los
 * campos que declara cada entidad antes de tocar la base; si el proveedor no está configurado,
 * tarda o responde algo que no sirve, la consulta la arma el intérprete local y nadie ve un error.
 *
 * <p>Habla el protocolo "chat completions" compatible con OpenAI, así que sirve Groq, OpenAI o
 * Azure: solo cambia la dirección configurada. Al proveedor le llegan la frase, la descripción de
 * las entidades y los nombres de los almacenes de la empresa; ningún otro dato.
 */
@Component
public class QbeTraductorIa {

    /** Llamada al proveedor: recibe la instrucción del sistema y la frase, devuelve el texto. */
    @FunctionalInterface
    interface Proveedor {
        String completar(String instruccion, String frase) throws Exception;
    }

    private static final Logger log = LoggerFactory.getLogger(QbeTraductorIa.class);
    private static final Duration TIEMPO_MAXIMO = Duration.ofSeconds(15);
    private static final Set<String> OPERADORES =
            Set.of("IGUAL", "DIFERENTE", "CONTIENE", "MAYOR_QUE", "MENOR_QUE", "ENTRE");

    private static final String INSTRUCCION = String.join(" ",
            "Conviertes pedidos de consultas de una fábrica (sistema de planificación MRP) en un objeto JSON.",
            "Responde ÚNICAMENTE con el JSON, sin explicaciones ni bloques de código.",
            "Formato: {\"entidad\": \"...\", \"filtros\": [{\"campo\": \"...\", \"operador\": \"...\",",
            "\"valor\": \"...\", \"valorHasta\": \"...\"}], \"ordenCampo\": \"...\", \"ordenDireccion\": \"ASC|DESC\"}.",
            "Operadores: IGUAL y DIFERENTE (cualquier campo), CONTIENE (solo texto),",
            "MAYOR_QUE, MENOR_QUE y ENTRE (números y fechas; ENTRE usa valorHasta).",
            "Fechas en formato AAAA-MM-DD. En los campos con opciones usa exactamente una de las opciones.",
            "Usa solo las entidades y campos de la lista. Si el pedido no corresponde a ninguna entidad,",
            "responde {\"error\": \"no entendido\"}.");

    private final JsonMapper json;
    private final Proveedor proveedor;

    @Autowired
    public QbeTraductorIa(
            JsonMapper json,
            @Value("${app.asistente-ia.endpoint:}") String endpoint,
            @Value("${app.asistente-ia.api-key:}") String apiKey,
            @Value("${app.asistente-ia.modelo:}") String modelo) {
        this(json, endpoint.isBlank() || apiKey.isBlank()
                ? null
                : proveedorHttp(json, endpoint.trim(), apiKey.trim(), modelo.trim()));
    }

    QbeTraductorIa(JsonMapper json, Proveedor proveedor) {
        this.json = json;
        this.proveedor = proveedor;
    }

    public boolean habilitado() {
        return proveedor != null;
    }

    /**
     * Consulta validada, o vacío si no hay proveedor, si falla o si no entendió la frase.
     */
    public Optional<QbeConsultaRequest> traducir(
            String frase, List<QbeEntidadMetadato> entidades, List<String> almacenes, LocalDate hoy) {
        if (proveedor == null || frase == null || frase.isBlank()) {
            return Optional.empty();
        }
        try {
            String contenido = proveedor.completar(instruccion(entidades, almacenes, hoy), frase.trim());
            Map<?, ?> respuesta = extraerJson(contenido);
            if (respuesta == null || respuesta.containsKey("error")) {
                return Optional.empty();
            }
            return Optional.ofNullable(validar(respuesta, entidades));
        } catch (Exception e) {
            // Un proveedor caído no puede dejar sin consulta a la planta: responde el intérprete local.
            log.warn("El proveedor de lenguaje no respondió: {}", e.getMessage());
            return Optional.empty();
        }
    }

    static String instruccion(List<QbeEntidadMetadato> entidades, List<String> almacenes, LocalDate hoy) {
        StringBuilder datos = new StringBuilder(INSTRUCCION).append("\n\nENTIDADES:\n");
        for (QbeEntidadMetadato entidad : entidades) {
            datos.append("- ").append(entidad.entidad()).append(" (").append(entidad.etiqueta()).append("): ");
            datos.append(entidad.campos().stream().map(QbeTraductorIa::describirCampo).collect(Collectors.joining("; ")));
            datos.append('\n');
        }
        datos.append("\nHoy es ").append(hoy).append(".\n");
        datos.append("Almacenes: ").append(almacenes.isEmpty() ? "ninguno" : String.join(", ", almacenes)).append('.');
        return datos.toString();
    }

    private static String describirCampo(QbeCampoMetadato campo) {
        String tipo = switch (campo.tipo()) {
            case "NUMERO" -> "número";
            case "FECHA" -> "fecha";
            case "BOOLEANO" -> "true o false";
            case "OPCION" -> "opciones " + String.join(", ", campo.opciones());
            default -> "texto";
        };
        return campo.campo() + " = " + campo.etiqueta() + " (" + tipo + ")";
    }

    /**
     * Acepta solo entidades, campos, operadores y valores que existen; los filtros que no cumplen se
     * descartan. Sin una entidad válida no hay consulta.
     */
    static QbeConsultaRequest validar(Map<?, ?> respuesta, List<QbeEntidadMetadato> entidades) {
        String nombre = texto(respuesta.get("entidad")).toUpperCase();
        QbeEntidadMetadato entidad = entidades.stream()
                .filter(e -> e.entidad().equals(nombre))
                .findFirst()
                .orElse(null);
        if (entidad == null) {
            return null;
        }
        Map<String, QbeCampoMetadato> campos = new LinkedHashMap<>();
        entidad.campos().forEach(c -> campos.put(c.campo(), c));

        List<QbeFiltro> filtros = new ArrayList<>();
        if (respuesta.get("filtros") instanceof List<?> lista) {
            for (Object elemento : lista) {
                if (elemento instanceof Map<?, ?> filtro) {
                    QbeFiltro valido = validarFiltro(filtro, campos);
                    if (valido != null) {
                        filtros.add(valido);
                    }
                }
            }
        }
        String ordenCampo = campos.containsKey(texto(respuesta.get("ordenCampo")))
                ? texto(respuesta.get("ordenCampo"))
                : null;
        String direccion = "DESC".equalsIgnoreCase(texto(respuesta.get("ordenDireccion"))) ? "DESC" : "ASC";
        return new QbeConsultaRequest(
                entidad.entidad(), filtros, List.copyOf(campos.keySet()), ordenCampo, direccion, 0, 25);
    }

    private static QbeFiltro validarFiltro(Map<?, ?> filtro, Map<String, QbeCampoMetadato> campos) {
        QbeCampoMetadato campo = campos.get(texto(filtro.get("campo")));
        String operador = texto(filtro.get("operador")).toUpperCase();
        String valor = texto(filtro.get("valor"));
        String hasta = texto(filtro.get("valorHasta"));
        if (campo == null || !OPERADORES.contains(operador) || valor.isBlank()) {
            return null;
        }
        boolean igualdad = operador.equals("IGUAL") || operador.equals("DIFERENTE");
        boolean entre = operador.equals("ENTRE");
        switch (campo.tipo()) {
            case "NUMERO" -> {
                if (operador.equals("CONTIENE") || !esNumero(valor) || (entre && !esNumero(hasta))) {
                    return null;
                }
            }
            case "FECHA" -> {
                if (operador.equals("CONTIENE") || !esFecha(valor) || (entre && !esFecha(hasta))) {
                    return null;
                }
            }
            case "OPCION" -> {
                valor = valor.toUpperCase().replace(' ', '_');
                if (!igualdad || !campo.opciones().contains(valor)) {
                    return null;
                }
            }
            case "BOOLEANO" -> {
                valor = valor.toLowerCase();
                if (!igualdad || !(valor.equals("true") || valor.equals("false"))) {
                    return null;
                }
            }
            default -> {
                if (!igualdad && !operador.equals("CONTIENE")) {
                    return null;
                }
            }
        }
        return new QbeFiltro(campo.campo(), operador, valor, entre ? hasta : null);
    }

    /** El modelo a veces envuelve el JSON en texto o en un bloque de código. */
    private Map<?, ?> extraerJson(String contenido) {
        if (contenido == null) {
            return null;
        }
        String limpio = contenido.replaceAll("```(?:json)?", "").trim();
        int inicio = limpio.indexOf('{');
        int fin = limpio.lastIndexOf('}');
        if (inicio < 0 || fin <= inicio) {
            return null;
        }
        try {
            return json.readValue(limpio.substring(inicio, fin + 1), Map.class);
        } catch (Exception e) {
            return null;
        }
    }

    private static String texto(Object valor) {
        return valor == null ? "" : String.valueOf(valor).trim();
    }

    private static boolean esNumero(String valor) {
        try {
            new BigDecimal(valor);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static boolean esFecha(String valor) {
        try {
            LocalDate.parse(valor);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static Proveedor proveedorHttp(JsonMapper json, String endpoint, String apiKey, String modelo) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        String base = endpoint.replaceAll("/+$", "");
        // Azure se reconoce por el dominio; los demás proveedores usan la ruta estándar.
        boolean azure = base.matches("(?i).*(\\.azure\\.com|\\.cognitiveservices\\.).*");
        URI direccion = URI.create(base.endsWith("/chat/completions")
                ? base
                : azure ? base + "/openai/deployments/" + modelo + "/chat/completions?api-version=2024-10-21"
                        : base + "/v1/chat/completions");
        return (instruccion, frase) -> {
            Map<String, Object> cuerpo = new LinkedHashMap<>();
            cuerpo.put("model", modelo);
            cuerpo.put("temperature", 0);
            cuerpo.put("max_tokens", 1500);
            if (modelo.contains("gpt-oss")) {
                // Los modelos que razonan gastan tokens pensando; para traducir alcanza con poco.
                cuerpo.put("reasoning_effort", "low");
            }
            cuerpo.put("messages", List.of(
                    Map.of("role", "system", "content", instruccion),
                    Map.of("role", "user", "content", frase)));
            HttpRequest peticion = HttpRequest.newBuilder(direccion)
                    .timeout(TIEMPO_MAXIMO)
                    .header("Content-Type", "application/json")
                    // Azure espera la clave en api-key; el resto, como Bearer.
                    .header(azure ? "api-key" : "Authorization", azure ? apiKey : "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(cuerpo)))
                    .build();
            HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() / 100 != 2) {
                throw new IllegalStateException("el proveedor respondió " + respuesta.statusCode());
            }
            Map<?, ?> datos = json.readValue(respuesta.body(), Map.class);
            if (datos.get("choices") instanceof List<?> opciones && !opciones.isEmpty()
                    && opciones.get(0) instanceof Map<?, ?> opcion
                    && opcion.get("message") instanceof Map<?, ?> mensaje) {
                return texto(mensaje.get("content"));
            }
            return null;
        };
    }
}
