package bo.edu.uagrm.nexomrp.ayuda;

import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Los temas del manual de usuario que el asistente sabe responder, uno por tarea, separados por canal:
 * {@code web} (ayuda/web.json, escrito con los textos de la web) y {@code movil} (ayuda/movil.json, la
 * misma guía que trae la app del celular).
 *
 * <p>La búsqueda es la misma de la guía del celular: cada palabra de la pregunta suma el peso de la
 * clave con la que coincide (más si la clave distingue al tema) y uno más si también está en el título
 * o en las preguntas de ejemplo. Así responde sin internet ni modelo de lenguaje.
 */
@Component
public class BaseConocimientoAyuda {

    public static final String WEB = "web";
    public static final String MOVIL = "movil";

    private static final Set<String> VACIAS = Set.of(
            "a", "al", "como", "con", "cual", "cuales", "de", "del", "donde", "el", "en", "es", "esta", "este",
            "hacer", "hago", "la", "las", "le", "lo", "los", "me", "mi", "mis", "necesito", "o", "para", "por",
            "puedo", "que", "quiero", "se", "si", "su", "sus", "tengo", "te", "tu", "tus", "un", "una", "uno",
            "unos", "unas", "y", "ver", "veo");

    private final Map<String, List<TemaAyuda>> temasPorCanal = new HashMap<>();
    private final Map<String, Map<String, Integer>> frecuenciaPorCanal = new HashMap<>();

    public BaseConocimientoAyuda(JsonMapper json) {
        cargar(json, WEB, "ayuda/web.json");
        cargar(json, MOVIL, "ayuda/movil.json");
    }

