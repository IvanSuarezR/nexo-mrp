package bo.edu.uagrm.nexomrp.ayuda;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import bo.edu.uagrm.nexomrp.ayuda.AyudaDtos.Turno;
import tools.jackson.databind.json.JsonMapper;

/**
 * Redacta la respuesta del asistente con un modelo de lenguaje compatible con OpenAI (Groq, OpenAI o
 * Azure; el mismo proveedor que traduce las consultas QBE).
 *
 * <p>El modelo solo redacta: los temas del manual que puede usar ya llegan filtrados por el rol, los
 * permisos y el plan de la persona, y la instrucción le prohíbe inventar pantallas o botones. Si no hay
 * proveedor, tarda o falla, responde el asistente local con los pasos del manual y nadie ve un error.
 */
@Component
public class RedactorAyudaIa {

    /** Llamada al proveedor: recibe la instrucción y los mensajes, devuelve el texto. */
    @FunctionalInterface
    interface Proveedor {
        String completar(String instruccion, List<Map<String, String>> mensajes) throws Exception;
    }

    private static final Logger log = LoggerFactory.getLogger(RedactorAyudaIa.class);
    private static final Duration TIEMPO_MAXIMO = Duration.ofSeconds(15);
    private static final int TURNOS_DE_MEMORIA = 6;

    private static final String INSTRUCCION = String.join("\n",
            "Eres el asistente de ayuda de NexoMRP, un sistema de planificación de materiales (MRP) para fábricas.",
            "Respondes en español, tuteando, con frases cortas y claras. Máximo 130 palabras.",
            "Usa ÚNICAMENTE la información de los bloques MANUAL y NO_DISPONIBLE. No inventes pantallas, menús,",
            "botones, pasos ni datos de la empresa.",
            "Si el MANUAL responde, explica los pasos numerados (1., 2., 3.) y escribe los nombres de menús,",
            "pestañas y botones en **negrita**, exactamente como aparecen en el manual.",
            "Si la pregunta corresponde a NO_DISPONIBLE, explica con amabilidad por qué esa persona no puede",
            "hacerlo (su rol, su nivel o el plan de su empresa) y a quién debe pedirlo; no des los pasos.",
            "Si nada de los bloques responde, dilo en una frase y sugiere una o dos preguntas del MANUAL.",
            "No uses encabezados ni tablas. No repitas la pregunta.");

    private final Proveedor proveedor;

    @Autowired
    public RedactorAyudaIa(
            JsonMapper json,
            @Value("${app.asistente-ia.endpoint:}") String endpoint,
            @Value("${app.asistente-ia.api-key:}") String apiKey,
            @Value("${app.asistente-ia.modelo:}") String modelo) {
        this(endpoint.isBlank() || apiKey.isBlank()
                ? null
                : proveedorHttp(json, endpoint.trim(), apiKey.trim(), modelo.trim()));
    }

    RedactorAyudaIa(Proveedor proveedor) {
        this.proveedor = proveedor;
    }

    public boolean habilitado() {
        return proveedor != null;
    }

    /** Respuesta redactada, o vacío si no hay proveedor o no respondió a tiempo. */
    public Optional<String> redactar(String pregunta, String canal, PerfilAyuda perfil, List<TemaAyuda> temas,
            List<String> noDisponibles, List<Turno> historial) {
        if (proveedor == null) {
            return Optional.empty();
        }
        try {
            List<Map<String, String>> mensajes = new ArrayList<>();
            if (historial != null) {
                historial.stream()
                        .skip(Math.max(0, historial.size() - TURNOS_DE_MEMORIA))
                        .filter(t -> t.texto() != null && !t.texto().isBlank())
                        .forEach(t -> mensajes.add(Map.of(
                                "role", "asistente".equalsIgnoreCase(t.rol()) ? "assistant" : "user",
                                "content", recortar(t.texto(), 600))));
            }
            mensajes.add(Map.of("role", "user", "content", pregunta.trim()));
            String texto = proveedor.completar(instruccion(canal, perfil, temas, noDisponibles), mensajes);
            if (texto == null || texto.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(texto.trim());
        } catch (Exception e) {
            log.warn("El proveedor de lenguaje no respondió al asistente de ayuda: {}", e.getMessage());
            return Optional.empty();
        }
    }

    static String instruccion(String canal, PerfilAyuda perfil, List<TemaAyuda> temas, List<String> noDisponibles) {
        StringBuilder texto = new StringBuilder(INSTRUCCION).append("\n\n");
        texto.append("PERSONA: ").append(perfil.etiquetaNivel());
        if (!perfil.roles().isEmpty() && !perfil.esSuperAdmin()) {
            texto.append(", roles ").append(String.join(", ", perfil.roles()).toLowerCase().replace('_', ' '));
        }
        texto.append(". Usa NexoMRP desde ").append(BaseConocimientoAyuda.MOVIL.equals(canal)
                ? "la app del celular (toca, desliza)." : "la web (pulsa, haz clic).").append("\n\nMANUAL:\n");
        if (temas.isEmpty()) {
            texto.append("(ningún tema del manual corresponde)\n");
        }
        for (TemaAyuda tema : temas) {
            texto.append("- ").append(tema.titulo());
            if (tema.enLaWeb()) {
                texto.append(" (se hace en la web)");
            }
            texto.append(":\n");
            for (int i = 0; i < tema.pasos().size(); i++) {
                texto.append("  ").append(i + 1).append(". ").append(tema.pasos().get(i)).append('\n');
            }
        }
        texto.append("\nNO_DISPONIBLE:\n");
        if (noDisponibles.isEmpty()) {
            texto.append("(nada)\n");
        }
        noDisponibles.forEach(motivo -> texto.append("- ").append(motivo).append('\n'));
        return texto.toString();
    }

    private static String recortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo);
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
        return (instruccion, mensajes) -> {
            List<Map<String, String>> todos = new ArrayList<>();
            todos.add(Map.of("role", "system", "content", instruccion));
            todos.addAll(mensajes);
            Map<String, Object> cuerpo = new LinkedHashMap<>();
            cuerpo.put("model", modelo);
            cuerpo.put("temperature", 0.2);
            cuerpo.put("max_tokens", 1200);
            if (modelo.contains("gpt-oss")) {
                // Los modelos que razonan gastan tokens pensando; para redactar pasos alcanza con poco.
                cuerpo.put("reasoning_effort", "low");
            }
            cuerpo.put("messages", todos);
            HttpRequest peticion = HttpRequest.newBuilder(direccion)
                    .timeout(TIEMPO_MAXIMO)
                    .header("Content-Type", "application/json")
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
                Object contenido = mensaje.get("content");
                return contenido == null ? null : contenido.toString();
            }
            return null;
        };
    }
}
