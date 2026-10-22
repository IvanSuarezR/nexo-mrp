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
        boolean activa = opt.isPresent()
                && "ACTIVA".equalsIgnoreCase(opt.get().getEstado())
                && !opt.get().getFechaFin().isBefore(LocalDate.now());

        if (!activa) {
            enviarErrorSuscripcion(response);
            return false;
        }

        return true;
    }

    private boolean isExemptUri(String uri) {
        return uri.startsWith("/api/auth/")
                || uri.startsWith("/api/saas/")
                || uri.startsWith("/actuator/")
                || uri.startsWith("/error")
                || uri.startsWith("/h2-console");
    }

    private void enviarErrorSuscripcion(HttpServletResponse response) throws IOException {
        response.setStatus(402); // HTTP 402 Payment Required
        response.setContentType("application/problem+json;charset=UTF-8");
        response.getWriter().write("""
            {
              "type": "about:blank",
              "title": "Suscripción inactiva o vencida",
              "status": 402,
              "detail": "La empresa no cuenta con una suscripción activa o ha vencido. Regularice su suscripción para continuar operando.",
              "codigo": "SUSCRIPCION_INACTIVA"
            }
            """);
    }
}
