package bo.edu.uagrm.nexomrp.bom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.mrp.MensajeExcepcionMrpRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpMatrizPeriodo;
import bo.edu.uagrm.nexomrp.mrp.MrpMatrizPeriodoRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpPeggingRepository;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrpRepository;
import bo.edu.uagrm.nexomrp.mrp.PlanMaestroProduccion;
import bo.edu.uagrm.nexomrp.mrp.PlanMaestroProduccionRepository;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/** HU-09: versiones de la lista de materiales con fecha de vigencia, y el MRP explotando cada semana con la suya. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BomVersionIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired BomRepository bomRepository;
    @Autowired BomDetalleRepository detalleRepository;
    @Autowired ArticuloRepository articuloRepository;
    @Autowired UnidadMedidaRepository unidadRepository;
    @Autowired ParametroPlanificacionRepository parametroRepository;
    @Autowired PlanMaestroProduccionRepository mpsRepository;
    @Autowired MrpCorridaRepository corridaRepository;
    @Autowired MrpMatrizPeriodoRepository matrizRepository;
    @Autowired OrdenPlanificadaMrpRepository ordenRepository;
    @Autowired MensajeExcepcionMrpRepository excepcionRepository;
    @Autowired MrpPeggingRepository peggingRepository;
    @Autowired NotificacionRepository notificacionRepository;
    @Autowired bo.edu.uagrm.nexomrp.security.UsuarioRepository usuarioRepository;

    private Articulo silla;
    private Articulo pino;
    private Articulo cedro;
    private Bom v1;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        limpiar();
        usuarioRepository.findByEmailIgnoreCase("ingeniero@nexo.test")
                .orElseGet(() -> usuarioRepository.save(new bo.edu.uagrm.nexomrp.security.Usuario("Inés", "Ingeniera",
                        "ingeniero@nexo.test", "hash")));
        UnidadMedida u = unidadRepository.save(new UnidadMedida("Pieza versión", "pzv"));
        silla = new Articulo(u, "PT-SILLA-V", "Silla", TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 0,
                BigDecimal.ONE);
        silla = articuloRepository.save(silla);
        pino = articuloRepository.save(new Articulo(u, "MP-PINO-V", "Pino", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 0, BigDecimal.ONE));
        cedro = articuloRepository.save(new Articulo(u, "MP-CEDRO-V", "Cedro", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 0, BigDecimal.ONE));
        pino.setLowLevelCode(1);
        cedro.setLowLevelCode(1);
        articuloRepository.save(pino);
        articuloRepository.save(cedro);
        v1 = new Bom(silla);
        v1.setEstado(EstadoBom.ACTIVO);
        v1.setVigenteDesde(LocalDate.now().minusDays(30));
        v1 = bomRepository.save(v1);
        detalleRepository.save(new BomDetalle(v1, pino, new BigDecimal("2"), BigDecimal.ZERO));
    }

    @AfterEach
    void tearDown() {
        TenantContext.setTenantId(1L);
        limpiar();
        TenantContext.clear();
    }

    private void limpiar() {
        notificacionRepository.deleteAll();
        peggingRepository.deleteAll();
        ordenRepository.deleteAll();
        matrizRepository.deleteAll();
        excepcionRepository.deleteAll();
        corridaRepository.deleteAll();
        mpsRepository.deleteAll();
        detalleRepository.deleteAll();
        bomRepository.deleteAll();
        parametroRepository.deleteAll();
        articuloRepository.deleteAll();
    }

    private static RequestPostProcessor con(String... permisos) {
        return user("ingeniero@nexo.test").authorities(Arrays.stream(permisos)
                .map(p -> new SimpleGrantedAuthority("PERMISO_" + p)).toList());
    }

    @Test
    void laVersionProgramadaRigeDesdeSuSemanaYLuegoPasaAActiva() throws Exception {
        // Nueva versión: copia la v1 como borrador; se cambia pino por 3 de cedro.
        MvcResult r = mockMvc.perform(post("/api/boms/" + v1.getId() + "/versiones").with(con("BOM_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nota\": \"Cambio a cedro\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.componentes.length()").value(1))
                .andReturn();
        TenantContext.setTenantId(1L);
        long v2 = ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
        mockMvc.perform(put("/api/boms/" + v2).with(con("BOM_EDITAR")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"BORRADOR\", \"componentes\": [{\"idComponente\": %d, \"cantidad\": 3, \"merma\": 0}]}"
                                .formatted(cedro.getId())))
                .andExpect(status().isOk());

        // Programada desde dentro de tres semanas (un lunes): la v1 rige hasta el día anterior.
        WeekFields wf = WeekFields.ISO;
        LocalDate lunes = LocalDate.now().with(wf.dayOfWeek(), 1);
        LocalDate desde = lunes.plusWeeks(3);
        mockMvc.perform(post("/api/boms/" + v2 + "/activar").with(con("BOM_EDITAR")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vigenteDesde\": \"%s\"}".formatted(desde)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PROGRAMADA"));
        TenantContext.setTenantId(1L);
        assertThat(bomRepository.findById(v1.getId()).orElseThrow().getVigenteHasta()).isEqualTo(desde.minusDays(1));

        // Plan maestro: 10 sillas en la semana 1 y 10 en la semana 4 del horizonte.
        mpsRepository.save(new PlanMaestroProduccion(1L, silla, lunes.plusWeeks(1).get(wf.weekOfWeekBasedYear()),
                lunes.plusWeeks(1).get(wf.weekBasedYear()), BigDecimal.TEN));
        mpsRepository.save(new PlanMaestroProduccion(1L, silla, lunes.plusWeeks(4).get(wf.weekOfWeekBasedYear()),
                lunes.plusWeeks(4).get(wf.weekBasedYear()), BigDecimal.TEN));
        mockMvc.perform(post("/api/mrp/ejecutar").with(con("MRP_EJECUTAR")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\": \"MRP-VERSIONES\", \"tipo\": \"OFICIAL\"}"))
                .andExpect(status().isOk());

        TenantContext.setTenantId(1L);
        List<MrpMatrizPeriodo> matriz = matrizRepository.findAll();
        BigDecimal pinoTotal = matriz.stream().filter(m -> m.getArticulo().getId().equals(pino.getId()))
                .map(MrpMatrizPeriodo::getNecesidadesBrutas).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cedroTotal = matriz.stream().filter(m -> m.getArticulo().getId().equals(cedro.getId()))
                .map(MrpMatrizPeriodo::getNecesidadesBrutas).reduce(BigDecimal.ZERO, BigDecimal::add);
        // Semana 1 con la v1 (2 de pino por silla) y semana 4 con la v2 (3 de cedro por silla).
        assertThat(pinoTotal).isEqualByComparingTo("20");
        assertThat(cedroTotal).isEqualByComparingTo("30");

        // Activar hoy: la v2 pasa a ser la activa y la v1 queda inactiva hasta ayer.
        mockMvc.perform(post("/api/boms/" + v2 + "/activar").with(con("BOM_EDITAR")).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACTIVO"));
        TenantContext.setTenantId(1L);
        Bom anterior = bomRepository.findById(v1.getId()).orElseThrow();
        assertThat(anterior.getEstado()).isEqualTo(EstadoBom.INACTIVO);
        assertThat(anterior.getVigenteHasta()).isEqualTo(LocalDate.now().minusDays(1));
    }
}
