package bo.edu.uagrm.nexomrp.auditoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.auth.PasswordRecoveryTokenRepository;
import bo.edu.uagrm.nexomrp.common.almacenamiento.AlmacenamientoObjetos;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
import bo.edu.uagrm.nexomrp.notification.PreferenciaNotificacionRepository;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolBaseService;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

/**
 * HU-50 · Bitácora de auditoría forense: captura automática, contenido de cada registro, consulta con
 * filtros, verificación de la cadena SHA-256 y copia cifrada en archivos.
 */
@SpringBootTest(properties = {
        // Clave AES-256 de prueba (32 bytes en Base64) y carpeta propia para los archivos.
        "app.auditoria.clave=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.auditoria.bucket=bitacora-prueba",
        // Sin prefijo aunque el equipo defina BITACORA_PREFIJO: las rutas de abajo no lo esperan.
        "app.auditoria.prefijo=",
        "app.almacenamiento.directorio-local=target/almacenamiento-prueba"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuditoriaIntegrationTest {

    private static final String CLAVE = "Pass123!x";
    private static final String CLAVE_BASE64 = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private static final Long EMPRESA_AISLADA = 777L;
    private static final Long EMPRESA_ARCHIVOS = 778L;
    private static final Long EMPRESA_FALLA = 779L;

    @Autowired private MockMvc mockMvc;
    @Autowired private AuditoriaService auditoriaService;
    @Autowired private BitacoraArchivoService archivos;
    @MockitoSpyBean private AlmacenamientoObjetos almacenamiento;
    @Autowired private RegistroAuditoriaRepository registros;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private PermisoRepository permisoRepository;
    @Autowired private NotificacionRepository notificacionRepository;
    @Autowired private PreferenciaNotificacionRepository preferenciaRepository;
    @Autowired private PasswordRecoveryTokenRepository recoveryTokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String tokenAdmin;
    private String tokenRegular;
    private Rol rolAlmacenero;

    @BeforeEach
    void setUp() throws Exception {
        limpiar();
        Permiso consultar = permisoRepository.save(new Permiso("ARTICULOS", "CONSULTAR"));
        Rol rolAdmin = rolRepository.save(new Rol(RolBaseService.ADMINISTRADOR));
        rolAlmacenero = new Rol("ALMACENERO");
        rolAlmacenero.setPermisos(new HashSet<>(Set.of(consultar)));
        rolAlmacenero = rolRepository.save(rolAlmacenero);
        crearUsuario("auditor.admin@empresa1.test", rolAdmin);
        crearUsuario("auditor.almacen@empresa1.test", rolAlmacenero);
        tokenAdmin = token("auditor.admin@empresa1.test");
        tokenRegular = token("auditor.almacen@empresa1.test");
    }

    @AfterEach
    void tearDown() {
        limpiar();
    }

    @Test
    @DisplayName("Registra cada operación que modifica datos con todo su contexto y sin contraseñas")
    void registraOperacionConContextoYSinContrasenas() throws Exception {
        mockMvc.perform(post("/api/users").header("Authorization", "Bearer " + tokenAdmin)
                        .header("User-Agent", "Navegador-Prueba/1.0")
                        .header("X-Forwarded-For", "203.0.113.7, 10.0.0.1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ana\",\"apellido\":\"Bitacora\",\"email\":\"ana.bitacora@empresa1.test\","
                                + "\"password\":\"SecretoMuyGuardado1\",\"passwordConfirmation\":\"SecretoMuyGuardado1\","
                                + "\"rolIds\":[" + rolAlmacenero.getId() + "]}"))
                .andExpect(status().isCreated());

        RegistroAuditoria registro = ultimo("CREAR");
        assertThat(registro.getUsuario()).isEqualTo("auditor.admin@empresa1.test");
        assertThat(registro.getIdEmpresa()).isEqualTo(1L);
        assertThat(registro.getIp()).isEqualTo("203.0.113.7");
        assertThat(registro.getAgente()).isEqualTo("Navegador-Prueba/1.0");
        assertThat(registro.getMetodo()).isEqualTo("POST");
        assertThat(registro.getRuta()).isEqualTo("/api/users");
        assertThat(registro.getAccion()).isEqualTo("UsuarioController.createUser");
        assertThat(registro.getEntidad()).isEqualTo("users");
        assertThat(registro.getResultado()).isEqualTo(201);
        assertThat(registro.getDatos()).contains("ana.bitacora@empresa1.test").contains("***")
                .doesNotContain("SecretoMuyGuardado1");
        assertThat(registro.getHash()).hasSize(64);
    }

    @Test
    @DisplayName("Registra inicios de sesión, intentos fallidos y accesos rechazados; no las lecturas")
    void registraSesionesYAccesosRechazados() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"auditor.admin@empresa1.test\",\"password\":\"incorrecta\"}"))
                .andExpect(status().isUnauthorized());
        RegistroAuditoria fallido = ultimo("INICIO_SESION_FALLIDO");
        assertThat(fallido.getUsuario()).isEqualTo("auditor.admin@empresa1.test");
        assertThat(fallido.getDatos()).doesNotContain("incorrecta");

        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + tokenRegular))
                .andExpect(status().isForbidden());
        RegistroAuditoria denegado = ultimo("ACCESO_DENEGADO");
        assertThat(denegado.getUsuario()).isEqualTo("auditor.almacen@empresa1.test");
        assertThat(denegado.getResultado()).isEqualTo(403);

        mockMvc.perform(get("/api/users").header("Authorization", "Bearer token-falso"))
                .andExpect(status().isUnauthorized());
        assertThat(ultimo("NO_AUTENTICADO").getUsuario()).isNull();

        long antes = registros.count();
        mockMvc.perform(get("/api/articulos").header("Authorization", "Bearer " + tokenRegular))
                .andExpect(status().isOk());
        assertThat(registros.count()).as("Las lecturas comunes no se registran").isEqualTo(antes);
    }

    @Test
    @DisplayName("El Admin consulta su bitácora con filtros; el usuario regular no; la consulta queda registrada")
    void consultaConFiltrosSoloAdmin() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"auditor.almacen@empresa1.test\",\"password\":\"mala\"}"));

        String cuerpo = mockMvc.perform(get("/api/auditoria").header("Authorization", "Bearer " + tokenAdmin)
                        .param("operacion", "INICIO_SESION").param("resultado", "EXITO").param("tamano", "50"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<String> operaciones = JsonPath.read(cuerpo, "$.registros[*].operacion");
        assertThat(operaciones).isNotEmpty().allMatch("INICIO_SESION"::equals);
        Boolean cifrados = JsonPath.read(cuerpo, "$.archivosCifrados");
        assertThat(cifrados).isTrue();

        mockMvc.perform(get("/api/auditoria").header("Authorization", "Bearer " + tokenAdmin)
                        .param("usuario", "almacen").param("resultado", "ERROR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registros[0].operacion").value("INICIO_SESION_FALLIDO"));

        mockMvc.perform(get("/api/auditoria").header("Authorization", "Bearer " + tokenRegular))
                .andExpect(status().isForbidden());
        assertThat(ultimo("CONSULTA_BITACORA").getUsuario()).isEqualTo("auditor.admin@empresa1.test");
    }

    @Test
    @DisplayName("La verificación detecta registros alterados o eliminados e indica dónde se rompe la cadena")
    void verificacionDetectaAlteraciones() {
        for (int i = 0; i < 4; i++) {
            auditoriaService.registrar(evento(EMPRESA_AISLADA, "ELIMINAR", "/api/articulos/" + i));
        }
        long totalCadena = jdbc.queryForObject(
                "SELECT COUNT(*) FROM bitacora_auditoria WHERE id_empresa = ?", Long.class, EMPRESA_AISLADA);
        assertThat(auditoriaService.verificar(EMPRESA_AISLADA).integra()).isTrue();
        assertThat(auditoriaService.verificar(EMPRESA_AISLADA).registrosVerificados()).isEqualTo(totalCadena);

        List<Long> todos = jdbc.queryForList(
                "SELECT id_registro FROM bitacora_auditoria WHERE id_empresa = ? ORDER BY id_registro", Long.class,
                EMPRESA_AISLADA);
        List<Long> ids = todos.subList(todos.size() - 4, todos.size());
        jdbc.update("UPDATE bitacora_auditoria SET datos = 'manipulado' WHERE id_registro = ?", ids.get(1));
        var alterado = auditoriaService.verificar(EMPRESA_AISLADA);
        assertThat(alterado.integra()).isFalse();
        assertThat(alterado.registroRoto()).isEqualTo(ids.get(1));

        jdbc.update("DELETE FROM bitacora_auditoria WHERE id_registro = ?", ids.get(1));
        var eliminado = auditoriaService.verificar(EMPRESA_AISLADA);
        assertThat(eliminado.integra()).isFalse();
        assertThat(eliminado.registroRoto()).isEqualTo(ids.get(2));

        jdbc.update("DELETE FROM bitacora_auditoria WHERE id_empresa = ? AND id_registro >= ?", EMPRESA_AISLADA, ids.get(1));
        assertThat(auditoriaService.verificar(EMPRESA_AISLADA).detalle()).contains("final de la cadena");
    }

    @Test
    @DisplayName("Escribe archivos cifrados que se descifran con la clave y conservan la cadena")
    void escribeArchivosCifrados() throws IOException {
        auditoriaService.registrar(evento(EMPRESA_ARCHIVOS, "CREAR", "/api/almacenes"));
        archivos.volcar();

        List<String> lineas = lineasDeArchivos(EMPRESA_ARCHIVOS);
        assertThat(lineas).isNotEmpty().allMatch(linea -> linea.startsWith("v1:"));
        assertThat(lineas.getLast()).doesNotContain("/api/almacenes");
        String claro = new CifradorBitacora(CLAVE_BASE64).descifrar(lineas.getLast());
        assertThat(claro).contains("\"ruta\":\"/api/almacenes\"").contains("\"hash\":\"");
    }

    @Test
    @DisplayName("Si el almacenamiento falla, la copia se retoma después sin perder registros")
    void copiaSeRetomaTrasUnaFallaDelAlmacenamiento() throws IOException {
        Path carpeta = Path.of("target/almacenamiento-prueba/bitacora-prueba/empresa-" + EMPRESA_FALLA);
        if (Files.exists(carpeta)) {
            try (Stream<Path> rutas = Files.walk(carpeta)) {
                rutas.sorted(java.util.Comparator.reverseOrder()).forEach(ruta -> ruta.toFile().delete());
            }
        }
        doThrow(new IllegalStateException("almacenamiento caído")).doCallRealMethod()
                .when(almacenamiento).guardar(eq("bitacora-prueba"), contains("empresa-" + EMPRESA_FALLA + "/"), any(), any());

        auditoriaService.registrar(evento(EMPRESA_FALLA, "CREAR", "/api/almacenes"));
        archivos.volcar();
        assertThat(lineasDeArchivos(EMPRESA_FALLA)).isEmpty();

        auditoriaService.registrar(evento(EMPRESA_FALLA, "ELIMINAR", "/api/almacenes/1"));
        archivos.volcar();

        CifradorBitacora cifrador = new CifradorBitacora(CLAVE_BASE64);
        List<String> claros = lineasDeArchivos(EMPRESA_FALLA).stream().map(cifrador::descifrar).toList();
        assertThat(claros).hasSize(2);
        assertThat(claros.get(0)).contains("\"ruta\":\"/api/almacenes\"");
        assertThat(claros.get(1)).contains("\"ruta\":\"/api/almacenes/1\"");
        String hashPrimero = JsonPath.read(claros.get(0), "$.hash");
        assertThat((String) JsonPath.read(claros.get(1), "$.hashAnterior")).isEqualTo(hashPrimero);
    }

    private List<String> lineasDeArchivos(Long empresa) throws IOException {
        Path carpeta = Path.of("target/almacenamiento-prueba/bitacora-prueba/empresa-" + empresa);
        if (!Files.exists(carpeta)) {
            return List.of();
        }
        try (Stream<Path> rutas = Files.walk(carpeta)) {
            return rutas.filter(Files::isRegularFile).sorted().flatMap(ruta -> {
                try {
                    return Files.readAllLines(ruta, StandardCharsets.UTF_8).stream();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }).toList();
        }
    }

    private EventoAuditoria evento(Long empresa, String operacion, String ruta) {
        return new EventoAuditoria(empresa, "prueba@empresa.test", Instant.now().truncatedTo(ChronoUnit.MILLIS),
                "127.0.0.1", "JUnit", "DELETE", ruta, operacion, null, "articulos", null, 204, null);
    }

    private RegistroAuditoria ultimo(String operacion) {
        return registros.findAll().stream()
                .filter(r -> operacion.equals(r.getOperacion()))
                .reduce((primero, segundo) -> segundo)
                .orElseThrow(() -> new AssertionError("No hay registro " + operacion));
    }

    private void crearUsuario(String email, Rol rol) {
        Usuario usuario = new Usuario("Nombre", "Apellido", email, passwordEncoder.encode(CLAVE));
        usuario.setEmpresaId(1L);
        usuario.setRoles(new HashSet<>(Set.of(rol)));
        usuarioRepository.save(usuario);
    }

    private String token(String email) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.accessToken");
    }

    private void limpiar() {
        for (Long empresa : List.of(1L, 2L)) {
            TenantContext.setTenantId(empresa);
            try {
                notificacionRepository.deleteAll();
            } finally {
                TenantContext.clear();
            }
        }
        preferenciaRepository.deleteAll();
        recoveryTokenRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();
    }
}
