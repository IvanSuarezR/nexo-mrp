package bo.edu.uagrm.nexomrp.respaldos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

/**
 * HU-53 sobre PostgreSQL real: restauración por módulos y completa, sin duplicar saldos por el disparador
 * de movimientos, y rechazo de un archivo alterado. Se activa con NEXOMRP_TEST_POSTGRES_URL.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=clave-de-prueba-postgres-suficientemente-larga-123456",
        "stripe.mock-enabled=true",
        "stripe.mock-allowed=true",
        "app.respaldos.bucket=respaldos-pg",
        "app.almacenamiento.directorio-local=target/almacenamiento-pg"
})
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
@EnabledIfEnvironmentVariable(named = "NEXOMRP_TEST_POSTGRES_URL", matches = ".+")
class RespaldoPostgresIntegrationTest {

    private static final String CLAVE = "ClavePrueba123!";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private RespaldoEmpresaRepository respaldos;
    @Autowired private PasswordEncoder passwordEncoder;

    @DynamicPropertySource
    static void postgresTestProperties(DynamicPropertyRegistry registry) {
        String url = System.getenv("NEXOMRP_TEST_POSTGRES_URL");
        String database = url.substring(url.lastIndexOf('/') + 1).split("\\?")[0].toLowerCase();
        if (!database.contains("test")) {
            throw new IllegalStateException(
                    "NEXOMRP_TEST_POSTGRES_URL debe apuntar a una base de datos aislada cuyo nombre incluya 'test'.");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("NEXOMRP_TEST_POSTGRES_USERNAME", ""));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("NEXOMRP_TEST_POSTGRES_PASSWORD", ""));
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Test
    void restauraPorModulosYCompletaSinDuplicarSaldos() throws Exception {
        String sufijo = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String token = adminEmpresa1(sufijo);
        long unidad = ((Number) JsonPath.read(mockMvc.perform(get("/api/unidades-medida").header("Authorization", token))
                .andReturn().getResponse().getContentAsString(), "$[0].id")).longValue();

        long articuloA = crearArticulo(token, unidad, "RA-" + sufijo, "Original");
        long almacen = ((Number) JsonPath.read(mockMvc.perform(post("/api/almacenes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Almacén " + sufijo + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id")).longValue();
        mover(token, articuloA, almacen, 30);

        long idRespaldo = ((Number) JsonPath.read(mockMvc.perform(post("/api/respaldos").header("Authorization", token))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id")).longValue();

        // Cambios posteriores al respaldo.
        mockMvc.perform(put("/api/articulos/" + articuloA).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idUnidad\":" + unidad + ",\"codigo\":\"RA-" + sufijo + "\",\"descripcion\":\"Cambiada\","
                                + "\"tipo\":\"MATERIA_PRIMA\",\"origen\":\"COMPRADO\",\"leadTime\":1,\"activo\":true,\"consumoAnual\":1}"))
                .andExpect(status().isOk());
        long articuloB = crearArticulo(token, unidad, "RB-" + sufijo, "Creado después");
        mover(token, articuloA, almacen, 5);
        assertThat(saldo(articuloA, almacen)).isEqualByComparingTo("35");

        // Por módulos: el catálogo vuelve a su estado guardado y lo nuevo se conserva.
        mockMvc.perform(post("/api/respaldos/" + idRespaldo + "/restaurar").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"modo\":\"MODULOS\",\"modulos\":[\"CATALOGO\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modulos[0]").value("CATALOGO"));
        assertThat(jdbc.queryForObject("SELECT descripcion FROM articulo WHERE id_articulo = ?", String.class, articuloA))
                .isEqualTo("Original");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM articulo WHERE id_articulo = ?", Integer.class, articuloB))
                .isEqualTo(1);

        // Completa: todo vuelve al momento del respaldo y los saldos no se duplican.
        mockMvc.perform(post("/api/respaldos/" + idRespaldo + "/restaurar").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"modo\":\"COMPLETA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modo").value("COMPLETA"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM articulo WHERE id_articulo = ?", Integer.class, articuloB))
                .isZero();
        assertThat(saldo(articuloA, almacen)).isEqualByComparingTo("30");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM movimiento_inventario WHERE id_articulo = ?",
                Integer.class, articuloA)).isEqualTo(1);
        // El disparador quedó activo: un movimiento nuevo vuelve a mover el saldo.
        mover(token, articuloA, almacen, 2);
        assertThat(saldo(articuloA, almacen)).isEqualByComparingTo("32");

        // Un archivo alterado no se restaura.
        RespaldoEmpresa respaldo = respaldos.findById(idRespaldo).orElseThrow();
        Files.write(Path.of("target/almacenamiento-pg/respaldos-pg").resolve(respaldo.getArchivo()), new byte[] {1, 2, 3});
        mockMvc.perform(post("/api/respaldos/" + idRespaldo + "/restaurar").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"modo\":\"COMPLETA\"}"))
                .andExpect(status().isConflict());
    }

    /**
     * La configuración es el estado de la empresa: por módulos queda igual al respaldo, aunque la empresa no
     * tuviera personalización guardada, y un día del calendario borrado y recreado no impide restaurar.
     */
    @Test
    void laConfiguracionVuelveAComoEstabaEnElRespaldo() throws Exception {
        String sufijo = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String token = adminEmpresa1(sufijo);
        jdbc.update("DELETE FROM tenant_ui_config WHERE id_empresa = 1");
        jdbc.update("DELETE FROM calendario_fabrica WHERE id_empresa = 1");
        String dia = "{\"fecha\":\"2031-03-03\",\"esLaborable\":false,\"motivoNoLaborable\":\"Original\"}";
        long diaOriginal = crearDia(token, dia);
        String respaldo = "{\"modulos\":[\"CONFIGURACION\"]}";
        long idRespaldo = ((Number) JsonPath.read(mockMvc.perform(post("/api/respaldos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(respaldo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id")).longValue();

        // Personaliza por primera vez, borra el día y lo crea de nuevo (otro id, misma fecha), y agrega otro.
        mockMvc.perform(put("/api/tenant/ui-config").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"colorPrimario\":\"#7C3AED\",\"colorSecundario\":\"#0F172A\",\"colorAcento\":\"#B45309\","
                                + "\"modoTema\":\"OSCURO\",\"idiomaDefecto\":\"es\",\"posicionMenu\":\"SUPERIOR\","
                                + "\"menuColapsado\":false,\"itemsMenu\":{}}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/configuracion/calendario/" + diaOriginal).header("Authorization", token))
                .andExpect(status().isNoContent());
        crearDia(token, dia.replace("Original", "Recreado"));
        crearDia(token, dia.replace("2031-03-03", "2031-03-04"));

        mockMvc.perform(post("/api/respaldos/" + idRespaldo + "/restaurar").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"modo\":\"MODULOS\",\"modulos\":[\"CONFIGURACION\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filasPorModulo['Configuración y personalización']").exists());

        mockMvc.perform(get("/api/tenant/ui-config").header("Authorization", token))
                .andExpect(jsonPath("$.colorPrimario").value("#2563EB"))
                .andExpect(jsonPath("$.modoTema").value("CLARO"))
                .andExpect(jsonPath("$.posicionMenu").value("LATERAL"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM calendario_fabrica WHERE id_empresa = 1", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT motivo_no_laborable FROM calendario_fabrica WHERE id_calendario = ?",
                String.class, diaOriginal)).isEqualTo("Original");
    }

    private long crearDia(String token, String cuerpo) throws Exception {
        return ((Number) JsonPath.read(mockMvc.perform(post("/api/configuracion/calendario").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private String adminEmpresa1(String sufijo) throws Exception {
        String email = "respaldo-pg-" + sufijo.toLowerCase() + "@empresa1.test";
        Usuario admin = new Usuario("Admin", "Respaldo", email, passwordEncoder.encode(CLAVE));
        admin.setEmpresaId(1L);
        admin.setRoles(new HashSet<>(Set.of(rolRepository.findByNombreIgnoreCase("ADMINISTRADOR").orElseThrow())));
        usuarioRepository.save(admin);
        String cuerpo = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(cuerpo, "$.accessToken");
    }

    private long crearArticulo(String token, long unidad, String codigo, String descripcion) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/articulos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idUnidad\":" + unidad + ",\"codigo\":\"" + codigo + "\",\"descripcion\":\"" + descripcion
                                + "\",\"tipo\":\"MATERIA_PRIMA\",\"origen\":\"COMPRADO\",\"leadTime\":1,\"consumoAnual\":1}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
    }

    private void mover(String token, long articulo, long almacen, int cantidad) throws Exception {
        mockMvc.perform(post("/api/movimientos").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idArticulo\":" + articulo + ",\"idAlmacen\":" + almacen
                                + ",\"tipo\":\"ENTRADA\",\"cantidad\":" + cantidad + ",\"motivo\":\"Prueba de respaldo\"}"))
                .andExpect(status().isCreated());
    }

    private java.math.BigDecimal saldo(long articulo, long almacen) {
        List<java.math.BigDecimal> saldos = jdbc.queryForList(
                "SELECT cantidad_disponible FROM stock WHERE id_articulo = ? AND id_almacen = ?",
                java.math.BigDecimal.class, articulo, almacen);
        return saldos.isEmpty() ? java.math.BigDecimal.ZERO : saldos.getFirst();
    }
}
