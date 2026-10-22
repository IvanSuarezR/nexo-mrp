package bo.edu.uagrm.nexomrp.config.tenant;

import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class TenantInterceptor implements HandlerInterceptor {

    public static final String TENANT_HEADER = "X-Tenant-Id";

    @Override
    public boolean preHandle(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull Object handler) {

        Long tenantId = null;
        boolean isSuperAdmin = false;

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            // Revisar si es SUPER_ADMIN
            String tipoUsuario = jwt.getClaimAsString("tipoUsuario");
            if ("SUPER_ADMIN".equalsIgnoreCase(tipoUsuario)) {
                isSuperAdmin = true;
            }

            // Extraer claim empresaId
            Object empresaClaim = jwt.getClaim("empresaId");
            if (empresaClaim instanceof Number number) {
                tenantId = number.longValue();
            } else if (empresaClaim instanceof String str && !str.isBlank()) {
                try {
                    tenantId = Long.parseLong(str);
                } catch (NumberFormatException ignored) {
                }
            }
        }

        // Revisar cabecera HTTP SOLO si es superadmin operando sobre un tenant
        if (isSuperAdmin) {
            String headerVal = request.getHeader(TENANT_HEADER);
            if (headerVal != null && !headerVal.isBlank()) {
                try {
                    tenantId = Long.parseLong(headerVal.trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }

        // Retrocompatibilidad con Sprint 1 y ejecuciones locales: si no hay tenant explícito, usar DEFAULT
        if (tenantId == null && !isSuperAdmin) {
            tenantId = TenantContext.DEFAULT_TENANT_ID;
        }

        TenantContext.set(tenantId, isSuperAdmin);
        return true;
    }

    @Override
    public void afterCompletion(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull Object handler,
            @Nullable Exception ex) {
        TenantContext.clear();
    }
}
