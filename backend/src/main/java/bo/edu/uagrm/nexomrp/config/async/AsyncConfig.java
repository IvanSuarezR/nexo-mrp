package bo.edu.uagrm.nexomrp.config.async;

import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import bo.edu.uagrm.nexomrp.config.tenant.TenantAwareTaskDecorator;

/**
 * Configuración para la ejecución asíncrona (@Async) de tareas.
 * Configura un ThreadPoolTaskExecutor predeterminado con {@link TenantAwareTaskDecorator}
 * para propagar de forma segura el contexto multi-tenant entre hilos.
 */
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    @Bean(name = "taskExecutor")
    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("nexo-async-");
        executor.setTaskDecorator(new TenantAwareTaskDecorator());
        executor.initialize();
        return executor;
    }
}
