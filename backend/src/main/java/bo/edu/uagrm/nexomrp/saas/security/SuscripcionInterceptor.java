package bo.edu.uagrm.nexomrp.saas.security;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Optional;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class SuscripcionInterceptor implements HandlerInterceptor {

    private final SuscripcionEmpresaRepository suscripcionEmpresaRepository;

    public SuscripcionInterceptor(SuscripcionEmpresaRepository suscripcionEmpresaRepository) {
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
    }

    @Override
    public boolean preHandle(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull Object handler) throws Exception {

        String uri = request.getRequestURI();

        // Rutas públicas y de sistema exentas
        if (isExemptUri(uri)) {
            return true;
        }

        // Una empresa bloqueada conserva sus colores y su logo: leerlos no es operar
        if ("GET".equalsIgnoreCase(request.getMethod()) && uri.startsWith("/api/tenant/ui-config")) {
            return true;
        }

        // SUPER_ADMIN exento de restricciones de suscripción
        if (TenantContext.isSuperAdmin()) {
            return true;
        }

        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            // Si no hay tenant resuelto, TenantInterceptor o Spring Security ya gestionan el acceso
            return true;
        }

        Optional<SuscripcionEmpresa> opt = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(tenantId);
        if (opt.isEmpty()) {
            enviarErrorSuscripcion(response, null);
            return false;
        }

        SuscripcionEmpresa suscripcion = opt.get();
        boolean esGratis = suscripcion.getPlan() != null && suscripcion.getPlan().esGratis();
        boolean estadoActivo = "ACTIVA".equalsIgnoreCase(suscripcion.getEstado());

        boolean activa;
        if (!estadoActivo) {
            activa = false;
        } else if (esGratis) {
            activa = true;
        } else if (suscripcion.getFechaFin() == null) {
            activa = false;
        } else {
            activa = !suscripcion.getFechaFin().isBefore(LocalDate.now());
        }

        if (!activa) {
            enviarErrorSuscripcion(response, suscripcion.getEstado());
            return false;
        }

        return true;
    }

    private boolean isExemptUri(String uri) {
        return uri.startsWith("/api/auth/")
                || uri.startsWith("/api/saas/")
                || uri.startsWith("/api/public/")
                // Con la suscripción vencida también hay que poder preguntar cómo renovarla.
                || uri.startsWith("/api/ayuda")
                || uri.startsWith("/actuator/")
                || uri.startsWith("/error")
                || uri.startsWith("/h2-console");
    }

    private void enviarErrorSuscripcion(HttpServletResponse response, String estado) throws IOException {
        response.setStatus(402); // HTTP 402 Payment Required
        response.setContentType("application/problem+json;charset=UTF-8");
        boolean pendiente = "PENDIENTE_VERIFICACION".equalsIgnoreCase(estado);
        String titulo = pendiente ? "Suscripción pendiente de verificación" : "Suscripción inactiva o vencida";
        String detalle = pendiente
                ? "El pago por QR/Transferencia está pendiente de verificación por el administrador. Regularice o espere la aprobación para operar."
                : "La empresa no cuenta con una suscripción activa o ha vencido. Regularice su suscripción para continuar operando.";
        String codigo = pendiente ? "SUSCRIPCION_PENDIENTE_VERIFICACION" : "SUSCRIPCION_INACTIVA";

        response.getWriter().write("""
            {
              "type": "about:blank",
              "title": "%s",
              "status": 402,
              "detail": "%s",
              "codigo": "%s"
            }
            """.formatted(titulo, detalle, codigo));
    }
}
