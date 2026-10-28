package bo.edu.uagrm.nexomrp.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@SpringBootTest(properties = {
        "app.rate-limit.max-requests=100000",
        "app.password-recovery.rate-limit.max-requests=100000",
        "app.password-recovery.rate-limit.window=PT1M",
        "app.password-recovery.mail-enabled=false"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PasswordRecoveryIntegrationTest.TestMailConfiguration.class)
class PasswordRecoveryIntegrationTest {

    private static final String PASSWORD_INICIAL = "InicialSegura123!";
    private static final String PASSWORD_NUEVA = "NuevaSegura456!";
    private static final String MENSAJE_SOLICITUD =
            "Si la cuenta existe, recibirás instrucciones para restablecer la contraseña.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordRecoveryTokenRepository tokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private CapturingPasswordRecoveryEmailSender emailSender;

    private Usuario usuarioA;
    private Usuario usuarioB;

    @BeforeEach
    void setUp() {
        TenantContext.clear();
        tokenRepository.deleteAll();
        String suffix = UUID.randomUUID().toString().replace("-", "");
        usuarioA = crearUsuario("a-" + suffix + "@example.test", 101L);
        usuarioB = crearUsuario("b-" + suffix + "@example.test", 202L);
        emailSender.limpiar();
    }

    @AfterEach
    void limpiarTenant() {
        TenantContext.clear();
        // Los tokens apuntan a usuarios: si quedan, otras pruebas no pueden borrar los usuarios.
        tokenRepository.deleteAll();
    }

    @Test
    void solicitudRespondeIgualParaCorreoExistenteEInexistenteYGuardaSoloHash() throws Exception {
        String respuestaExistente = mockMvc.perform(post("/api/auth/recuperar-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonEmail(usuarioA.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(MENSAJE_SOLICITUD))
                .andReturn().getResponse().getContentAsString();

        Delivery entrega = emailSender.esperarEntrega();
        String hash = hash(entrega.token());
        assertThat(entrega.correo()).isEqualTo(usuarioA.getEmail());
        assertThat(tokenRepository.findById(hash)).isPresent();
        assertThat(tokenRepository.findById(entrega.token())).isEmpty();
        assertThat(respuestaExistente).doesNotContain(entrega.token());

        String respuestaInexistente = mockMvc.perform(post("/api/auth/recuperar-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonEmail("no-existe@example.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(MENSAJE_SOLICITUD))
                .andReturn().getResponse().getContentAsString();

        assertThat(respuestaInexistente).isEqualTo(respuestaExistente);
        assertThat(emailSender.poll()).isNull();
    }

    @Test
    void cambiarPasswordConsumeTokenRevocaJwtYNoPermiteCambiarTenantConCabecera() throws Exception {
        String tokenA = iniciarSesion(usuarioA.getEmail(), PASSWORD_INICIAL);
        String tokenB = iniciarSesion(usuarioB.getEmail(), PASSWORD_INICIAL);

        mockMvc.perform(post("/api/auth/recuperar-password")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("X-Tenant-Id", usuarioB.getEmpresaId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonEmail(usuarioA.getEmail())))
                .andExpect(status().isOk());
        String tokenRecuperacion = emailSender.esperarEntrega().token();

        mockMvc.perform(post("/api/auth/confirmar-recuperacion")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("X-Tenant-Id", usuarioB.getEmpresaId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonConfirmacion(tokenRecuperacion, PASSWORD_NUEVA, usuarioB.getEmpresaId())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk());
        iniciarSesion(usuarioA.getEmail(), PASSWORD_NUEVA);
        iniciarSesion(usuarioB.getEmail(), PASSWORD_INICIAL);
        assertThat(usuarioRepository.findById(usuarioA.getId()).orElseThrow().getTokenVersion()).isEqualTo(1);
        assertThat(usuarioRepository.findById(usuarioB.getId()).orElseThrow().getTokenVersion()).isZero();
    }

    @Test
    void correoYPasswordSinTokenNoCambianLaCredencial() throws Exception {
        mockMvc.perform(post("/api/auth/recuperar-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"nuevaPassword\":\"Atacante123!\"}"
                                .formatted(usuarioA.getEmail())))
                .andExpect(status().isOk());

        iniciarSesion(usuarioA.getEmail(), PASSWORD_INICIAL);
        MvcResult accesoConPasswordImpuesto = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin(usuarioA.getEmail(), "Atacante123!")))
                .andReturn();
        assertThat(accesoConPasswordImpuesto.getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void rechazaTokenInvalidoExpiradoYReutilizado() throws Exception {
        mockMvc.perform(post("/api/auth/confirmar-recuperacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonConfirmacion("token-invalido", PASSWORD_NUEVA, null)))
                .andExpect(status().isBadRequest());

        String expirado = "token-expirado-" + UUID.randomUUID();
        Instant ahora = Instant.now();
        tokenRepository.save(new PasswordRecoveryToken(hash(expirado), usuarioA, ahora.minusSeconds(3600),
                ahora.minusSeconds(1)));
        mockMvc.perform(post("/api/auth/confirmar-recuperacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonConfirmacion(expirado, PASSWORD_NUEVA, null)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/recuperar-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonEmail(usuarioA.getEmail())))
                .andExpect(status().isOk());
        String token = emailSender.esperarEntrega().token();
        mockMvc.perform(post("/api/auth/confirmar-recuperacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonConfirmacion(token, PASSWORD_NUEVA, null)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/confirmar-recuperacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonConfirmacion(token, "OtraNueva789!", null)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void dosPeticionesConcurrentesSoloConsumenUnaVezElMismoToken() throws Exception {
        mockMvc.perform(post("/api/auth/recuperar-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonEmail(usuarioA.getEmail())))
                .andExpect(status().isOk());
        String token = emailSender.esperarEntrega().token();

        CountDownLatch preparadas = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            var primera = executor.submit(() -> confirmarConcurrente(token, preparadas, iniciar));
            var segunda = executor.submit(() -> confirmarConcurrente(token, preparadas, iniciar));
            assertThat(preparadas.await(5, TimeUnit.SECONDS)).isTrue();
            iniciar.countDown();
            int statusPrimera = primera.get(15, TimeUnit.SECONDS);
            int statusSegunda = segunda.get(15, TimeUnit.SECONDS);
            assertThat(java.util.List.of(statusPrimera, statusSegunda))
                    .containsExactlyInAnyOrder(200, 400);
        }
    }

    private int confirmarConcurrente(String token, CountDownLatch preparadas, CountDownLatch iniciar) throws Exception {
        preparadas.countDown();
        assertThat(iniciar.await(5, TimeUnit.SECONDS)).isTrue();
        return mockMvc.perform(post("/api/auth/confirmar-recuperacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonConfirmacion(token, PASSWORD_NUEVA, null)))
                .andReturn().getResponse().getStatus();
    }

    private Usuario crearUsuario(String email, Long empresaId) {
        Usuario usuario = new Usuario("Usuario", "Prueba", email, passwordEncoder.encode(PASSWORD_INICIAL));
        usuario.setEmpresaId(empresaId);
        usuario.setTipoUsuario("TENANT_USER");
        return usuarioRepository.save(usuario);
    }

    private String iniciarSesion(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private static String jsonEmail(String email) {
        return "{\"email\":\"%s\"}".formatted(email);
    }

    private static String jsonLogin(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private static String jsonConfirmacion(String token, String password, Long empresaId) {
        String empresa = empresaId == null ? "" : ",\"empresaId\":" + empresaId;
        return "{\"token\":\"%s\",\"nuevaPassword\":\"%s\"%s}"
                .formatted(token, password, empresa);
    }

    private static String hash(String token) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    @TestConfiguration
    static class TestMailConfiguration {
        @Bean
        CapturingPasswordRecoveryEmailSender testPasswordRecoveryEmailSender() {
            return new CapturingPasswordRecoveryEmailSender();
        }
    }

    static class CapturingPasswordRecoveryEmailSender implements PasswordRecoveryEmailSender {
        private final LinkedBlockingQueue<Delivery> deliveries = new LinkedBlockingQueue<>();

        @Override
        public void enviar(String correoDestino, String token) {
            deliveries.add(new Delivery(correoDestino, token));
        }

        Delivery esperarEntrega() throws InterruptedException {
            Delivery delivery = deliveries.poll(5, TimeUnit.SECONDS);
            assertThat(delivery).as("Se esperaba el correo de recuperación de prueba").isNotNull();
            return delivery;
        }

        Delivery poll() {
            return deliveries.poll();
        }

        void limpiar() {
            deliveries.clear();
        }
    }

    record Delivery(String correo, String token) {
    }
}
