package bo.edu.uagrm.nexomrp.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import bo.edu.uagrm.nexomrp.empresa.Empresa;

@Component
public class TenantContext {

    public Long getCurrentEmpresaId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            Long defaultEmpresaId = Empresa.defaultEmpresa() != null ? Empresa.defaultEmpresa().getId() : null;
            return defaultEmpresaId;
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof Jwt jwt) {
            Object claim = jwt.getClaim("idEmpresa");
            if (claim == null) {
                Long defaultEmpresaId = Empresa.defaultEmpresa() != null ? Empresa.defaultEmpresa().getId() : null;
                return defaultEmpresaId;
            }
            if (claim instanceof Number number) {
                return number.longValue();
            }
            return Long.valueOf(claim.toString());
        }

        Long defaultEmpresaId = Empresa.defaultEmpresa() != null ? Empresa.defaultEmpresa().getId() : null;
        return defaultEmpresaId;
    }

    public void requireTenantAccess() {
        Long empresaId = getCurrentEmpresaId();
        if (empresaId == null) {
            throw new AccessDeniedException("Este endpoint requiere un tenant activo. El usuario SUPER_ADMIN no puede acceder a datos de empresa.");
        }
    }
}
