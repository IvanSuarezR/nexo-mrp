package bo.edu.uagrm.nexomrp.config.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;

/**
 * Superclase para entidades con aislamiento multi-tenant.
 *
 * <p>Mapea la columna {@code id_empresa} que las migraciones Flyway agregaron a las tablas del
 * Sprint 1 con {@code NOT NULL}. El valor se toma de {@link TenantContext} al persistir; fuera de
 * una petición (inicializadores, tareas programadas) se usa el tenant por defecto.</p>
 */
@MappedSuperclass
public abstract class TenantEntity {

    @org.hibernate.annotations.TenantId
    @Column(name = "id_empresa", nullable = false, updatable = false)
    private Long idEmpresa;

    @PrePersist
    void asignarEmpresa() {
        if (idEmpresa == null) {
            Long tenantId = TenantContext.getTenantId();
            if (tenantId != null) {
                idEmpresa = tenantId;
            } else {
                var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.isAuthenticated()
                        && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
                    throw new IllegalStateException("Operación rechazada: no se puede persistir " + getClass().getSimpleName()
                            + " sin un contexto de tenant activo en una petición autenticada");
                }
                idEmpresa = TenantContext.DEFAULT_TENANT_ID;
            }
        }
    }

    public Long getIdEmpresa() {
        return idEmpresa;
    }

    public void setIdEmpresa(Long idEmpresa) {
        this.idEmpresa = idEmpresa;
    }
}
