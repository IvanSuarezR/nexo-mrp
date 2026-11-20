package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
 * <p>Solo traduce: el modelo devuelve el mismo objeto que arma el intérprete local (entidad, filtros,
 * orden y cuántas filas), o el nombre de un indicador; nunca SQL ni una respuesta redactada. Lo que
 * devuelve se valida contra los campos que declara cada entidad antes de tocar la base; si el proveedor
 * no está configurado, tarda o responde algo que no sirve, responde el intérprete local y nadie ve un error.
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
    private static final int FILAS_POR_DEFECTO = 25;
    private static final long ESPERA_429 = 6;
    private static final Set<String> OPERADORES =
            Set.of("IGUAL", "DIFERENTE", "CONTIENE", "MAYOR_QUE", "MENOR_QUE", "ENTRE");

    /** El modelo funcionó y la frase no tiene que ver con la fábrica: no se inventa una consulta. */
    static final String NO_ENTENDIDO = "NO_ENTENDIDO";

    /** Lo que el asistente responde con un cálculo propio, no con una consulta de filas. */
    static final Set<String> INDICADORES = Set.of("VALOR_INVENTARIO", "QUIEBRES_STOCK", "RESUMEN");

    private static final String INSTRUCCION = """
            Conviertes lo que dice una persona de una fábrica (sistema de planificación MRP) en un objeto JSON.
            Habla como en una conversación, a veces dictando por voz, sin nombrar campos ni usar términos técnicos.
            Responde ÚNICAMENTE con el JSON, sin explicaciones ni bloques de código.
            Formato: {"titulo": "título corto del reporte", "entidad": "...", "filtros": [{"campo": "...",
            "operador": "...", "valor": "...", "valorHasta": "..."}], "ordenCampo": "...",
            "ordenDireccion": "ASC|DESC", "limite": N, "agruparPor": "...", "agregacion": "CONTEO|SUMA|PROMEDIO",
            "metrica": "..."}. Pon limite solo si pide una cantidad exacta ("los 5 que más..."); si no, omítelo.
            Pon agruparPor solo si pide totales o conteos "por" algo ("stock por almacén", "cuántos pedidos por cliente",
            "compras por proveedor"): agruparPor es un campo de texto u opción; con SUMA o PROMEDIO, metrica es un campo
            numérico; para contar, agregacion CONTEO y sin metrica. Si no pide agrupar, omite esas tres claves.
            Operadores: IGUAL y DIFERENTE (cualquier campo), CONTIENE (solo texto),
            MAYOR_QUE, MENOR_QUE y ENTRE (números y fechas; ENTRE usa valorHasta).
            Fechas en formato AAAA-MM-DD. En los campos con opciones usa exactamente una de las opciones.
            Usa solo las entidades y campos de la lista. Si lo que dice no corresponde a ninguna entidad,
            responde {"error": "no entendido"}.
            Todo lo que la persona nombra (un almacén, un cliente, un artículo, un proveedor, un estado, una fecha)
            debe quedar como filtro: nunca solo en el título.

            Cómo interpretar:
            - "qué me falta comprar", "qué hay que pedir al proveedor", "sugerencias de compra": ORDENES_MRP con tipoOrden COMPRA y estadoOrden DIFERENTE CANCELADA.
            - "qué hay que fabricar", "qué sugiere producir el MRP": ORDENES_MRP con tipoOrden PRODUCCION y estadoOrden DIFERENTE CANCELADA.
            - "órdenes de compra", "compras por aprobar", "compras atrasadas", "cuánto gastamos en compras este mes": ORDENES_COMPRA
              (estado POR_APROBAR, APROBADA, PARCIAL...; atrasada true; total para montos; proveedor CONTIENE).
            - "qué falta recibir", "qué está por llegar de barniz", "cuánto pino compramos", "compras de más de 100 unidades":
              LINEAS_COMPRA (porRecibir true para lo pendiente; cantidad para unidades). El total en dinero es de ORDENES_COMPRA.
            - "órdenes de producción", "qué se está fabricando", "producción atrasada": ORDENES_PRODUCCION (estado EN_PROCESO, atrasada true...).
            - "lotes por vencer", "qué vence este mes", "lotes de barniz": LOTES con fechaVencimiento; "por vencer" sin fecha: los próximos 30 días.
            - "qué lleva la silla", "de qué está hecho el ropero": LISTA_MATERIALES con producto CONTIENE; "en qué productos se usa el barniz": componente CONTIENE.
            - "qué vamos a producir la próxima semana", "el plan maestro": PLAN_MPS con anio y semanaPeriodo, y cantidadMpsFinal MAYOR_QUE 0.
            - "cuánto hay de pino", "nos queda barniz", "stock de tornillos": INVENTARIO_STOCK con descripcionArticulo CONTIENE y la palabra en singular y sin artículo.
            - "qué está por acabarse", "poco stock": INVENTARIO_STOCK ordenado por cantidadDisponible ASC.
            - "qué productos terminados tengo", "materias primas en stock": INVENTARIO_STOCK con tipoArticulo.
            - "stock del almacén de terminados", "qué hay en el depósito": INVENTARIO_STOCK con nombreAlmacen IGUAL al nombre exacto de la lista Almacenes.
            - "pedidos atrasados", "vencidos", "no entregados a tiempo": PEDIDOS_CLIENTE con fechaComprometida MENOR_QUE hoy, estado DIFERENTE COMPLETADO y estado DIFERENTE CANCELADO.
            - "pedidos pendientes", "por entregar": PEDIDOS_CLIENTE con estado DIFERENTE COMPLETADO y estado DIFERENTE CANCELADO.
            - "pedidos del hotel Los Tajibos": PEDIDOS_CLIENTE con cliente CONTIENE.
            - "quién pidió mesas", "cuántas sillas nos pidieron": LINEAS_PEDIDO con descripcionArticulo CONTIENE.
            - "qué entró ayer", "entradas desde el lunes", "qué llegó al almacén": MOVIMIENTOS_INVENTARIO con tipo ENTRADA y la fecha;
              "qué salió", "salidas del almacén": tipo SALIDA. "Ajustes": tipo DIFERENTE ENTRADA y tipo DIFERENTE SALIDA.
            - "quién me vende pino", "proveedores de barniz", "a cuánto compramos": PROVEEDORES con descripcionArticulo CONTIENE.
            - "alertas del MRP", "problemas de la última corrida", "qué se atrasó": EXCEPCIONES_MRP.
            - "artículos importantes" o "de mayor valor": ARTICULOS con clasificacionAbc A.
            - "que más tardan en llegar": ordenCampo leadTime y ordenDireccion DESC.
            - "stock por almacén": INVENTARIO_STOCK con agruparPor nombreAlmacen, agregacion SUMA, metrica cantidadDisponible.
            - "cuántos pedidos tiene cada cliente": PEDIDOS_CLIENTE con agruparPor cliente y agregacion CONTEO.
            - Fechas relativas (hoy, ayer, mañana, esta semana, este mes, este año, los últimos 30 días...): usa ENTRE con los rangos
              exactos de la lista FECHAS. Fechas dichas ("del 1 al 15 de noviembre", "desde el 3 de octubre"): AAAA-MM-DD del año actual
              si no dice otro; "desde" es MAYOR_QUE el día anterior y "antes del" es MENOR_QUE.
            """;

    private static final String INDICADORES_INSTRUCCION = """
            Si pregunta por un cálculo general responde solo {"indicador": "..."}:
            - VALOR_INVENTARIO: cuánto vale el inventario, cuánta plata o capital hay en existencias.
            - QUIEBRES_STOCK: qué va a faltar, riesgo de quiebre, faltantes de las próximas semanas.
            - RESUMEN: saludos, "cómo vamos", "qué me puedes decir", o qué puede hacer el asistente.
            """;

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
     * Lo que entendió el modelo.
     *
     * @param consulta  consulta validada; {@code null} si respondió con un indicador.
     * @param titulo    título corto en palabras de la persona; puede estar vacío.
     * @param indicador uno de {@link #INDICADORES}; {@code null} si es una consulta.
     */
    public record Interpretacion(QbeConsultaRequest consulta, String titulo, String indicador) {
    }

    /** Consulta validada, o vacío si no hay proveedor, si falla o si no entendió la frase. */
    public Optional<QbeConsultaRequest> traducir(
            String frase, List<QbeEntidadMetadato> entidades, List<String> almacenes, LocalDate hoy) {
        return interpretar(frase, entidades, almacenes, hoy, false).map(Interpretacion::consulta);
    }

    /**
     * @param conIndicadores el asistente también responde cálculos generales; en Consultas solo hay filas.
     */
    public Optional<Interpretacion> interpretar(String frase, List<QbeEntidadMetadato> entidades,
            List<String> almacenes, LocalDate hoy, boolean conIndicadores) {
        if (proveedor == null || frase == null || frase.isBlank()) {
            return Optional.empty();
        }
        try {
            String instruccion = instruccion(entidades, almacenes, hoy);
            String contenido = proveedor.completar(
                    conIndicadores ? instruccion + "\n" + INDICADORES_INSTRUCCION : instruccion, frase.trim());
            Map<?, ?> respuesta = extraerJson(contenido);
            if (respuesta == null) {
                return Optional.empty();
            }
            if (respuesta.containsKey("error")) {
                return Optional.of(new Interpretacion(null, "", NO_ENTENDIDO));
            }
            String indicador = texto(respuesta.get("indicador")).toUpperCase(Locale.ROOT);
            if (conIndicadores && INDICADORES.contains(indicador)) {
                return Optional.of(new Interpretacion(null, "", indicador));
            }
            QbeConsultaRequest consulta = validar(respuesta, entidades);
            return consulta == null
                    ? Optional.empty()
                    : Optional.of(new Interpretacion(consulta, titulo(respuesta), null));
        } catch (Exception e) {
            // Un proveedor caído no puede dejar sin consulta a la planta: responde el intérprete local.
            log.warn("El proveedor de lenguaje no respondió: {}", e.getMessage());
            return Optional.empty();
        }
    }

    static String instruccion(List<QbeEntidadMetadato> entidades, List<String> almacenes, LocalDate hoy) {
        StringBuilder datos = new StringBuilder(INSTRUCCION).append("\nENTIDADES:\n");
        for (QbeEntidadMetadato entidad : entidades) {
            datos.append("- ").append(entidad.entidad()).append(" (").append(entidad.etiqueta()).append("): ");
            datos.append(entidad.campos().stream().map(QbeTraductorIa::describirCampo).collect(Collectors.joining("; ")));
            datos.append('\n');
        }
        LocalDate lunes = hoy.with(java.time.DayOfWeek.MONDAY);
        datos.append("\nFECHAS: Hoy es ").append(hoy).append(", ")
                .append(hoy.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.forLanguageTag("es")))
                .append(", semana ").append(hoy.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))
                .append(" del año ").append(hoy.get(IsoFields.WEEK_BASED_YEAR)).append(". Ayer: ").append(hoy.minusDays(1))
                .append(". Esta semana: ").append(lunes).append(" a ").append(lunes.plusDays(6))
                .append(". Próxima semana: ").append(lunes.plusWeeks(1)).append(" a ").append(lunes.plusDays(13))
                .append(" (semana ").append(lunes.plusWeeks(1).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)).append(")")
                .append(". Semana pasada: ").append(lunes.minusWeeks(1)).append(" a ").append(lunes.minusDays(1))
                .append(". Este mes: ").append(hoy.withDayOfMonth(1)).append(" a ").append(hoy.withDayOfMonth(hoy.lengthOfMonth()))
                .append(" (semanas ").append(hoy.withDayOfMonth(1).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)).append(" a ")
                .append(hoy.withDayOfMonth(hoy.lengthOfMonth()).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)).append(")")
                .append(". Mes pasado: ").append(hoy.minusMonths(1).withDayOfMonth(1)).append(" a ")
                .append(hoy.withDayOfMonth(1).minusDays(1))
                .append(". Mañana: ").append(hoy.plusDays(1))
                .append(". Próximo mes: ").append(hoy.plusMonths(1).withDayOfMonth(1)).append(" a ")
                .append(hoy.plusMonths(1).withDayOfMonth(hoy.plusMonths(1).lengthOfMonth()))
                .append(". Este año: ").append(hoy.withDayOfYear(1)).append(" a ").append(hoy.withDayOfYear(hoy.lengthOfYear()))
                .append(". Año pasado: ").append(hoy.minusYears(1).withDayOfYear(1)).append(" a ")
                .append(hoy.withDayOfYear(1).minusDays(1))
                .append(". Últimos 7 días: ").append(hoy.minusDays(7)).append(" a ").append(hoy)
                .append(". Últimos 30 días: ").append(hoy.minusDays(30)).append(" a ").append(hoy)
                .append(". Próximos 30 días: ").append(hoy).append(" a ").append(hoy.plusDays(30)).append(".\n");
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
     * Acepta solo entidades, campos, operadores y valores que existen. Un filtro que no cumple invalida la
     * consulta y responde el intérprete local: sin ese criterio saldría un reporte más amplio con un título
     * que promete otra cosa ("Stock de pino", con todo el stock).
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
                    } else {
                        log.info("Filtro no válido en la traducción: {}", filtro);
                        return null;
                    }
                }
            }
        }
        String ordenCampo = campos.containsKey(texto(respuesta.get("ordenCampo")))
                ? texto(respuesta.get("ordenCampo"))
                : null;
        String direccion = "DESC".equalsIgnoreCase(texto(respuesta.get("ordenDireccion"))) ? "DESC" : "ASC";
        return new QbeConsultaRequest(entidad.entidad(), filtros, List.copyOf(campos.keySet()), ordenCampo, direccion, 0,
                limite(respuesta), agrupacion(respuesta, campos));
    }

    /**
     * La agrupación que pidió, si es válida: un campo de texto u opción, y para sumar o promediar un campo numérico.
     * Una agrupación mal armada se descarta y quedan las filas: no invalida la consulta.
     */
    private static ReportDtos.QbeAgrupacion agrupacion(Map<?, ?> respuesta, Map<String, QbeCampoMetadato> campos) {
        QbeCampoMetadato campo = campos.get(texto(respuesta.get("agruparPor")));
        if (campo == null || "FECHA".equals(campo.tipo())
                || ("NUMERO".equals(campo.tipo()) && !Set.of("anio", "semanaPeriodo", "version").contains(campo.campo()))) {
            return null;
        }
        String tipo = switch (texto(respuesta.get("agregacion")).toUpperCase(Locale.ROOT)) {
            case "SUMA", "SUM", "SUMAR", "TOTAL" -> "SUMA";
            case "PROMEDIO", "AVG", "PROMEDIAR", "MEDIA" -> "PROMEDIO";
            default -> "CONTEO";
        };
        QbeCampoMetadato metrica = campos.get(texto(respuesta.get("metrica")));
        if (tipo.equals("CONTEO") || metrica == null || !"NUMERO".equals(metrica.tipo())) {
            return new ReportDtos.QbeAgrupacion(campo.campo(), "CONTEO", null);
        }
        return new ReportDtos.QbeAgrupacion(campo.campo(), tipo, metrica.campo());
    }

    /** Cuántas filas pidió ("los 5 que más..."); sin un número válido, las de siempre. */
    private static int limite(Map<?, ?> respuesta) {
        try {
            int limite = new BigDecimal(texto(respuesta.get("limite"))).intValue();
            return limite >= 1 && limite <= 100 ? limite : FILAS_POR_DEFECTO;
        } catch (NumberFormatException e) {
            return FILAS_POR_DEFECTO;
        }
    }

    private static String titulo(Map<?, ?> respuesta) {
        String titulo = texto(respuesta.get("titulo"));
        if (titulo.isEmpty()) {
            return titulo;
        }
        titulo = Character.toUpperCase(titulo.charAt(0)) + titulo.substring(1);
        // El modelo a veces pone la fecha como 2026-11-19: en pantalla se lee 19/11/2026.
        titulo = titulo.replaceAll("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b", "$3/$2/$1");
        return titulo.length() > 80 ? titulo.substring(0, 80) : titulo;
    }

    /** El modelo a veces escribe mal el operador o usa su equivalente: "CONTENIE", ">". */
    private static String operador(String texto) {
        String operador = texto.toUpperCase(Locale.ROOT).replace(' ', '_');
        return switch (operador) {
            case "CONTENIE", "CONTAINS", "LIKE", "INCLUYE" -> "CONTIENE";
            case "=", "==", "IGUAL_A", "ES", "EQUALS" -> "IGUAL";
            case "!=", "<>", "DISTINTO", "NO_ES", "NO_IGUAL" -> "DIFERENTE";
            case ">", "MAYOR", "MAYOR_A" -> "MAYOR_QUE";
            case "<", "MENOR", "MENOR_A" -> "MENOR_QUE";
            default -> operador;
        };
    }

    private static QbeFiltro validarFiltro(Map<?, ?> filtro, Map<String, QbeCampoMetadato> campos) {
        QbeCampoMetadato campo = campos.get(texto(filtro.get("campo")));
        String operador = operador(texto(filtro.get("operador")));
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
                String opcion = valor.toUpperCase().replace(' ', '_');
                valor = opcion;
                // "tipo contiene AJUSTE" abarca los ajustes positivos y los negativos.
                boolean valida = igualdad ? campo.opciones().contains(opcion)
                        : operador.equals("CONTIENE") && campo.opciones().stream().anyMatch(o -> o.contains(opcion));
                if (!valida) {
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
        if (operador.equals("CONTIENE") && "TEXTO".equals(campo.tipo())) {
            valor = singular(valor);
        }
        return new QbeFiltro(campo.campo(), operador, valor, entre ? hasta : null);
    }

    /**
     * "mesas" → "mesa", "tornillos" → "tornillo": el catálogo nombra el artículo en singular. Como el filtro es CONTIENE,
     * la forma corta también encuentra el plural ("Muebl" está en "Muebles").
     */
    static String singular(String texto) {
        StringBuilder salida = new StringBuilder();
        for (String palabra : texto.trim().split("\\s+")) {
            if (salida.length() > 0) {
                salida.append(' ');
            }
            salida.append(palabra.length() >= 5 ? palabra.replaceAll("(?<=\\p{L}{3})(es|s)$", "") : palabra);
        }
        return salida.toString();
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

    private static long segundos(String valor) {
        try {
            return (long) Math.ceil(Double.parseDouble(valor.trim()));
        } catch (NumberFormatException e) {
            return ESPERA_429;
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
            cuerpo.put("max_tokens", 800);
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
            if (respuesta.statusCode() == 429) {
                // Límite por minuto del proveedor: si pide esperar poco, una persona lo tolera mejor que una
                // respuesta peor del intérprete local.
                long espera = respuesta.headers().firstValue("retry-after").map(QbeTraductorIa::segundos).orElse(ESPERA_429);
                if (espera <= ESPERA_429) {
                    Thread.sleep(Duration.ofSeconds(Math.max(1, espera)));
                    respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
                }
            }
            if (respuesta.statusCode() / 100 != 2) {
                throw new IllegalStateException("el proveedor respondió " + respuesta.statusCode()
                        + respuesta.headers().firstValue("retry-after").map(s -> ", reintentar en " + s + " s").orElse(""));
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
