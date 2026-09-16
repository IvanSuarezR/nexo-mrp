package bo.edu.uagrm.nexomrp.bootstrap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.config.AppProperties;
import bo.edu.uagrm.nexomrp.user.UserAccount;
import bo.edu.uagrm.nexomrp.user.UserRepository;
import bo.edu.uagrm.nexomrp.user.UserRole;

@Component
public class BootstrapAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

    private final AppProperties properties;
    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;

    public BootstrapAdmin(AppProperties properties, UserRepository repository, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppProperties.BootstrapAdmin admin = properties.bootstrapAdmin();
        if (!admin.enabled() || repository.existsByEmailIgnoreCase(admin.email())) {
            return;
        }

        repository.save(new UserAccount(
                admin.name(), admin.email().toLowerCase(), passwordEncoder.encode(admin.password()),
                UserRole.ADMINISTRADOR));
        log.info("Usuario administrador inicial creado: {}", admin.email());
    }
}

