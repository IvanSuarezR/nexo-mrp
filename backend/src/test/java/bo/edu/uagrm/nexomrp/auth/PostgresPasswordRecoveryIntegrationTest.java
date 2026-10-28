package bo.edu.uagrm.nexomrp.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@SpringBootTest(properties = {
        "app.jwt.secret=clave-de-prueba-postgres-suficientemente-larga-123456",
        "stripe.mock-enabled=true",
        "stripe.mock-allowed=true",
        "app.password-recovery.mail-enabled=false"
})
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
@EnabledIfEnvironmentVariable(named = "NEXOMRP_TEST_POSTGRES_URL", matches = ".+")
class PostgresPasswordRecoveryIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordRecoveryTokenRepository tokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PasswordRecoveryCodeSupport codeSupport;

    private Usuario usuario;

    @DynamicPropertySource
    static void postgresTestProperties(DynamicPropertyRegistry registry) {
        String url = System.getenv("NEXOMRP_TEST_POSTGRES_URL");
        String database = url.substring(url.lastIndexOf('/') + 1).split("\\?")[0].toLowerCase();
        if (!database.contains("test")) {
            throw new IllegalStateException(
                    "NEXOMRP_TEST_POSTGRES_URL debe apuntar a una base de datos aislada cuyo nombre incluya 'test'.");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username",
                () -> System.getenv().getOrDefault("NEXOMRP_TEST_POSTGRES_USERNAME", ""));
        registry.add("spring.datasource.password",
                () -> System.getenv().getOrDefault("NEXOMRP_TEST_POSTGRES_PASSWORD", ""));
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @BeforeEach
    void setUp() {
        TenantContext.clear();
        String email = "recovery-pg-" + UUID.randomUUID() + "@example.test";
        usuario = new Usuario("Usuario", "Postgres", email, passwordEncoder.encode("InicialSegura123!"));
        usuario.setEmpresaId(1L);
        usuario.setTipoUsuario("TENANT_USER");
        usuario = usuarioRepository.save(usuario);
    }

    @Test
    void postgresConsumeCodigoConcurrentementeUnaSolaVez() throws Exception {
        String codigo = "482913";
        String email = usuario.getEmail().trim().toLowerCase(Locale.ROOT);
        Instant ahora = Instant.now();
        tokenRepository.save(new PasswordRecoveryToken(
                HexFormat.of().formatHex(codeSupport.hashCodigo(codigo, email)),
                usuario, ahora, ahora.plusSeconds(600)));

        CountDownLatch preparadas = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            var primera = executor.submit(() -> confirmar(email, codigo, preparadas, iniciar));
            var segunda = executor.submit(() -> confirmar(email, codigo, preparadas, iniciar));
            assertThat(preparadas.await(5, TimeUnit.SECONDS)).isTrue();
            iniciar.countDown();
            assertThat(List.of(primera.get(15, TimeUnit.SECONDS), segunda.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 400);
        }
    }

    private int confirmar(String email, String codigo, CountDownLatch preparadas, CountDownLatch iniciar)
            throws Exception {
        preparadas.countDown();
        assertThat(iniciar.await(5, TimeUnit.SECONDS)).isTrue();
        String body = "{\"email\":\"%s\",\"codigo\":\"%s\",\"nuevaPassword\":\"NuevaSegura456!\"}"
                .formatted(email, codigo);
        return mockMvc.perform(post("/api/auth/confirmar-recuperacion")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andReturn().getResponse().getStatus();
    }
}