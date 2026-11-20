package bo.edu.uagrm.nexomrp.saas.security;

import java.io.IOException;
import java.util.Locale;
import java.util.Optional;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class PlanModuleInterceptor implements HandlerInterceptor {

    private final SuscripcionEmpresaRepository suscripcionEmpresaRepository;

    public PlanModuleInterceptor(SuscripcionEmpresaRepository suscripcionEmpresaRepository) {
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
    }

    @Override
    public boolean preHandle(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull Object handler) throws Exception {

        String uri = request.getRequestURI();

        // 1. Determinar si la URI requiere un módulo específico del plan
        String requiredModule = determineRequiredModule(uri);
        if (requiredModule == null) {
            return true;
        }

        // 2. SUPER_ADMIN está exento de gating por plan
        if (TenantContext.isSuperAdmin()) {
            return true;
        }

        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return true;
        }

        // 3. Obtener suscripción y plan activo del tenant
        Optional<SuscripcionEmpresa> opt = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(tenantId);
        if (opt.isEmpty()) {
            enviarErrorModulo(response, "DESCONOCIDO", requiredModule);
            return false;
        }

        PlanSuscripcion plan = opt.get().getPlan();
        if (plan == null) {
            enviarErrorModulo(response, "SIN_PLAN", requiredModule);
            return false;
        }

        boolean tieneModulo = plan.getModulos() != null
                && plan.getModulos().contains(requiredModule.toUpperCase(Locale.ROOT));

        if (!tieneModulo) {
            enviarErrorModulo(response, plan.getNombre(), requiredModule);
            return false;
        }

        return true;
    }

    private String determineRequiredModule(String uri) {
        if (uri.startsWith("/api/mrp")) {
            return "MOTOR_MRP";
        }
        if (uri.startsWith("/api/mps")) {
            return "MPS";
        }
        if (uri.startsWith("/api/pedidos-clientes")) {
            return "DEMANDA_PEDIDOS";
        }
        if (uri.startsWith("/api/proveedores")) {
            return "PROVEEDORES";
        }
        if (uri.startsWith("/api/reportes")) {
            return "REPORTES";
        }
        if (uri.startsWith("/api/notificaciones")) {
            return "NOTIFICACIONES";
        }
        if (uri.startsWith("/api/respaldos")) {
            return "RESPALDOS";
        }
        // Sprint 3: órdenes de compra, recepción y evaluación van con los proveedores (Básico en adelante).
        if (uri.startsWith("/api/compras")) {
            return "PROVEEDORES";
        }
        // Sprint 3: pronóstico, parámetros sugeridos y anomalías con IA (Avanzado).
        if (uri.startsWith("/api/ia")) {
            return "REPORTES_IA";
        }
        // Sprint 3: órdenes de producción con la producción básica (todos los planes).
        if (uri.startsWith("/api/produccion")) {
            return "PRODUCCION_BASICA";
        }
        return null;
    }

    private void enviarErrorModulo(HttpServletResponse response, String planNombre, String requiredModule) throws IOException {
        response.setStatus(403);
        response.setContentType("application/problem+json;charset=UTF-8");
        String detalle = String.format(
                "El plan actual de su empresa (%s) no incluye el módulo '%s'. Actualice su suscripción para acceder a esta funcionalidad.",
                planNombre != null ? planNombre : "Actual",
                requiredModule
        );

        response.getWriter().write("""
            {
              "type": "about:blank",
              "title": "Módulo no contratado",
              "status": 403,
              "detail": "%s",
              "codigo": "MODULO_NO_CONTRATADO",
              "moduloRequerido": "%s"
            }
            """.formatted(detalle, requiredModule));
    }
}
