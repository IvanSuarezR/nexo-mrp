package bo.edu.uagrm.nexomrp.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class InitialAdminCredentialSynchronizer implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(InitialAdminCredentialSynchronizer.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public InitialAdminCredentialSynchronizer(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.initial-admin.email}") String adminEmail,
            @Value("${app.initial-admin.password:}") String adminPassword,
            Environment environment) {
        String superAdminEmail = SuperAdminConfiguration.email(environment);
        if (adminEmail != null && adminEmail.trim().equalsIgnoreCase(superAdminEmail.trim())) {
            throw new IllegalStateException(
                    "app.initial-admin.email no puede coincidir con el email configurado para SUPER_ADMIN.");
        }
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminPassword == null || adminPassword.isBlank()) {
            return;
        }

        Usuario admin = usuarioRepository.findByEmailIgnoreCase(adminEmail).orElse(null);
        if (admin == null) {
            LOGGER.info("La cuenta administrativa inicial ya no usa el correo configurado; se omite la sincronizacion");
            return;
        }

        if (RolBaseService.SUPER_ADMIN.equalsIgnoreCase(admin.getTipoUsuario())) {
            return;
        }

        if (!admin.isCredencialInicial()) {
            return;
        }

        if (!passwordEncoder.matches(adminPassword, admin.getPasswordHash())) {
            admin.cambiarPasswordHashYRevocarTokens(passwordEncoder.encode(adminPassword));
            usuarioRepository.save(admin);
            LOGGER.info("Credencial de la cuenta administrativa inicial sincronizada desde Secret Manager");
        }
    }
}
