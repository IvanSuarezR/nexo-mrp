package bo.edu.uagrm.nexomrp.config.tenant;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * HU-49: el Super Admin administra la plataforma (empresas, planes, suscripciones y cuentas de
 * plataforma) y ese nivel no le da acceso a los datos operativos de ninguna empresa.
 *
 * <p>Se ejecuta después de {@link TenantInterceptor}: si la sesión es de Super Admin y la ruta no es
 * de la consola de plataforma, la petición se rechaza con 403 antes de llegar al controlador.
 */
@Component
public class PlataformaAccesoInterceptor implements HandlerInterceptor {

    static final String MENSAJE =
            "El Super Admin administra la plataforma y no accede a los datos operativos de las empresas.";

    /** Prefijos del API que forman la consola de plataforma. */
    static final List<String> RUTAS_PLATAFORMA = List.of(
            "/api/auth/",
            "/api/saas/",
            "/api/plataforma/",
            "/api/users",
            "/api/roles",
            "/api/auditoria",
            // El asistente del manual solo responde con las tareas de la plataforma al Super Admin.
            "/api/ayuda",
            "/api/system/",
            "/api/public/");

    /** Lecturas que la interfaz común hace con cualquier sesión y que no exponen datos de empresas. */
    static final List<String> LECTURAS_COMUNES = List.of("/api/tenant/ui-config");

    @Override
    public boolean preHandle(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull Object handler) throws IOException {
        if (!TenantContext.isSuperAdmin()) {
            return true;
        }
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        if (esRutaDePlataforma(ruta)
                || ("GET".equalsIgnoreCase(request.getMethod()) && LECTURAS_COMUNES.contains(ruta))) {
            return true;
        }
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"timestamp\":\"" + Instant.now() + "\",\"status\":403,"
                + "\"error\":\"Forbidden\",\"message\":\"" + MENSAJE + "\",\"path\":\"" + ruta.replace("\"", "") + "\"}");
        return false;
    }

    static boolean esRutaDePlataforma(String ruta) {
        return RUTAS_PLATAFORMA.stream().anyMatch(ruta::startsWith);
    }
}
