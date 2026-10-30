package bo.edu.uagrm.nexomrp.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
            Environment environment) {
        this.rolBaseService = rolBaseService;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
        this.superAdminEmail = SuperAdminConfiguration.email(environment);
        this.superAdminPassword = SuperAdminConfiguration.password(environment);
    }

    @Override
    public void run(ApplicationArguments args) {
        TenantContext.runAs(1L, () -> {
            rolBaseService.asegurarRolesBase();
            if (superAdminPassword == null || superAdminPassword.isBlank()) {
                if (environment.acceptsProfiles(Profiles.of("prod"))) {
                    throw new IllegalStateException(
                            "Falta SUPER_ADMIN_PASSWORD (o el alias SUPERADMIN_PASSWORD); es obligatoria en el perfil prod.");
                }
                LOGGER.warn("La cuenta SUPER_ADMIN queda desactivada porque no se configuró "
                        + "SUPER_ADMIN_PASSWORD (también se acepta el alias SUPERADMIN_PASSWORD).");
                return;
            }
            rolBaseService.asegurarSuperAdmin(superAdminEmail, superAdminPassword, passwordEncoder);
        });
    }
}
