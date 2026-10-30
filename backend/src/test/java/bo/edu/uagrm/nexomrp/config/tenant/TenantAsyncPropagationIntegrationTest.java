package bo.edu.uagrm.nexomrp.config.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.test.context.ActiveProfiles;

/**
 * Prueba de integración para verificar la propagación del contexto multi-tenant
 * hacia hilos gestionados por @Async mediante TenantAwareTaskDecorator.
 */
@SpringBootTest
@ActiveProfiles("test")
public class TenantAsyncPropagationIntegrationTest {

    public static class AsyncProbeResult {
        private final Long tenantId;
        private final boolean isSuperAdmin;
        private final String threadName;

        public AsyncProbeResult(Long tenantId, boolean isSuperAdmin, String threadName) {
            this.tenantId = tenantId;
            this.isSuperAdmin = isSuperAdmin;
            this.threadName = threadName;
        }

        public Long getTenantId() {
            return tenantId;
        }

        public boolean isSuperAdmin() {
            return isSuperAdmin;
        }

        public String getThreadName() {
            return threadName;
        }
    }

    @Service
    public static class AsyncTenantProbeService {

        @Async
        public CompletableFuture<AsyncProbeResult> capturarContextoAsincrono() {
            AsyncProbeResult result = new AsyncProbeResult(
                    TenantContext.getTenantId(),
                    TenantContext.isSuperAdmin(),
                    Thread.currentThread().getName()
            );
            return CompletableFuture.completedFuture(result);
        }
    }

    @TestConfiguration
    public static class TestConfig {
        @Bean
        public AsyncTenantProbeService asyncTenantProbeService() {
            return new AsyncTenantProbeService();
        }
    }

    @Autowired
    private AsyncTenantProbeService probeService;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Propaga tenantId y superAdmin al hilo asíncrono y limpia el contexto en el hilo llamador y asíncrono")
    void propagaContextoTenantAHiloAsincrono() throws ExecutionException, InterruptedException, TimeoutException {
        // 1. Simular contexto de tenant en el hilo actual
        Long tenantEsperado = 100L;
        boolean superAdminEsperado = true;
        TenantContext.set(tenantEsperado, superAdminEsperado);

        // 2. Invocar método asíncrono
        CompletableFuture<AsyncProbeResult> future = probeService.capturarContextoAsincrono();
        AsyncProbeResult probeResult = future.get(5, TimeUnit.SECONDS);

        // 3. Verificar que el método se ejecutó en otro hilo del pool nexo-async
        assertThat(probeResult.getThreadName())
                .isNotEqualTo(Thread.currentThread().getName())
                .startsWith("nexo-async-");

        // 4. Verificar que dentro del hilo @Async el contexto de tenant fue propagado fielmente
        assertThat(probeResult.getTenantId()).isEqualTo(tenantEsperado);
        assertThat(probeResult.isSuperAdmin()).isEqualTo(superAdminEsperado);

        // 5. Limpiar hilo principal
        TenantContext.clear();

        // 6. Si se lanza una nueva tarea asíncrona sin tenant en el hilo llamador, el hilo asíncrono no debe retener residuos
        CompletableFuture<AsyncProbeResult> futureSinTenant = probeService.capturarContextoAsincrono();
        AsyncProbeResult probeResultSinTenant = futureSinTenant.get(5, TimeUnit.SECONDS);

        assertThat(probeResultSinTenant.getTenantId()).isNull();
        assertThat(probeResultSinTenant.isSuperAdmin()).isFalse();
    }
}
