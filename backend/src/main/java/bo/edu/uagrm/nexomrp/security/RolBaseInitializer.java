package bo.edu.uagrm.nexomrp.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

/** Crea los roles base y asegura el SUPER_ADMIN usando secretos inyectados del entorno. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RolBaseInitializer implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(RolBaseInitializer.class);

    private final RolBaseService rolBaseService;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;
    private final String superAdminEmail;
    private final String superAdminPassword;

    public RolBaseInitializer(
            RolBaseService rolBaseService,
            PasswordEncoder passwordEncoder,
            Environment environment,
            @Value("${SUPERADMIN_EMAIL:superadmin@nexomrp.com}") String superAdminEmail,
            @Value("${SUPERADMIN_PASSWORD:}") String superAdminPassword) {
        this.rolBaseService = rolBaseService;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
        this.superAdminEmail = superAdminEmail;
        this.superAdminPassword = superAdminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        TenantContext.runAs(1L, () -> {
            rolBaseService.asegurarRolesBase();
            if (superAdminPassword == null || superAdminPassword.isBlank()) {
                if (environment.acceptsProfiles(Profiles.of("prod"))) {
                    throw new IllegalStateException(
                            "Falta la variable de entorno SUPERADMIN_PASSWORD; es obligatoria en el perfil prod.");
                }
            LOGGER.warn("No se creó el usuario SUPER_ADMIN inicial porque no se configuró SUPERADMIN_PASSWORD.");
            return;
        }
            rolBaseService.asegurarSuperAdmin(superAdminEmail, superAdminPassword, passwordEncoder);
        });
    }
}
