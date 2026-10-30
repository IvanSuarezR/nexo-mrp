package bo.edu.uagrm.nexomrp.auditoria;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.ContentCachingRequestWrapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Captura automática de la bitácora (HU-50). Va dentro de la cadena de Spring Security, antes de la
 * autenticación por token, así ve también los 401 y 403 que la seguridad responde por su cuenta.
 *
 * <p>Registra toda operación que crea, modifica o elimina datos, los inicios y cierres de sesión (también
 * los fallidos), los accesos rechazados y las consultas a la propia bitácora. Las demás lecturas no.
 */
public class AuditoriaFilter extends OncePerRequestFilter {

    private static final Set<String> METODOS_QUE_MODIFICAN = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final Pattern CAMPO_SENSIBLE = Pattern.compile(
            "(?i).*(password|contrasena|contraseña|clave|token|secret|authorization|tarjeta|cvc|cvv).*");
    private static final Pattern NUMERO = Pattern.compile("\\d+");
    private static final int MAXIMO_CUERPO = 16_384;
    private static final int MAXIMO_DATOS = 4_000;

    private final AuditoriaService auditoria;
    private final JsonMapper json;

    public AuditoriaFilter(AuditoriaService auditoria, JsonMapper json) {
        this.auditoria = auditoria;
        this.json = json;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        return !rutaDe(request).startsWith("/api/") || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain chain) throws ServletException, IOException {
        ContentCachingRequestWrapper peticion = new ContentCachingRequestWrapper(request, MAXIMO_CUERPO);
        boolean fallo = false;
        try {
            chain.doFilter(peticion, response);
        } catch (IOException | ServletException | RuntimeException e) {
            fallo = true;
            throw e;
        } finally {
            int estado = fallo ? HttpStatus.INTERNAL_SERVER_ERROR.value() : response.getStatus();
            String ruta = rutaDe(request);
            if (debeRegistrarse(request.getMethod(), ruta, estado)) {
                auditoria.registrar(evento(peticion, ruta, estado));
            }
        }
    }

    static boolean debeRegistrarse(String metodo, String ruta, int estado) {
        return METODOS_QUE_MODIFICAN.contains(metodo.toUpperCase())
                || estado == HttpStatus.UNAUTHORIZED.value()
                || estado == HttpStatus.FORBIDDEN.value()
                || ruta.startsWith("/api/auditoria");
    }

