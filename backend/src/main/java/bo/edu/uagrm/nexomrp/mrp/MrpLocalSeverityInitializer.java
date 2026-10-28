package bo.edu.uagrm.nexomrp.mrp;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("local")
public class MrpLocalSeverityInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public MrpLocalSeverityInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        jdbcTemplate.update("""
                UPDATE mensaje_excepcion_mrp
                SET severidad = 'CRITICA'
                WHERE tipo_excepcion = 'LEAD_TIME_VENCIDO'
                  AND severidad <> 'CRITICA'
                """);
    }
}
