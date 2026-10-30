package bo.edu.uagrm.nexomrp.config.tenant;

import java.io.IOException;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class TenantContextFilter extends OncePerRequestFilter {

    private final UsuarioRepository usuarioRepository;

    public TenantContextFilter(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        Long tenantId = null;
        boolean superAdmin = false;

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            if (authentication.getPrincipal() instanceof Jwt jwt) {
                tenantId = empresaIdDesdeClaim(jwt.getClaim("empresaId"));
                superAdmin = esSuperAdmin(jwt, authentication);
            } else {
                Usuario usuario = usuarioRepository.findByEmailIgnoreCase(authentication.getName())
                        .orElse(null);
                if (usuario != null) {
                    tenantId = usuario.getEmpresaId();
                    superAdmin = "SUPER_ADMIN".equalsIgnoreCase(usuario.getTipoUsuario());
                }
                superAdmin = superAdmin || tieneRolSuperAdmin(authentication);
            }
        }

        TenantContext.set(tenantId, superAdmin);
        try {
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private boolean esSuperAdmin(Jwt jwt, Authentication authentication) {
        String tipoUsuario = jwt.getClaimAsString("tipoUsuario");
        if ("SUPER_ADMIN".equalsIgnoreCase(tipoUsuario)) {
            return true;
        }
        return tieneRolSuperAdmin(authentication);
    }

    private boolean tieneRolSuperAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_SUPER_ADMIN".equals(authority.getAuthority())
                        || "SUPER_ADMIN".equals(authority.getAuthority()));
    }

    private Long empresaIdDesdeClaim(Object claim) {
        if (claim instanceof Number number) {
            return number.longValue();
        }
        if (claim instanceof String value && !value.isBlank()) {
            try {
                return Long.parseLong(value.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