    private EventoAuditoria evento(ContentCachingRequestWrapper peticion, String ruta, int estado) {
        String metodo = peticion.getMethod().toUpperCase();
        String cuerpo = new String(peticion.getContentAsByteArray(), StandardCharsets.UTF_8);
        Long idEmpresa = null;
        String usuario = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            usuario = jwt.getSubject();
            idEmpresa = empresaDe(jwt.getClaim("empresaId"));
        } else if ("/api/auth/login".equals(ruta)) {
            usuario = correoDelCuerpo(cuerpo);
        }
        return new EventoAuditoria(
                idEmpresa,
                recortar(usuario, 150),
                Instant.now().truncatedTo(ChronoUnit.MILLIS),
                recortar(ipDe(peticion), 45),
                recortar(peticion.getHeader("User-Agent"), 255),
                metodo,
                recortar(ruta, 255),
                operacion(metodo, ruta, estado),
                recortar(accionDe(peticion), 150),
                recortar(entidadDe(ruta), 80),
                recortar(idEntidadDe(peticion, ruta), 80),
                estado,
                recortar(datos(peticion, cuerpo), MAXIMO_DATOS));
    }

    /** Código legible de la operación para filtrar la bitácora. */
    static String operacion(String metodo, String ruta, int estado) {
        if ("/api/auth/login".equals(ruta)) {
            return estado < 400 ? "INICIO_SESION" : "INICIO_SESION_FALLIDO";
        }
        if ("/api/auth/logout".equals(ruta)) {
            return "CIERRE_SESION";
        }
        if (estado == HttpStatus.UNAUTHORIZED.value()) {
            return "NO_AUTENTICADO";
        }
        if (estado == HttpStatus.FORBIDDEN.value()) {
            return "ACCESO_DENEGADO";
        }
        if (ruta.startsWith("/api/auditoria/desbloquear")) {
            return "DESBLOQUEO_BITACORA";
        }
        if (ruta.matches("/api/auditoria(/empresas/\\d+)?/caja-negra")) {
            return "LECTURA_CAJA_NEGRA";
        }
        if (ruta.matches("/api/auditoria(/empresas/\\d+)?/verificar")) {
            return "VERIFICACION_BITACORA";
        }
        if (ruta.startsWith("/api/auditoria")) {
            return "CONSULTA_BITACORA";
        }
        return switch (metodo) {
            case "POST" -> "CREAR";
            case "PUT" -> "ACTUALIZAR";
            case "PATCH" -> "MODIFICAR";
            case "DELETE" -> "ELIMINAR";
            default -> "CONSULTAR";
        };
    }

    private String datos(HttpServletRequest peticion, String cuerpo) {
        if (cuerpo.isBlank()) {
            return null;
        }
        String tipo = peticion.getContentType();
        if (tipo == null || !tipo.toLowerCase().contains("json")) {
            return "[contenido " + (tipo == null ? "sin tipo" : tipo.split(";")[0]) + ", "
                    + peticion.getContentLengthLong() + " bytes]";
        }
        try {
            JsonNode nodo = json.readTree(cuerpo);
            enmascarar(nodo);
            return json.writeValueAsString(nodo);
        } catch (RuntimeException e) {
            return "[JSON inválido, " + cuerpo.length() + " caracteres]";
        }
    }

    /** Reemplaza el valor de cualquier campo sensible, en cualquier nivel del JSON. */
    static void enmascarar(JsonNode nodo) {
        if (nodo instanceof ObjectNode objeto) {
            for (Map.Entry<String, JsonNode> campo : objeto.properties()) {
                if (CAMPO_SENSIBLE.matcher(campo.getKey()).matches()) {
                    objeto.put(campo.getKey(), "***");
                } else {
                    enmascarar(campo.getValue());
                }
            }
        } else if (nodo != null && nodo.isArray()) {
            nodo.forEach(AuditoriaFilter::enmascarar);
        }
    }

    private String correoDelCuerpo(String cuerpo) {
        try {
            JsonNode email = json.readTree(cuerpo).path("email");
            return email.isString() ? email.asString().trim().toLowerCase() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Long empresaDe(Object claim) {
        if (claim instanceof Number numero) {
            return numero.longValue();
        }
        if (claim instanceof String texto && !texto.isBlank()) {
            try {
                return Long.parseLong(texto.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static String accionDe(HttpServletRequest peticion) {
        Object handler = peticion.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE);
        if (handler instanceof HandlerMethod metodo) {
            return metodo.getBeanType().getSimpleName() + "." + metodo.getMethod().getName();
        }
        return null;
    }

    /** Primer segmento después de /api/, p. ej. "articulos" o "users". */
    static String entidadDe(String ruta) {
        String[] partes = ruta.substring("/api/".length()).split("/");
        return partes.length == 0 || partes[0].isBlank() ? null : partes[0];
    }

    @SuppressWarnings("unchecked")
    private static String idEntidadDe(HttpServletRequest peticion, String ruta) {
        Object variables = peticion.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (variables instanceof Map<?, ?> mapa && !mapa.isEmpty()) {
            Object id = ((Map<String, Object>) mapa).get("id");
            return String.valueOf(id != null ? id : mapa.values().iterator().next());
        }
        for (String parte : ruta.split("/")) {
            if (NUMERO.matcher(parte).matches()) {
                return parte;
            }
        }
        return null;
    }

    private static String ipDe(HttpServletRequest peticion) {
        String reenviada = peticion.getHeader("X-Forwarded-For");
        if (reenviada != null && !reenviada.isBlank()) {
            return reenviada.split(",")[0].trim();
        }
        String remota = peticion.getRemoteAddr();
        return remota == null || remota.isBlank() ? "desconocida" : remota;
    }

    private static String rutaDe(HttpServletRequest peticion) {
        return peticion.getRequestURI().substring(peticion.getContextPath().length());
    }

    private static String recortar(String valor, int maximo) {
        return valor == null || valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }
}
