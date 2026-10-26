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

    private final org.springframework.beans.factory.ObjectProvider<bo.edu.uagrm.nexomrp.security.UsuarioRepository> usuarioRepositoryProvider;

    public TenantInterceptor(org.springframework.beans.factory.ObjectProvider<bo.edu.uagrm.nexomrp.security.UsuarioRepository> usuarioRepositoryProvider) {
        this.usuarioRepositoryProvider = usuarioRepositoryProvider;
    }

    @Override
    public boolean preHandle(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull Object handler) throws Exception {

        Long tenantId = null;
        boolean isSuperAdmin = false;

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
            if (authentication.getPrincipal() instanceof Jwt jwt) {
                String tipoUsuario = jwt.getClaimAsString("tipoUsuario");
                var roles = jwt.getClaimAsStringList("roles");
                if ("SUPER_ADMIN".equalsIgnoreCase(tipoUsuario)
                        || (roles != null && roles.stream().anyMatch("SUPER_ADMIN"::equalsIgnoreCase))) {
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
            } else {
                // Autenticaciones no-JWT (ej. MockMvc .with(user(...)) en tests)
                var userRepo = usuarioRepositoryProvider.getIfAvailable();
                if (userRepo != null) {
                    var userOpt = userRepo.findByEmailIgnoreCase(authentication.getName());
                    if (userOpt.isPresent()) {
                        var u = userOpt.get();
                        tenantId = u.getEmpresaId();
                        isSuperAdmin = "SUPER_ADMIN".equalsIgnoreCase(u.getTipoUsuario());
                    }
                }
                isSuperAdmin = isSuperAdmin || authentication.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_SUPER_ADMIN".equals(authority.getAuthority())
                                || "SUPER_ADMIN".equals(authority.getAuthority()));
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

        // En peticiones autenticadas: usuario no SUPER_ADMIN sin tenant => rechazar
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)
                && !isSuperAdmin
                && tenantId == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Acceso denegado: falta contexto de tenant (empresaId)");
            return false;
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
