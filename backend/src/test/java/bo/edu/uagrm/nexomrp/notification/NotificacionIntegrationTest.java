package bo.edu.uagrm.nexomrp.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import bo.edu.uagrm.nexomrp.bom.BomDetalleRepository;
import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacion;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class NotificacionIntegrationTest {
    @Autowired MockMvc mockMvc;
    @Autowired NotificacionService service;
    @Autowired NotificacionRepository notificacionRepository;
    @Autowired PreferenciaNotificacionRepository preferenciaRepository;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired RolRepository rolRepository;
    @Autowired PermisoRepository permisoRepository;
    @Autowired UnidadMedidaRepository unidadRepository;
    @Autowired ArticuloRepository articuloRepository;
    @Autowired BomDetalleRepository bomDetalleRepository;
    @Autowired BomRepository bomRepository;
    @Autowired ParametroPlanificacionRepository parametroRepository;
    @Autowired AlmacenRepository almacenRepository;
    @Autowired StockRepository stockRepository;

    private Articulo articulo;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        notificacionRepository.deleteAll();
        preferenciaRepository.deleteAll();
        stockRepository.deleteAll();
        parametroRepository.deleteAll();
        bomDetalleRepository.deleteAll();
        bomRepository.deleteAll();
        articuloRepository.deleteAll();
        almacenRepository.deleteAll();
        unidadRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();

        Permiso consultar = permisoRepository.save(new Permiso("NOTIFICACIONES", "CONSULTAR"));
        Permiso editar = permisoRepository.save(new Permiso("NOTIFICACIONES", "EDITAR"));
        // Cada aviso llega a quien puede abrir lo que avisa: el stock pide ver el inventario y el MRP, ver el MRP.
        Permiso inventario = permisoRepository.save(new Permiso("INVENTARIO", "CONSULTAR"));
        Permiso mrp = permisoRepository.save(new Permiso("MRP", "CONSULTAR"));
        Rol planificador = new Rol("PLANIFICADOR");
        planificador.setPermisos(Set.of(consultar, editar, inventario, mrp));
        planificador = rolRepository.save(planificador);
        Rol comprador = rolRepository.save(new Rol("COMPRADOR"));

        Usuario plan = new Usuario("Ivan", "Suarez", "ivan@nexo.test", "hash");
        plan.setRoles(Set.of(planificador));
        usuarioRepository.save(plan);
        Usuario comp = new Usuario("Compra", "Prueba", "compra@nexo.test", "hash");
        comp.setRoles(Set.of(comprador));
        usuarioRepository.save(comp);

        UnidadMedida unidad = unidadRepository.save(new UnidadMedida("Unidad alerta", "ual"));
        articulo = articuloRepository.save(new Articulo(unidad, "MAT-ALERTA", "Material controlado",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        ParametroPlanificacion parametro = new ParametroPlanificacion(articulo);
        parametro.setPuntoReorden(new BigDecimal("10"));
        parametro.setStockSeguridad(new BigDecimal("3"));
        parametroRepository.save(parametro);
        Almacen almacen = almacenRepository.save(new Almacen("Almacén de alertas"));
        Stock stock = new Stock(articulo, almacen);
        stock.setCantidadDisponible(new BigDecimal("2"));
        stockRepository.save(stock);
    }

    @Test
    void generaPersisteFiltraYNoDuplicaLaMismaAlerta() throws Exception {
        service.evaluarStockBajo(42L, articulo);
        service.evaluarStockBajo(42L, articulo);

        assertThat(notificacionRepository.count()).isEqualTo(1);
        mockMvc.perform(get("/api/notificaciones")
                        .param("tipo", "STOCK_BAJO")
                        .param("severidad", "CRITICA")
                        .param("soloNoLeidas", "true")
                        .with(user("ivan@nexo.test").authorities(() -> "PERMISO_NOTIFICACIONES_CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].articuloCodigo").value("MAT-ALERTA"))
                .andExpect(jsonPath("$[0].leida").value(false));

        Long id = notificacionRepository.findAll().getFirst().getId();
        mockMvc.perform(patch("/api/notificaciones/" + id + "/leer")
                        .with(user("ivan@nexo.test").authorities(() -> "PERMISO_NOTIFICACIONES_CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leida").value(true));
        mockMvc.perform(get("/api/notificaciones/resumen")
                        .with(user("ivan@nexo.test").authorities(() -> "PERMISO_NOTIFICACIONES_CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noLeidas").value(0));

        TenantContext.setTenantId(1L);
        service.registrarExcepcionMrp("CORRIDA-1", "EXC-7", SeveridadNotificacion.ADVERTENCIA,
                "Orden planificada retrasada", "La fecha requerida no puede cumplirse.",
                articulo, "/mrp/resultados/CORRIDA-1");
        service.registrarExcepcionMrp("CORRIDA-1", "EXC-7", SeveridadNotificacion.ADVERTENCIA,
                "Orden planificada retrasada", "La fecha requerida no puede cumplirse.",
                articulo, "/mrp/resultados/CORRIDA-1");
        assertThat(notificacionRepository.count()).isEqualTo(2);

        mockMvc.perform(get("/api/notificaciones")
                        .param("tipo", "EXCEPCION_MRP")
                        .with(user("ivan@nexo.test").authorities(() -> "PERMISO_NOTIFICACIONES_CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].origen").value("MRP"))
                .andExpect(jsonPath("$[0].referenciaEvento").value("MRP:CORRIDA-1:EXC-7"));
    }

    @Test
    void respetaPreferenciasYPermisos() throws Exception {
        mockMvc.perform(put("/api/notificaciones/preferencias")
                        .with(user("ivan@nexo.test").authorities(() -> "PERMISO_NOTIFICACIONES_EDITAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"preferencias":[
                              {"tipo":"STOCK_BAJO","habilitada":false},
                              {"tipo":"EXCEPCION_MRP","habilitada":true}
                            ]}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.tipo == 'STOCK_BAJO')].habilitada").value(false));

        service.evaluarStockBajo(43L, articulo);
        assertThat(notificacionRepository.count()).isZero();

        mockMvc.perform(get("/api/notificaciones")
                        .with(user("compra@nexo.test")))
                .andExpect(status().isForbidden());
    }
    @AfterEach
    void limpiarTenantContextTest() {
        TenantContext.clear();
    }

}
