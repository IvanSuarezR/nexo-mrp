package bo.edu.uagrm.nexomrp.config.tenant;

/**
 * Almacén ThreadLocal para el contexto de tenant (empresa) de la petición actual.
 */
public final class TenantContext {

    public static final Long DEFAULT_TENANT_ID = 1L;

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
