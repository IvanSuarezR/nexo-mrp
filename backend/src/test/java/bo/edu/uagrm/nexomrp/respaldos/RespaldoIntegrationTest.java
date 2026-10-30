package bo.edu.uagrm.nexomrp.respaldos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.auth.PasswordRecoveryTokenRepository;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
import bo.edu.uagrm.nexomrp.notification.PreferenciaNotificacionRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolBaseService;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/**
 * HU-53 · Respaldos: generación por empresa y módulo, descarga, aislamiento, programación automática
 * y disparo externo. La restauración (SQL de PostgreSQL) se prueba en {@code RespaldoPostgresIntegrationTest}.
 */
@SpringBootTest(properties = {
        "app.respaldos.bucket=respaldos-prueba",
        "app.respaldos.token-programador=token-de-prueba-del-programador",
        "app.almacenamiento.directorio-local=target/almacenamiento-prueba"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RespaldoIntegrationTest {

    private static final String CLAVE = "Pass123!x";

    @Autowired private MockMvc mockMvc;
    @Autowired private RespaldoEmpresaRepository respaldos;
    @Autowired private ProgramacionRespaldoRepository programaciones;
    @Autowired private RespaldoProgramadoService programado;
    @Autowired private ArticuloRepository articuloRepository;
    @Autowired private UnidadMedidaRepository unidadRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private NotificacionRepository notificacionRepository;
    @Autowired private PreferenciaNotificacionRepository preferenciaRepository;
    @Autowired private PasswordRecoveryTokenRepository recoveryTokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String tokenAdmin1;
    private String tokenAdmin2;
    private String tokenRegular;

    @BeforeEach
    void setUp() throws Exception {
        limpiar();
        Rol admin = rolRepository.save(new Rol(RolBaseService.ADMINISTRADOR));
        Rol almacenero = rolRepository.save(new Rol("ALMACENERO"));
        crearUsuario("respaldo.admin1@empresa1.test", 1L, admin);
        crearUsuario("respaldo.admin2@empresa2.test", 2L, admin);
        crearUsuario("respaldo.almacen@empresa1.test", 1L, almacenero);
        tokenAdmin1 = token("respaldo.admin1@empresa1.test");
        tokenAdmin2 = token("respaldo.admin2@empresa2.test");
        tokenRegular = token("respaldo.almacen@empresa1.test");

        for (Long empresa : List.of(1L, 2L)) {
            TenantContext.runAs(empresa, () -> {
                UnidadMedida unidad = unidadRepository.save(new UnidadMedida("Unidad " + empresa, "u" + empresa));
                articuloRepository.save(new Articulo(empresa, unidad, "RESP-" + empresa, "Artículo de la empresa " + empresa,
                        TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 1, java.math.BigDecimal.ONE));
            });
        }
    }

    @AfterEach
    void tearDown() {
        limpiar();
    }

    @Test
    @DisplayName("El Admin genera un respaldo de su empresa, lo lista y lo descarga sin datos de otras empresas")
    void generaListaYDescarga() throws Exception {
        String creado = mockMvc.perform(post("/api/respaldos").header("Authorization", "Bearer " + tokenAdmin1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"modulos\":[\"CATALOGO\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("MANUAL"))
                .andExpect(jsonPath("$.modulos[0]").value("CATALOGO"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(creado, "$.id");
        Number registros = JsonPath.read(creado, "$.registros");
        assertThat(registros.intValue()).isGreaterThanOrEqualTo(1);

        mockMvc.perform(get("/api/respaldos").header("Authorization", "Bearer " + tokenAdmin1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.longValue()));

        byte[] archivo = mockMvc.perform(get("/api/respaldos/" + id + "/descargar")
                        .header("Authorization", "Bearer " + tokenAdmin1))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        String contenido;
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(archivo))) {
            contenido = new String(gzip.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertThat(contenido).contains("nexomrp-respaldo/1").contains("RESP-1").doesNotContain("RESP-2");
    }

    @Test
    @DisplayName("Solo el Admin de la empresa ve, descarga o borra sus respaldos")
    void aislamientoYPermisos() throws Exception {
        String creado = mockMvc.perform(post("/api/respaldos").header("Authorization", "Bearer " + tokenAdmin1))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(creado, "$.id");

        mockMvc.perform(get("/api/respaldos").header("Authorization", "Bearer " + tokenRegular))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/respaldos/" + id + "/descargar").header("Authorization", "Bearer " + tokenAdmin2))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/respaldos/" + id).header("Authorization", "Bearer " + tokenAdmin2))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/respaldos").header("Authorization", "Bearer " + tokenAdmin2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(delete("/api/respaldos/" + id).header("Authorization", "Bearer " + tokenAdmin1))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("La programación automática genera respaldos y conserva solo los últimos indicados")
    void respaldosAutomaticosConRetencion() throws Exception {
        mockMvc.perform(get("/api/respaldos/programacion").header("Authorization", "Bearer " + tokenAdmin1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(true));
        mockMvc.perform(put("/api/respaldos/programacion").header("Authorization", "Bearer " + tokenAdmin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":true,\"frecuencia\":\"DIARIA\",\"hora\":0,\"retener\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));

        assertThat(programado.ejecutarPendientes()).isGreaterThanOrEqualTo(1);
        // Ya respaldada hoy: una segunda pasada no repite.
        assertThat(programado.ejecutarPendientes()).isZero();

        // Forzar otro respaldo automático y comprobar que solo queda el más reciente.
        ProgramacionRespaldo programacion = programaciones.findById(1L).orElseThrow();
        programacion.registrarRespaldo(null);
        programaciones.save(programacion);
        programado.ejecutarPendientes();
        assertThat(respaldos.findByIdEmpresaAndTipoOrderByCreadoEnDesc(1L, RespaldoEmpresa.AUTOMATICO)).hasSize(1);
    }

    @Test
    @DisplayName("Cloud Scheduler dispara los respaldos solo con el token correcto")
    void disparoExternoConToken() throws Exception {
        mockMvc.perform(post("/api/plataforma/respaldos/programados"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/plataforma/respaldos/programados").header("X-Programador-Token", "otro"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/plataforma/respaldos/programados")
                        .header("X-Programador-Token", "token-de-prueba-del-programador"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generados").isNumber());
    }

    private void crearUsuario(String email, Long empresa, Rol rol) {
        Usuario usuario = new Usuario("Nombre", "Apellido", email, passwordEncoder.encode(CLAVE));
        usuario.setEmpresaId(empresa);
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
        respaldos.deleteAll();
        programaciones.deleteAll();
        for (Long empresa : List.of(1L, 2L)) {
            TenantContext.setTenantId(empresa);
            try {
                notificacionRepository.deleteAll();
                articuloRepository.deleteAll(articuloRepository.findAll().stream()
                        .filter(a -> a.getCodigo().startsWith("RESP-")).toList());
                unidadRepository.deleteAll(unidadRepository.findAll().stream()
                        .filter(u -> u.getSimbolo().equals("u" + empresa)).toList());
            } finally {
                TenantContext.clear();
            }
        }
        preferenciaRepository.deleteAll();
        recoveryTokenRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
    }
}
