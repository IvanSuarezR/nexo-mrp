package bo.edu.uagrm.nexomrp.config.tenant;

import java.util.Map;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;

/**
 * Resuelve el identificador de tenant para el aislamiento automático de Hibernate vía {@code @TenantId}.
 * Si no hay tenant en el contexto actual, retorna el centinela {@code -1L} para garantizar
 * que una consulta no autorizada nunca coincida con filas de una empresa real.
 */
@Component
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<Long>, HibernatePropertiesCustomizer {

    public static final Long NO_TENANT_SENTINEL = -1L;

    @Override
    public Long resolveCurrentTenantIdentifier() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
            // Petición autenticada sin tenant -> centinela fail-closed
            return NO_TENANT_SENTINEL;
        }
        // Contexto de sistema / inicialización sin autenticar -> tenant por defecto
        return TenantContext.DEFAULT_TENANT_ID;
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }

    @Override
    public void customize(Map<String, Object> hibernateProperties) {
        hibernateProperties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
