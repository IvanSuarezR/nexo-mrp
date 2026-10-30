package bo.edu.uagrm.nexomrp.config.tenant;

import java.util.Objects;

/**
 * Almacén ThreadLocal para el contexto de tenant (empresa) de la petición actual.
 */
public final class TenantContext {

    private static final ThreadLocal<Long> CURRENT_TENANT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> IS_SUPER_ADMIN = ThreadLocal.withInitial(() -> false);

    private TenantContext() {
    }

    public static void setTenantId(Long tenantId) {
        CURRENT_TENANT.set(tenantId);
    }

    public static void set(Long tenantId, boolean superAdmin) {
        CURRENT_TENANT.set(tenantId);
        IS_SUPER_ADMIN.set(superAdmin);
    }

    public static Long getTenantId() {
        return CURRENT_TENANT.get();
    }

    public static Long requireTenantId() {
        Long tenantId = CURRENT_TENANT.get();
        if (tenantId == null) {
            throw new IllegalStateException("Falta un tenant explícito para esta operación.");
        }
        return tenantId;
    }

    /** Ejecuta una operación de bootstrap bajo un tenant explícito y restaura el contexto anterior. */
    public static void runAs(Long tenantId, Runnable operation) {
        Objects.requireNonNull(tenantId, "El tenant de bootstrap es obligatorio.");
        Objects.requireNonNull(operation, "La operación de bootstrap es obligatoria.");
        if (tenantId <= 0) {
            throw new IllegalArgumentException("El tenant de bootstrap debe ser positivo.");
        }
        Long previousTenant = CURRENT_TENANT.get();
        boolean previousSuperAdmin = isSuperAdmin();
        set(tenantId, false);
        try {
            operation.run();
        } finally {
            if (previousTenant == null) {
                clear();
            } else {
                set(previousTenant, previousSuperAdmin);
            }
        }
    }

    public static Long getId() {
        return CURRENT_TENANT.get();
    }

    public static boolean isSuperAdmin() {
        return Boolean.TRUE.equals(IS_SUPER_ADMIN.get());
    }

    public static void clear() {
        CURRENT_TENANT.remove();
        IS_SUPER_ADMIN.remove();
    }
}
