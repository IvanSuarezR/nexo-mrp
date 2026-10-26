package bo.edu.uagrm.nexomrp.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Crea los roles base si faltan (por ejemplo en H2 local, donde Flyway está desactivado). */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RolBaseInitializer implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(RolBaseInitializer.class);

    private final RolBaseService rolBaseService;
    private final PasswordEncoder passwordEncoder;
    private final String superAdminEmail;
    private final String superAdminPassword;

    public RolBaseInitializer(
            RolBaseService rolBaseService,
            PasswordEncoder passwordEncoder,
            @Value("${app.super-admin.email:superadmin@nexomrp.com}") String superAdminEmail,
            @Value("${app.super-admin.password:}") String superAdminPassword) {
        this.rolBaseService = rolBaseService;
        this.passwordEncoder = passwordEncoder;
        this.superAdminEmail = superAdminEmail;
        this.superAdminPassword = superAdminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        rolBaseService.asegurarRolesBase();
        if (superAdminPassword == null || superAdminPassword.isBlank()) {
            LOGGER.warn("No se creó el usuario SUPER_ADMIN inicial; configure SUPER_ADMIN_PASSWORD.");
            return;
        }
        rolBaseService.asegurarSuperAdmin(superAdminEmail, superAdminPassword, passwordEncoder);
    }
}
