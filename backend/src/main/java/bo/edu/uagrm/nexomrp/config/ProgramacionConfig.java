package bo.edu.uagrm.nexomrp.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Tareas periódicas: volcado de la bitácora cifrada y respaldos automáticos. */
@Configuration
@EnableScheduling
public class ProgramacionConfig {
}
