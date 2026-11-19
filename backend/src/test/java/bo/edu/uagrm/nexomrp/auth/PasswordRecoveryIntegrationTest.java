package bo.edu.uagrm.nexomrp.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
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

    private static final String URL_SOLICITAR = "/api/auth/recuperar-password";
    private static final String URL_CONFIRMAR = "/api/auth/confirmar-recuperacion";
    private static final String PASSWORD_INICIAL = "InicialSegura123!";
    private static final String PASSWORD_NUEVA = "NuevaSegura456!";
    private static final String MENSAJE_SOLICITUD = "Si la cuenta existe, recibirás instrucciones para restablecer la contraseña.";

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
    }

    // ---------------------------------------------------------------- solicitud

    @Test
    void solicitudRespondeIgualParaCorreoExistenteEInexistenteYGuardaSoloElHmac() throws Exception {
        String respuestaExistente = mockMvc.perform(post(URL_SOLICITAR)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonEmail(usuarioA.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(MENSAJE_SOLICITUD))
                .andReturn().getResponse().getContentAsString();

        Delivery entrega = emailSender.esperarEntrega();
        assertThat(entrega.correo()).isEqualTo(usuarioA.getEmail());
        assertThat(entrega.codigo()).matches("\\d{6}");
        assertThat(respuestaExistente).doesNotContain(entrega.codigo());

        PasswordRecoveryToken guardado = tokenRepository.findById(usuarioA.getId()).orElseThrow();
        assertThat(guardado.getCodigoHash())
                .hasSize(64)
                .isNotEqualTo(entrega.codigo())
                .isEqualTo(hashHex(entrega.codigo(), usuarioA.getEmail()));
        assertThat(guardado.getIntentos()).isZero();
        assertThat(guardado.getConsumidoEn()).isNull();
        assertThat(guardado.getExpiraEn())
                .isAfter(Instant.now().plusSeconds(480))
                .isBefore(Instant.now().plusSeconds(601));

        String respuestaInexistente = mockMvc.perform(post(URL_SOLICITAR)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonEmail("no-existe@example.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(MENSAJE_SOLICITUD))
                .andReturn().getResponse().getContentAsString();

        assertThat(respuestaInexistente).isEqualTo(respuestaExistente);
        assertThat(emailSender.poll()).isNull();
        assertThat(tokenRepository.count()).isEqualTo(1);
    }

    @Test
    void respetaElCooldownDeSesentaSegundosSinCambiarLaRespuesta() throws Exception {
        solicitar(usuarioA.getEmail());
        Delivery primera = emailSender.esperarEntrega();

        String segundaRespuesta = mockMvc.perform(post(URL_SOLICITAR)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonEmail(usuarioA.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(MENSAJE_SOLICITUD))
                .andReturn().getResponse().getContentAsString();

        assertThat(segundaRespuesta).contains(MENSAJE_SOLICITUD);
        assertThat(emailSender.poll()).isNull();
        // El código original sigue siendo el vigente.
        assertThat(tokenRepository.findById(usuarioA.getId()).orElseThrow().getCodigoHash())
                .isEqualTo(hashHex(primera.codigo(), usuarioA.getEmail()));
    }

    @Test
    void limitaLasSolicitudesPorCorreo() throws Exception {
        for (int i = 1; i <= 5; i++) {
            if (i > 1) {
                retrocederCooldown(usuarioA);
            }
            solicitar(usuarioA.getEmail());
            emailSender.esperarEntrega();
        }

        retrocederCooldown(usuarioA);
        solicitar(usuarioA.getEmail());
        assertThat(emailSender.poll()).isNull();
    }

    @Test
    void correoYPasswordSinCodigoNoCambianLaCredencial() throws Exception {
        mockMvc.perform(post(URL_SOLICITAR)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"nuevaPassword\":\"Atacante123!\"}"
                        .formatted(usuarioA.getEmail())))
                .andExpect(status().isOk());

        iniciarSesion(usuarioA.getEmail(), PASSWORD_INICIAL);
        assertThat(login(usuarioA.getEmail(), "Atacante123!")).isEqualTo(401);
    }

    // ------------------------------------------------------------- confirmación

    @Test
    void codigoCorrectoCambiaLaPasswordEnviaAvisoYNoSePuedeReutilizar() throws Exception {
        solicitar(usuarioA.getEmail());
        String codigo = emailSender.esperarEntrega().codigo();

        assertThat(confirmar(usuarioA.getEmail(), codigo, PASSWORD_NUEVA)).isEqualTo(200);

        assertThat(emailSender.esperarAviso()).isEqualTo(usuarioA.getEmail());
        iniciarSesion(usuarioA.getEmail(), PASSWORD_NUEVA);
        assertThat(login(usuarioA.getEmail(), PASSWORD_INICIAL)).isEqualTo(401);
        assertThat(tokenRepository.findById(usuarioA.getId()).orElseThrow().getConsumidoEn()).isNotNull();

        // Reutilizar el mismo código falla.
        assertThat(confirmar(usuarioA.getEmail(), codigo, "OtraNueva789!")).isEqualTo(400);
        iniciarSesion(usuarioA.getEmail(), PASSWORD_NUEVA);
    }

    @Test
    void cambiarPasswordRevocaJwtYNoPermiteCambiarOtroTenantConCabecera() throws Exception {
        String jwtA = iniciarSesion(usuarioA.getEmail(), PASSWORD_INICIAL);
        String jwtB = iniciarSesion(usuarioB.getEmail(), PASSWORD_INICIAL);

        mockMvc.perform(post(URL_SOLICITAR)
                .header("Authorization", "Bearer " + jwtB)
                .header("X-Tenant-Id", usuarioB.getEmpresaId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonEmail(usuarioA.getEmail())))
                .andExpect(status().isOk());
        String codigo = emailSender.esperarEntrega().codigo();

        mockMvc.perform(post(URL_CONFIRMAR)
                .header("Authorization", "Bearer " + jwtB)
                .header("X-Tenant-Id", usuarioB.getEmpresaId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonConfirmacion(usuarioA.getEmail(), codigo, PASSWORD_NUEVA,
                        usuarioB.getEmpresaId())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + jwtB))
                .andExpect(status().isOk());
        iniciarSesion(usuarioA.getEmail(), PASSWORD_NUEVA);
        iniciarSesion(usuarioB.getEmail(), PASSWORD_INICIAL);
        assertThat(usuarioRepository.findById(usuarioA.getId()).orElseThrow().getTokenVersion()).isEqualTo(1);
        assertThat(usuarioRepository.findById(usuarioB.getId()).orElseThrow().getTokenVersion()).isZero();
    }

    @Test
    void rechazaCorreoInexistente() throws Exception {
        assertThat(confirmar("no-existe@example.test", "123456", PASSWORD_NUEVA)).isEqualTo(400);
    }

    @Test
    void codigoIncorrectoSumaUnIntentoPeroElCodigoValidoSigueSirviendo() throws Exception {
        solicitar(usuarioA.getEmail());
        String real = emailSender.esperarEntrega().codigo();

        assertThat(confirmar(usuarioA.getEmail(), codigoIncorrecto(real), PASSWORD_NUEVA)).isEqualTo(400);

        PasswordRecoveryToken token = tokenRepository.findById(usuarioA.getId()).orElseThrow();
        assertThat(token.getIntentos()).isEqualTo(1);
        assertThat(token.getConsumidoEn()).isNull();
        iniciarSesion(usuarioA.getEmail(), PASSWORD_INICIAL);

        assertThat(confirmar(usuarioA.getEmail(), real, PASSWORD_NUEVA)).isEqualTo(200);
    }

    @Test
    void cincoIntentosFallidosInvalidanElCodigoAunqueDespuesSeaCorrecto() throws Exception {
        solicitar(usuarioA.getEmail());
        String real = emailSender.esperarEntrega().codigo();
        String incorrecto = codigoIncorrecto(real);

        for (int i = 0; i < 5; i++) {
            assertThat(confirmar(usuarioA.getEmail(), incorrecto, PASSWORD_NUEVA)).isEqualTo(400);
        }

        PasswordRecoveryToken token = tokenRepository.findById(usuarioA.getId()).orElseThrow();
        assertThat(token.getIntentos()).isEqualTo(5);
        assertThat(token.getConsumidoEn()).isNotNull();

        assertThat(confirmar(usuarioA.getEmail(), real, PASSWORD_NUEVA)).isEqualTo(400);
        iniciarSesion(usuarioA.getEmail(), PASSWORD_INICIAL);
        assertThat(login(usuarioA.getEmail(), PASSWORD_NUEVA)).isEqualTo(401);
    }

    @Test
    void rechazaCodigoExpirado() throws Exception {
        String codigo = "123456";
        Instant ahora = Instant.now();
        tokenRepository.save(new PasswordRecoveryToken(hashHex(codigo, usuarioA.getEmail()), usuarioA,
                ahora.minusSeconds(3600), ahora.minusSeconds(1)));

        assertThat(confirmar(usuarioA.getEmail(), codigo, PASSWORD_NUEVA)).isEqualTo(400);
        iniciarSesion(usuarioA.getEmail(), PASSWORD_INICIAL);
    }

    @Test
    void unCodigoNuevoInvalidaElAnterior() throws Exception {
        solicitar(usuarioA.getEmail());
        String codigoViejo = emailSender.esperarEntrega().codigo();

        retrocederCooldown(usuarioA);
        solicitar(usuarioA.getEmail());
        String codigoNuevo = emailSender.esperarEntrega().codigo();
        // Evita un falso fallo en el caso (1 en un millón) de que ambos códigos
        // coincidan.
        assumeTrue(!codigoNuevo.equals(codigoViejo));

        assertThat(confirmar(usuarioA.getEmail(), codigoViejo, PASSWORD_NUEVA)).isEqualTo(400);
        assertThat(confirmar(usuarioA.getEmail(), codigoNuevo, PASSWORD_NUEVA)).isEqualTo(200);
    }

    @Test
    void unaPasswordDebilNoConsumeElCodigo() throws Exception {
        solicitar(usuarioA.getEmail());
        String codigo = emailSender.esperarEntrega().codigo();

        assertThat(confirmar(usuarioA.getEmail(), codigo, "corta1")).isEqualTo(400);
        assertThat(confirmar(usuarioA.getEmail(), codigo, "password1")).isEqualTo(400);
        assertThat(tokenRepository.findById(usuarioA.getId()).orElseThrow().getConsumidoEn()).isNull();

        assertThat(confirmar(usuarioA.getEmail(), codigo, PASSWORD_NUEVA)).isEqualTo(200);
    }

    @Test
    void dosPeticionesConcurrentesSoloConsumenUnaVezElMismoCodigo() throws Exception {
        solicitar(usuarioA.getEmail());
        String codigo = emailSender.esperarEntrega().codigo();

        CountDownLatch preparadas = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            var primera = executor.submit(() -> confirmarConcurrente(codigo, preparadas, iniciar));
            var segunda = executor.submit(() -> confirmarConcurrente(codigo, preparadas, iniciar));
            assertThat(preparadas.await(5, TimeUnit.SECONDS)).isTrue();
            iniciar.countDown();
            int statusPrimera = primera.get(15, TimeUnit.SECONDS);
            int statusSegunda = segunda.get(15, TimeUnit.SECONDS);
            assertThat(List.of(statusPrimera, statusSegunda)).containsExactlyInAnyOrder(200, 400);
        }
    }

    // ------------------------------------------------------------------ helpers

    private int confirmarConcurrente(String codigo, CountDownLatch preparadas, CountDownLatch iniciar)
            throws Exception {
        preparadas.countDown();
        assertThat(iniciar.await(5, TimeUnit.SECONDS)).isTrue();
        return confirmar(usuarioA.getEmail(), codigo, PASSWORD_NUEVA);
    }

    private void solicitar(String email) throws Exception {
        mockMvc.perform(post(URL_SOLICITAR)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonEmail(email)))
                .andExpect(status().isOk());
    }

    private int confirmar(String email, String codigo, String password) throws Exception {
        return mockMvc.perform(post(URL_CONFIRMAR)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonConfirmacion(email, codigo, password, null)))
                .andReturn().getResponse().getStatus();
    }

    /**
     * Simula que ya pasaron más de 60 s desde el último envío, conservando el mismo
     * código.
     */
    private void retrocederCooldown(Usuario usuario) {
        PasswordRecoveryToken token = tokenRepository.findById(usuario.getId()).orElseThrow();
        token.reemplazarCodigo(token.getCodigoHash(), Instant.now().minusSeconds(120), token.getExpiraEn());
        tokenRepository.save(token);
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

    private int login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonLogin(email, password)))
                .andReturn().getResponse().getStatus();
    }

    private String hashHex(String codigo, String email) {
        return HexFormat.of().formatHex(codeSupport.hashCodigo(codigo, email.trim().toLowerCase(Locale.ROOT)));
    }

    private static String codigoIncorrecto(String real) {
        return "111111".equals(real) ? "222222" : "111111";
    }

    private static String jsonEmail(String email) {
        return "{\"email\":\"%s\"}".formatted(email);
    }

    private static String jsonLogin(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private static String jsonConfirmacion(String email, String codigo, String password, Long empresaId) {
        String empresa = empresaId == null ? "" : ",\"empresaId\":" + empresaId;
        return "{\"email\":\"%s\",\"codigo\":\"%s\",\"nuevaPassword\":\"%s\"%s}"
                .formatted(email, codigo, password, empresa);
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
        private final LinkedBlockingQueue<String> avisos = new LinkedBlockingQueue<>();

        @Override
        public void enviarCodigo(String correoDestino, String codigo) {
            deliveries.add(new Delivery(correoDestino, codigo));
        }

        @Override
        public void enviarAvisoCambioPassword(String correoDestino) {
            avisos.add(correoDestino);
        }

        Delivery esperarEntrega() throws InterruptedException {
            Delivery delivery = deliveries.poll(5, TimeUnit.SECONDS);
            assertThat(delivery).as("Se esperaba el correo con el código de recuperación").isNotNull();
            return delivery;
        }

        String esperarAviso() throws InterruptedException {
            String aviso = avisos.poll(5, TimeUnit.SECONDS);
            assertThat(aviso).as("Se esperaba el aviso de cambio de contraseña").isNotNull();
            return aviso;
        }

        Delivery poll() {
            return deliveries.poll();
        }

        void limpiar() {
            deliveries.clear();
            avisos.clear();
        }
    }

    record Delivery(String correo, String codigo) {
    }
}