    private void cargar(JsonMapper json, String canal, String recurso) {
        List<TemaAyuda> temas = new ArrayList<>();
        try (InputStream entrada = new ClassPathResource(recurso).getInputStream()) {
            JsonNode raiz = json.readTree(entrada);
            for (JsonNode nodo : raiz.path("temas")) {
                temas.add(new TemaAyuda(
                        nodo.path("id").asString(),
                        nodo.path("titulo").asString(),
                        textos(nodo.path("preguntas")),
                        textos(nodo.path("claves")).stream().map(BaseConocimientoAyuda::normalizar)
                                .collect(Collectors.toCollection(LinkedHashSet::new)),
                        textos(nodo.path("pasos")),
                        opcional(nodo.path("ruta")),
                        opcional(nodo.path("pantalla")),
                        nodo.path("web").asBoolean(false),
                        nodo.path("vinetas").asBoolean(false),
                        nodo.path("sugerido").asBoolean(false),
                        nodo.path("alcance").asString("empresa"),
                        textos(nodo.path("permisos")),
                        opcional(nodo.path("modulo"))));
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer " + recurso, e);
        }
        temasPorCanal.put(canal, List.copyOf(temas));
        Map<String, Integer> frecuencia = new HashMap<>();
        temas.forEach(tema -> tema.claves().forEach(clave -> frecuencia.merge(clave, 1, Integer::sum)));
        frecuenciaPorCanal.put(canal, frecuencia);
    }

    public List<TemaAyuda> temas(String canal) {
        return temasPorCanal.getOrDefault(canal(canal), List.of());
    }

    public List<TemaAyuda> disponibles(String canal, PerfilAyuda perfil) {
        return temas(canal).stream().filter(perfil::puede).toList();
    }

    /**
     * Preguntas para empezar: primero las de los temas sugeridos que la persona puede usar, después las
     * de sus tareas propias (las de su nivel, rol y plan) y, si faltan, las generales.
     */
    public List<String> sugerencias(String canal, PerfilAyuda perfil, int primeros) {
        List<TemaAyuda> suyos = disponibles(canal, perfil);
        Set<String> preguntas = new LinkedHashSet<>();
        suyos.stream().filter(TemaAyuda::sugerido).forEach(t -> preguntas.add(t.preguntas().getFirst()));
        suyos.stream().filter(t -> !t.sugerido() && !"todos".equals(t.alcance()))
                .limit(primeros).forEach(t -> preguntas.add(t.preguntas().getFirst()));
        suyos.stream().filter(t -> !t.sugerido() && "todos".equals(t.alcance()) && t.ruta() != null
                        && !t.ruta().equals("/login") && !t.ruta().equals("/recuperar-password"))
                .limit(Math.max(0, primeros - 2)).forEach(t -> preguntas.add(t.preguntas().getFirst()));
        return List.copyOf(preguntas);
    }

    /** Temas de una pantalla de la web (por su ruta), para sugerir preguntas sobre lo que se está viendo. */
    public List<TemaAyuda> dePantalla(String canal, PerfilAyuda perfil, String ruta) {
        if (ruta == null || ruta.isBlank()) {
            return List.of();
        }
        String limpia = ruta.split("[?#]")[0];
        return disponibles(canal, perfil).stream()
                .filter(t -> t.ruta() != null && (limpia.equals(t.ruta()) || limpia.startsWith(t.ruta() + "/")))
                .toList();
    }

    /**
     * Tema con el puntaje que obtuvo para una pregunta.
     *
     * @param cubiertas cuántas palabras de la pregunta explica el tema (por sus claves o por su texto).
     */
    public record Coincidencia(TemaAyuda tema, int puntaje, int cubiertas) {
    }

    /** Temas que responden la pregunta entre los que la persona puede usar, del más pertinente al menos. */
    public List<TemaAyuda> buscar(String pregunta, String canal, PerfilAyuda perfil, int maximo) {
        return puntuar(pregunta, canal, disponibles(canal, perfil), maximo).stream().map(Coincidencia::tema).toList();
    }

    /** Lo mismo, sin mirar permisos: sirve para explicar por qué una tarea no está disponible. */
    public List<TemaAyuda> buscarEnTodos(String pregunta, String canal, int maximo) {
        return puntuar(pregunta, canal, temas(canal), maximo).stream().map(Coincidencia::tema).toList();
    }

    /** Coincidencias con su puntaje, entre los temas que la persona puede usar o entre todos. */
    public List<Coincidencia> coincidencias(String pregunta, String canal, PerfilAyuda perfil, int maximo) {
        return puntuar(pregunta, canal, perfil == null ? temas(canal) : disponibles(canal, perfil), maximo);
    }

    private List<Coincidencia> puntuar(String pregunta, String canal, List<TemaAyuda> candidatos, int maximo) {
        Set<String> consulta = palabras(pregunta);
        if (consulta.isEmpty()) {
            return List.of();
        }
        Map<String, Integer> frecuencia = frecuenciaPorCanal.getOrDefault(canal(canal), Map.of());
        String exacta = normalizar(pregunta);
        List<TemaAyuda> todos = temas(canal);
        List<Coincidencia> encontradas = new ArrayList<>();
        for (TemaAyuda tema : candidatos) {
            Set<String> delTexto = new LinkedHashSet<>(palabras(tema.titulo()));
            tema.preguntas().forEach(p -> delTexto.addAll(palabras(p)));
            boolean esEjemplo = tema.preguntas().stream().anyMatch(p -> normalizar(p).equals(exacta));
            int puntaje = esEjemplo ? 10 : 0;
            boolean distingue = esEjemplo;
            int cubiertas = 0;
            for (String palabra : consulta) {
                int peso = 0;
                for (String clave : tema.claves()) {
                    int pesoClave = peso(frecuencia, clave);
                    if (coinciden(palabra, clave) && pesoClave > peso) {
                        peso = pesoClave;
                    }
                }
                if (peso >= 2) {
                    distingue = true;
                }
                boolean enElTexto = delTexto.stream().anyMatch(t -> coinciden(palabra, t));
                puntaje += peso + (enElTexto ? 1 : 0);
                if (peso > 0 || enElTexto) {
                    cubiertas++;
                }
            }
            if (distingue) {
                encontradas.add(new Coincidencia(tema, puntaje, cubiertas));
            }
        }
        // Gana el tema que explica más palabras de la pregunta: en "¿cómo cambio el logo?", el de personalizar
        // (cambio y logo) y no el de la contraseña (solo cambio). Después, el de más puntaje y, a igual puntaje,
        // el que aparece antes en el manual.
        return encontradas.stream()
                .sorted(Comparator.comparingInt((Coincidencia c) -> -c.cubiertas())
                        .thenComparingInt(c -> -c.puntaje())
                        .thenComparingInt(c -> todos.indexOf(c.tema())))
                .limit(maximo)
                .toList();
    }

    /** Una clave vale más cuanto menos temas la usan: "entrada" distingue un tema; "crear", no. */
    private static int peso(Map<String, Integer> frecuencia, String clave) {
        int temasConClave = frecuencia.getOrDefault(clave, 1);
        return temasConClave <= 2 ? 3 : temasConClave <= 4 ? 2 : 1;
    }

    /** Minúsculas, sin tildes ni signos: "¿Cómo registro una ENTRADA?" → "como registro una entrada". */
    static String normalizar(String texto) {
        String sinTildes = Normalizer.normalize(texto == null ? "" : texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return sinTildes.replaceAll("[^a-z0-9]+", " ").trim();
    }

    static Set<String> palabras(String texto) {
        Set<String> resultado = new LinkedHashSet<>();
        for (String palabra : normalizar(texto).split(" ")) {
            if (!palabra.isEmpty() && !VACIAS.contains(palabra)) {
                resultado.add(palabra);
            }
        }
        return resultado;
    }

    /** Iguales o con la misma raíz: "registro" y "registrar", "pedidos" y "pedido", "creo" y "crear". */
    static boolean coinciden(String a, String b) {
        if (a.equals(b)) {
            return true;
        }
        int menor = Math.min(a.length(), b.length());
        if (menor < 4) {
            return false;
        }
        // Dos palabras cortas del mismo largo que solo difieren al final son distintas: "logo" no es "logs".
        if (a.length() == b.length() && menor <= 4) {
            return false;
        }
        int comun = 0;
        while (comun < menor && a.charAt(comun) == b.charAt(comun)) {
            comun++;
        }
        int minimo = (int) Math.ceil(menor * 3 / 4.0);
        return comun >= Math.max(minimo, 3);
    }

    private static String canal(String canal) {
        return MOVIL.equalsIgnoreCase(canal) ? MOVIL : WEB;
    }

    private static List<String> textos(JsonNode nodo) {
        List<String> lista = new ArrayList<>();
        nodo.forEach(valor -> lista.add(valor.asString()));
        return lista;
    }

    private static String opcional(JsonNode nodo) {
        return nodo.isMissingNode() || nodo.isNull() || nodo.asString().isBlank() ? null : nodo.asString();
    }
}
