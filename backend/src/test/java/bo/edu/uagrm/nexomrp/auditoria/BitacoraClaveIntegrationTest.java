package bo.edu.uagrm.nexomrp.auditoria;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/**
 * El Super Admin abre las bitácoras de las empresas con la clave de la bitácora y compara la base de
 * datos con la copia cifrada (caja negra): un registro cambiado o borrado en la base queda a la vista.
 */
@SpringBootTest(properties = {
        "app.auditoria.clave=" + BitacoraClaveIntegrationTest.CLAVE,
        "app.auditoria.clave-acceso=bitacora-demo-2026",
        "app.auditoria.bucket=bitacora-clave-prueba",
        "app.auditoria.prefijo=",
        "app.auditoria.intervalo-volcado=PT1H",
        "app.almacenamiento.directorio-local=target/almacenamiento-clave-prueba"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BitacoraClaveIntegrationTest {

    static final String CLAVE = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private static final String OTRA_CLAVE = "ZmVkY2JhOTg3NjU0MzIxMGZlZGNiYTk4NzY1NDMyMTA=";

    @Autowired private MockMvc mockMvc;
    @Autowired private AuditoriaService auditoria;
    @Autowired private BitacoraArchivoService archivos;
    @Autowired private JdbcTemplate jdbc;

    /** Los archivos de una corrida anterior no corresponden a la base en memoria de esta. */
    @BeforeAll
    static void borrarArchivosAnteriores() throws IOException {
        Path carpeta = Path.of("target/almacenamiento-clave-prueba");
        if (Files.exists(carpeta)) {
            try (Stream<Path> rutas = Files.walk(carpeta)) {
                for (Path ruta : rutas.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(ruta);
                }
            }
        }
    }

    @Test
    @DisplayName("Sin pase la bitácora de una empresa sigue cerrada; con la clave correcta se abre")
    void abreConLaClave() throws Exception {
        long empresa = 4401L;
        auditoria.registrar(evento(empresa, "CREAR", "/api/articulos"));

        mockMvc.perform(comoSuperAdmin("sa.uno@nexomrp.test", get("/api/auditoria/empresas/{id}", empresa)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("BITACORA_BLOQUEADA"));
        mockMvc.perform(comoSuperAdmin("sa.uno@nexomrp.test", post("/api/auditoria/desbloquear"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"clave\":\"" + OTRA_CLAVE + "\"}"))
                .andExpect(status().isBadRequest());

        String pase = pase("sa.uno@nexomrp.test");
        mockMvc.perform(comoSuperAdmin("sa.uno@nexomrp.test", get("/api/auditoria/empresas/{id}", empresa))
                        .header(AuditoriaController.CABECERA_PASE, pase))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registros[0].operacion").value("CREAR"));
        mockMvc.perform(comoSuperAdmin("sa.uno@nexomrp.test", get("/api/auditoria/empresas/{id}/verificar", empresa))
                        .header(AuditoriaController.CABECERA_PASE, pase))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.integra").value(true));

        // El pase es personal: otro Super Admin necesita su propio pase.
        mockMvc.perform(comoSuperAdmin("sa.dos@nexomrp.test", get("/api/auditoria/empresas/{id}", empresa))
                        .header(AuditoriaController.CABECERA_PASE, pase))
                .andExpect(status().isForbidden());
        mockMvc.perform(comoSuperAdmin("sa.uno@nexomrp.test", get("/api/auditoria/empresas/{id}", empresa))
                        .header(AuditoriaController.CABECERA_PASE, pase + "x"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("La clave de acceso fácil también abre la bitácora; la de cifrado sigue sirviendo")
    void abreConLaClaveDeAcceso() throws Exception {
        mockMvc.perform(comoSuperAdmin("sa.acceso@nexomrp.test", post("/api/auditoria/desbloquear"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"clave\":\"bitacora-demo-2025\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(comoSuperAdmin("sa.acceso@nexomrp.test", post("/api/auditoria/desbloquear"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"clave\":\" bitacora-demo-2026 \"}"))
                .andExpect(status().isOk());
        mockMvc.perform(comoSuperAdmin("sa.acceso@nexomrp.test", post("/api/auditoria/desbloquear"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"clave\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Tras cinco claves incorrectas se rechazan los intentos de ese usuario")
    void limitaLosIntentos() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(comoSuperAdmin("sa.intentos@nexomrp.test", post("/api/auditoria/desbloquear"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"clave\":\"incorrecta\"}"))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(comoSuperAdmin("sa.intentos@nexomrp.test", post("/api/auditoria/desbloquear"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"clave\":\"" + CLAVE + "\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("La caja negra delata un registro cambiado o borrado en la base de datos")
    void cajaNegraDelataAlteraciones() throws Exception {
        long empresa = 4402L;
        auditoria.registrar(evento(empresa, "CREAR", "/api/articulos"));
        auditoria.registrar(evento(empresa, "ACTUALIZAR", "/api/articulos/1"));
        auditoria.registrar(evento(empresa, "ELIMINAR", "/api/articulos/2"));
        archivos.volcar();
        String pase = pase("sa.caja@nexomrp.test");

        mockMvc.perform(comoSuperAdmin("sa.caja@nexomrp.test", get("/api/auditoria/empresas/{id}/caja-negra", empresa))
                        .header(AuditoriaController.CABECERA_PASE, pase))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coinciden").value(3))
                .andExpect(jsonPath("$.diferentes").value(0))
                .andExpect(jsonPath("$.registros[0].operacion").value("ELIMINAR"));

        Long[] ids = jdbc.queryForList("SELECT id_registro FROM bitacora_auditoria WHERE id_empresa = ? ORDER BY id_registro",
                Long.class, empresa).toArray(Long[]::new);
        jdbc.update("UPDATE bitacora_auditoria SET usuario = 'otro@empresa.test' WHERE id_registro = ?", ids[1]);
        jdbc.update("DELETE FROM bitacora_auditoria WHERE id_registro = ?", ids[2]);

        mockMvc.perform(comoSuperAdmin("sa.caja@nexomrp.test", get("/api/auditoria/empresas/{id}/caja-negra", empresa))
                        .header(AuditoriaController.CABECERA_PASE, pase))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coinciden").value(1))
                .andExpect(jsonPath("$.diferentes").value(1))
                .andExpect(jsonPath("$.faltanEnBase").value(1))
                .andExpect(jsonPath("$.registros[0].estado").value("FALTA_EN_BASE"))
                .andExpect(jsonPath("$.registros[1].estado").value("DIFERENTE"))
                .andExpect(jsonPath("$.registros[1].usuario").value("prueba@empresa.test"));
    }

    @Test
    @DisplayName("El Admin de una empresa no abre bitácoras ajenas ni la caja negra")
    void elAdminNoDesbloquea() throws Exception {
        mockMvc.perform(post("/api/auditoria/desbloquear")
                        .with(user("admin@empresa.test").roles("ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"clave\":\"" + CLAVE + "\"}"))
                .andExpect(status().isForbidden());
    }

    private String pase(String usuario) throws Exception {
        String cuerpo = mockMvc.perform(comoSuperAdmin(usuario, post("/api/auditoria/desbloquear"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"clave\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.venceEn").exists())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.pase");
    }

    private MockHttpServletRequestBuilder comoSuperAdmin(String usuario, MockHttpServletRequestBuilder peticion) {
        return peticion.with(user(usuario).roles("SUPER_ADMIN"));
    }

    private EventoAuditoria evento(Long empresa, String operacion, String ruta) {
        return new EventoAuditoria(empresa, "prueba@empresa.test", Instant.now().truncatedTo(ChronoUnit.MILLIS),
                "127.0.0.1", "JUnit", "POST", ruta, operacion, null, "articulos", null, 200, null);
    }
}
