package bo.edu.uagrm.nexomrp.config.tenant;

import org.springframework.core.task.TaskDecorator;
import org.springframework.lang.NonNull;

/**
 * Decorador de tareas para propagar el contexto multi-tenant (empresaId, superAdmin)
 * desde el hilo que dispara una tarea asíncrona hacia el hilo del pool de ejecución.
 *
 * <p>Garantiza que el hilo de destino limpie su contexto en el bloque {@code finally}
 * para evitar contaminación de hilos reutilizados en el pool de conexiones/ejecutores.</p>
 */
public class TenantAwareTaskDecorator implements TaskDecorator {

    @Override
    @NonNull
    public Runnable decorate(@NonNull Runnable runnable) {
        Long tenantId = TenantContext.getTenantId();
        boolean isSuperAdmin = TenantContext.isSuperAdmin();

        return () -> {
            try {
                if (tenantId != null) {
                    TenantContext.set(tenantId, isSuperAdmin);
                }
                runnable.run();
            } finally {
                TenantContext.clear();
            }
        };
    }
}
