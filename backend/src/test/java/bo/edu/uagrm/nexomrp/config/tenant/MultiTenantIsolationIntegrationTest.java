package bo.edu.uagrm.nexomrp.config.tenant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import bo.edu.uagrm.nexomrp.bom.Bom;
import bo.edu.uagrm.nexomrp.bom.BomDetalle;
import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacion;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.PoliticaLote;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.compras.ArticuloProveedor;
import bo.edu.uagrm.nexomrp.compras.ArticuloProveedorRepository;
import bo.edu.uagrm.nexomrp.compras.Proveedor;
import bo.edu.uagrm.nexomrp.compras.ProveedorRepository;
import bo.edu.uagrm.nexomrp.demand.EstadoPedido;
import bo.edu.uagrm.nexomrp.demand.PedidoCliente;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDetalle;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteRepository;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.mrp.EstadoCorrida;
import bo.edu.uagrm.nexomrp.mrp.MrpCorrida;
import bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpMatrizPeriodo;
import bo.edu.uagrm.nexomrp.mrp.MrpMatrizPeriodoRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpPegging;
import bo.edu.uagrm.nexomrp.mrp.MrpPeggingRepository;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrp;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrpRepository;
import bo.edu.uagrm.nexomrp.mrp.PlanMaestroProduccion;
import bo.edu.uagrm.nexomrp.mrp.PlanMaestroProduccionRepository;
import bo.edu.uagrm.nexomrp.mrp.TipoCorrida;
import bo.edu.uagrm.nexomrp.mrp.TipoOrdenMrp;
import bo.edu.uagrm.nexomrp.notification.Notificacion;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
import bo.edu.uagrm.nexomrp.notification.PreferenciaNotificacion;
import bo.edu.uagrm.nexomrp.notification.PreferenciaNotificacionRepository;
import bo.edu.uagrm.nexomrp.notification.SeveridadNotificacion;
import bo.edu.uagrm.nexomrp.notification.TipoNotificacion;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/**
 * Pruebas de integración del aislamiento multi-tenant estricto (SCRUM-177).
 * Valida que ningún tenant pueda acceder ni modificar datos de otro tenant,
 * cubriendo entidades directas, cabecera X-Tenant-Id, corrida MRP aislada
 * y específicamente las 6 tablas hijas (mrp_matriz_periodo, mrp_pegging,
 * articulo_proveedor, pedido_cliente_detalle, notificacion, preferencia_notificacion).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class MultiTenantIsolationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PermisoRepository permisoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UnidadMedidaRepository unidadMedidaRepository;

    @Autowired
    private ArticuloRepository articuloRepository;

    @Autowired
    private AlmacenRepository almacenRepository;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private BomRepository bomRepository;

    @Autowired
    private PedidoClienteRepository pedidoClienteRepository;

    @Autowired
    private PlanMaestroProduccionRepository mpsRepository;

    @Autowired
    private ProveedorRepository proveedorRepository;

    @Autowired
    private ArticuloProveedorRepository articuloProveedorRepository;

    @Autowired
    private MrpCorridaRepository mrpCorridaRepository;

    @Autowired
    private MrpMatrizPeriodoRepository mrpMatrizPeriodoRepository;

    @Autowired
    private OrdenPlanificadaMrpRepository ordenPlanificadaRepository;

    @Autowired
    private MrpPeggingRepository mrpPeggingRepository;

    @Autowired
    private NotificacionRepository notificacionRepository;

    @Autowired
    private PreferenciaNotificacionRepository preferenciaRepository;

    @Autowired
    private ParametroPlanificacionRepository parametroPlanificacionRepository;

    private String tokenEmpresa1;
    private String tokenEmpresa2;
    private String tokenSuperAdmin;

    private Long idArticuloT1;
    private Long idArticuloT2;
    private Long idAlmacenT1;
    private Long idBomT1;
    private Long idPedidoT1;
    private Long idMpsT1;
    private Long idProveedorT1;
    private Long idAsociacionArticuloProveedorT1;
    private Long idCorridaT1;
    private Long idOrdenT1;
    private Long idNotificacionUser1;
    private Long idUsuario1;
    private Long idUsuario2;

    @BeforeEach
    void setUp() throws Exception {
        limpiarBaseDeDatos();

        // 1. Roles y permisos completos para pruebas
        Set<Permiso> todosPermisos = new HashSet<>();
        for (String modulo : List.of("ARTICULOS", "ALMACENES", "INVENTARIO", "BOM", "PEDIDOS", "MPS", "MRP", "PROVEEDORES", "NOTIFICACIONES", "REPORTES")) {
            for (String accion : List.of("CONSULTAR", "CREAR", "EDITAR", "DESACTIVAR", "ELIMINAR", "CANCELAR", "EJECUTAR")) {
                todosPermisos.add(permisoRepository.save(new Permiso(modulo, accion)));
            }
        }

        Rol rolOperador = new Rol("ADMINISTRADOR");
        rolOperador.setPermisos(todosPermisos);
        rolOperador = rolRepository.save(rolOperador);
        Rol rolSuperAdmin = rolRepository.save(new Rol("SUPER_ADMIN"));

        // 2. Usuarios para Empresa 1 y Empresa 2
        Usuario user1 = new Usuario("AdminT1", "Empresa1", "user1@empresa1.com", passwordEncoder.encode("Pass123!"));
        user1.setEmpresaId(1L);
        user1.setRoles(Set.of(rolOperador));
        user1 = usuarioRepository.save(user1);
        idUsuario1 = user1.getId();

        Usuario user2 = new Usuario("AdminT2", "Empresa2", "user2@empresa2.com", passwordEncoder.encode("Pass123!"));
        user2.setEmpresaId(2L);
        user2.setRoles(Set.of(rolOperador));
        user2 = usuarioRepository.save(user2);
        idUsuario2 = user2.getId();

        Usuario superAdmin = new Usuario(
                "Super",
                "Admin",
                "superadmin@test.com",
                passwordEncoder.encode("Pass123!"));
        superAdmin.setTipoUsuario("SUPER_ADMIN");
        superAdmin.setEmpresaId(null);
        superAdmin.setRoles(Set.of(rolSuperAdmin));
        usuarioRepository.save(superAdmin);

        tokenEmpresa1 = obtenerToken("user1@empresa1.com", "Pass123!");
        tokenEmpresa2 = obtenerToken("user2@empresa2.com", "Pass123!");
        tokenSuperAdmin = obtenerToken("superadmin@test.com", "Pass123!");

        // 3. Sembrar datos de Empresa 1
        TenantContext.setTenantId(1L);
        try {
            UnidadMedida pza = unidadMedidaRepository.save(new UnidadMedida("Pieza", "PZA"));

            Articulo artT1 = articuloRepository.save(new Articulo(1L, pza, "PT-T1", "Producto Terminado T1",
                    TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 1, BigDecimal.TEN));
            idArticuloT1 = artT1.getId();

            ParametroPlanificacion planT1 = new ParametroPlanificacion(artT1);
            planT1.setPoliticaLote(PoliticaLote.LOTE_A_LOTE);
            parametroPlanificacionRepository.save(planT1);

            Almacen almT1 = almacenRepository.save(new Almacen("ALM-CENTRAL-T1"));
            idAlmacenT1 = almT1.getId();

            Stock stockT1 = new Stock(artT1, almT1);
            stockT1.setCantidadDisponible(new BigDecimal("100.0000"));
            stockRepository.save(stockT1);

            Bom bomT1 = new Bom(artT1);
            bomT1.addComponente(new BomDetalle(bomT1, artT1, new BigDecimal("1.0000"), BigDecimal.ZERO));
            bomT1 = bomRepository.save(bomT1);
            idBomT1 = bomT1.getId();

            PedidoCliente pedT1 = new PedidoCliente("PED-T1-001", "Cliente T1", LocalDate.now().plusWeeks(2));
            pedT1.addDetalle(new PedidoClienteDetalle(artT1, new BigDecimal("10.0000")));
            pedT1 = pedidoClienteRepository.save(pedT1);
            idPedidoT1 = pedT1.getId();

            PlanMaestroProduccion mpsT1 = mpsRepository.save(new PlanMaestroProduccion(
                    1L, artT1, 1, 2026, new BigDecimal("25.0000")));
            idMpsT1 = mpsT1.getId();

            Proveedor provT1 = new Proveedor("Proveedor T1 SRL");
            provT1.setEmpresaId(1L);
            provT1.setContacto("Contacto T1");
            provT1.setEmail("prov1@t1.com");
            provT1.setTelefono("777111");
            provT1.setLeadTimeDias(5);
            provT1 = proveedorRepository.save(provT1);
            idProveedorT1 = provT1.getId();

            ArticuloProveedor apT1 = articuloProveedorRepository.save(
                    new ArticuloProveedor(artT1, provT1, new BigDecimal("15.50"), 5));
            idAsociacionArticuloProveedorT1 = apT1.getId();

            MrpCorrida corridaT1 = mrpCorridaRepository.save(
                    new MrpCorrida(1L, "MRP-T1-001", TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, "Corrida T1"));
            idCorridaT1 = corridaT1.getId();

            MrpMatrizPeriodo matrizT1 = new MrpMatrizPeriodo(corridaT1, artT1, 1, 2026);
            matrizT1.setNecesidadesBrutas(new BigDecimal("10.0000"));
            mrpMatrizPeriodoRepository.save(matrizT1);

            LocalDate hoy = LocalDate.now();
            OrdenPlanificadaMrp ordenT1 = ordenPlanificadaRepository.save(
                    new OrdenPlanificadaMrp(corridaT1, 1L, artT1, TipoOrdenMrp.PRODUCCION,
                            new BigDecimal("10.0000"), hoy.plusWeeks(1), hoy, 1));
            idOrdenT1 = ordenT1.getId();

            mrpPeggingRepository.save(new MrpPegging(ordenT1, idPedidoT1, null, new BigDecimal("10.0000")));

            Notificacion notif1 = notificacionRepository.save(new Notificacion(user1, TipoNotificacion.STOCK_BAJO,
                    SeveridadNotificacion.ADVERTENCIA, "Alerta T1", "Mensaje T1", artT1, "STOCK",
                    "EVT-1", "DEDUP-T1-001", "/inventario"));
            idNotificacionUser1 = notif1.getId();

            PreferenciaNotificacion pref1 = new PreferenciaNotificacion(user1, TipoNotificacion.STOCK_BAJO);
            pref1.setHabilitada(true);
            preferenciaRepository.save(pref1);
        } finally {
            TenantContext.clear();
        }

        // 4. Sembrar datos de Empresa 2
        TenantContext.setTenantId(2L);
        try {
            UnidadMedida unidadExistente = unidadMedidaRepository.findAll().get(0);
            Articulo artT2 = articuloRepository.save(new Articulo(2L, unidadExistente, "PT-T2", "Producto Terminado T2",
                    TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 1, new BigDecimal("20")));
            idArticuloT2 = artT2.getId();

            ParametroPlanificacion planT2 = new ParametroPlanificacion(artT2);
            planT2.setPoliticaLote(PoliticaLote.LOTE_A_LOTE);
            parametroPlanificacionRepository.save(planT2);

            Almacen almT2 = almacenRepository.save(new Almacen("ALM-CENTRAL-T2"));
            Stock stockT2 = new Stock(artT2, almT2);
            stockT2.setCantidadDisponible(new BigDecimal("50.0000"));
            stockRepository.save(stockT2);

            PreferenciaNotificacion pref2 = new PreferenciaNotificacion(user2, TipoNotificacion.STOCK_BAJO);
            pref2.setHabilitada(true);
            preferenciaRepository.save(pref2);
        } finally {
            TenantContext.clear();
        }
    }

    @AfterEach
    void tearDown() {
        limpiarBaseDeDatos();
    }

    private void limpiarBaseDeDatos() {
        for (Long t : List.of(1L, 2L)) {
            TenantContext.setTenantId(t);
            try {
                mrpPeggingRepository.deleteAll();
                mrpMatrizPeriodoRepository.deleteAll();
                ordenPlanificadaRepository.deleteAll();
                mrpCorridaRepository.deleteAll();
                articuloProveedorRepository.deleteAll();
                proveedorRepository.deleteAll();
                mpsRepository.deleteAll();
                pedidoClienteRepository.deleteAll();
                bomRepository.deleteAll();
                stockRepository.deleteAll();
                notificacionRepository.deleteAll();
                parametroPlanificacionRepository.deleteAll();
                articuloRepository.deleteAll();
                almacenRepository.deleteAll();
            } finally {
                TenantContext.clear();
            }
        }
        preferenciaRepository.deleteAll();
        notificacionRepository.deleteAll();
        unidadMedidaRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();
    }

    // =========================================================================
    // 1. Aislamiento CRUD / 404 entre Tenants (Artículos, Almacenes, BOM, Pedidos, MPS, Proveedores, Corridas)
    // =========================================================================

    @Test
    @DisplayName("Administrador de Empresa 1 no puede consultar ni modificar usuarios de Empresa 2")
    void administradorEmpresa1_recibe404ParaUsuarioDeEmpresa2() throws Exception {
        mockMvc.perform(get("/api/users/" + idUsuario2)
                .header("Authorization", bearer(tokenEmpresa1)))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/users/" + idUsuario2)
                .header("Authorization", bearer(tokenEmpresa1))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nombre": "Intruso",
                          "apellido": "Empresa1",
                          "email": "intruso@empresa1.com",
                          "password": null,
                          "passwordConfirmation": null,
                          "activo": true,
                          "rolIds": null
                        }
                        """))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/users/" + idUsuario2)
                .header("Authorization", bearer(tokenEmpresa1)))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/users/" + idUsuario2 + "/roles")
                .header("Authorization", bearer(tokenEmpresa1))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rolIds\":[1]}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Administrador de Empresa 1 solo lista sus propios usuarios")
    void administradorEmpresa1_listaSoloUsuariosDeSuEmpresa() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/users")
                .header("Authorization", bearer(tokenEmpresa1)))
                .andExpect(status().isOk())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertTrue(body.contains("user1@empresa1.com"));
        assertFalse(body.contains("user2@empresa2.com"));
        assertFalse(body.contains("superadmin@test.com"));
    }

    @Test
    @DisplayName("GET /api/roles oculta SUPER_ADMIN a un administrador de empresa")
    void roles_administradorDeEmpresa_noVeSuperAdmin() throws Exception {
        String body = mockMvc.perform(get("/api/roles")
                .header("Authorization", bearer(tokenEmpresa1)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertTrue(body.contains("ADMINISTRADOR"));
        assertFalse(body.contains("SUPER_ADMIN"));
    }

    @Test
    @DisplayName("GET /api/roles incluye SUPER_ADMIN para el SUPER_ADMIN")
    void roles_superAdmin_veSuperAdmin() throws Exception {
        String body = mockMvc.perform(get("/api/roles")
                .header("Authorization", bearer(tokenSuperAdmin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertTrue(body.contains("SUPER_ADMIN"));
    }

    @Test
    @DisplayName("HU-49: SUPER_ADMIN solo lista cuentas de plataforma, aun enviando X-Tenant-Id")
    void superAdmin_noVeUsuariosDeEmpresas_niConCabecera() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/users")
                .header("Authorization", bearer(tokenSuperAdmin))
                .header("X-Tenant-Id", "2"))
                .andExpect(status().isOk())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertTrue(body.contains("superadmin@test.com"));
        assertFalse(body.contains("user2@empresa2.com"));
        assertFalse(body.contains("user1@empresa1.com"));
    }

    @Test
    @DisplayName("HU-49: el intento de X-Tenant-Id del SUPER_ADMIN se ignora y queda registrado")
    void superAdmin_usoXTenantId_quedaRegistrado() throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(TenantInterceptor.class);
        Level nivelAnterior = logger.getLevel();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.setLevel(Level.INFO);
        logger.addAppender(appender);
        try {
            mockMvc.perform(get("/api/users")
                    .header("Authorization", bearer(tokenSuperAdmin))
                    .header("X-Tenant-Id", "2"))
                    .andExpect(status().isOk());
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(nivelAnterior);
        }

        assertTrue(appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .anyMatch(mensaje -> mensaje.contains("Auditoría SUPER_ADMIN")
                        && mensaje.contains("cabecera X-Tenant-Id ignorada")
                        && mensaje.contains("usuario=superadmin@test.com")
                        && mensaje.contains("tenant=2")
                        && mensaje.contains("ruta=/api/users")),
                "Debe quedar un registro con el usuario, tenant y ruta");
    }

    @Test
    @DisplayName("Token Empresa 2 recibe 404 sobre entidades creadas por Empresa 1")
    void tokenEmpresa2_recibe404_sobreEntidadesEmpresa1() throws Exception {
        // Artículos
        mockMvc.perform(get("/api/articulos/" + idArticuloT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // Almacenes: intentar actualizar o crear ubicación en un almacén ajeno -> 404
        mockMvc.perform(put("/api/almacenes/" + idAlmacenT1)
                .header("Authorization", bearer(tokenEmpresa2))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"ALM-HACK\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/almacenes/" + idAlmacenT1 + "/ubicaciones")
                .header("Authorization", bearer(tokenEmpresa2))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"UBIC-HACK\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/almacenes/" + idAlmacenT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // BOM
        mockMvc.perform(get("/api/boms/" + idBomT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/boms/" + idBomT1)
                .header("Authorization", bearer(tokenEmpresa2))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fecha\":\"%s\",\"estado\":\"ACTIVO\",\"componentes\":[{\"idComponente\":%d,\"cantidad\":1,\"merma\":0}]}"
                        .formatted(LocalDate.now(), idArticuloT2)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/boms/" + idBomT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // Órdenes: liberar la de otra empresa -> 404, y su dueña sí puede
        String liberar = "{\"estado\":\"LIBERADA\"}";
        mockMvc.perform(patch("/api/mrp/ordenes/" + idOrdenT1 + "/estado")
                .header("Authorization", bearer(tokenEmpresa2))
                .contentType(MediaType.APPLICATION_JSON)
                .content(liberar))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/mrp/ordenes/" + idOrdenT1 + "/estado")
                .header("Authorization", bearer(tokenEmpresa1))
                .contentType(MediaType.APPLICATION_JSON)
                .content(liberar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("LIBERADA"));

        // Pedidos
        mockMvc.perform(get("/api/pedidos-clientes/" + idPedidoT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // MPS
        mockMvc.perform(get("/api/mps/" + idMpsT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/mps/" + idMpsT1)
                .header("Authorization", bearer(tokenEmpresa2))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"idArticulo\":%d,\"anio\":2026,\"semanaPeriodo\":1,\"cantidadPronosticada\":1,\"cantidadPedidosFirmes\":0,\"cantidadMpsFinal\":1,\"disponibleParaPrometer\":1}"
                        .formatted(idArticuloT2)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/mps/" + idMpsT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // Proveedores
        mockMvc.perform(get("/api/proveedores/" + idProveedorT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/proveedores/" + idProveedorT1)
                .header("Authorization", bearer(tokenEmpresa2))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"razonSocial\":\"Intruso\",\"contacto\":\"x\",\"telefono\":\"1\",\"email\":\"intruso@example.com\",\"leadTimeDias\":1}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/proveedores/" + idProveedorT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // Corridas MRP
        mockMvc.perform(get("/api/mrp/corridas/" + idCorridaT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Tenant B no puede leer ni mutar un artículo de A ni consultar sus extensiones")
    void articuloAjeno_noEsAccesiblePorCrudNiOperaciones() throws Exception {
        String authB = bearer(tokenEmpresa2);
        String base = "/api/articulos/" + idArticuloT1;
        Long idUnidad = unidadMedidaRepository.findAll().get(0).getId();
        mockMvc.perform(get("/api/articulos").header("Authorization", authB))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("PT-T1"))));
        mockMvc.perform(put(base).header("Authorization", authB).contentType(MediaType.APPLICATION_JSON)
                .content("{\"idUnidad\":%d,\"codigo\":\"HACK\",\"descripcion\":\"HACK\",\"tipo\":\"PRODUCTO_TERMINADO\",\"origen\":\"FABRICADO\",\"leadTime\":1,\"consumoAnual\":1,\"activo\":true}".formatted(idUnidad)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(base).header("Authorization", authB)).andExpect(status().isNotFound());
        mockMvc.perform(get(base + "/parametros-planificacion").header("Authorization", authB))
                .andExpect(status().isNotFound());
        mockMvc.perform(put(base + "/clase-abc").header("Authorization", authB)
                .contentType(MediaType.APPLICATION_JSON).content("{\"clase\":\"A\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Un artículo creado por A mediante la API queda invisible para B")
    void articuloCreadoPorApi_enTenantA_noApareceEnTenantB() throws Exception {
        Long idUnidad = unidadMedidaRepository.findAll().get(0).getId();
        MvcResult creado = mockMvc.perform(post("/api/articulos")
                .header("Authorization", bearer(tokenEmpresa1))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"idUnidad\":%d,\"codigo\":\"API-T1-%d\",\"descripcion\":\"Articulo privado A\",\"tipo\":\"PRODUCTO_TERMINADO\",\"origen\":\"FABRICADO\",\"leadTime\":1,\"consumoAnual\":1}".formatted(idUnidad, System.nanoTime())))
                .andExpect(status().isCreated()).andReturn();
        Long id = ((Number) JsonPath.read(creado.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(get("/api/articulos/" + id).header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/articulos").header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Articulo privado A"))));
    }

    @Test
    @DisplayName("Tenant B no accede a corridas, matriz, órdenes ni reportes de A")
    void mrpYReportes_noExponenCorridasDeOtroTenant() throws Exception {
        String authB = bearer(tokenEmpresa2);
        mockMvc.perform(get("/api/mrp/corridas/" + idCorridaT1 + "/ordenes").header("Authorization", authB))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/reportes/inventario-proyectado").param("corridaId", idCorridaT1.toString())
                .header("Authorization", authB)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/reportes/faltantes-criticos").param("corridaId", idCorridaT1.toString())
                .header("Authorization", authB)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Cancelar pedido ajeno responde 404")
    void pedidoAjeno_noPuedeCancelarse() throws Exception {
        mockMvc.perform(delete("/api/pedidos-clientes/" + idPedidoT1)
                .header("Authorization", bearer(tokenEmpresa2))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Una relación artículo-proveedor no puede apuntar a un artículo de otro tenant")
    void proveedorNoPuedeAsociarArticuloDeOtroTenant() throws Exception {
        mockMvc.perform(post("/api/proveedores/" + idProveedorT1 + "/articulos")
                .header("Authorization", bearer(tokenEmpresa1))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"idArticulo\":%d,\"precioUnitario\":1,\"tiempoEntregaDias\":1,\"esPredeterminado\":false}".formatted(idArticuloT2)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Un pedido no puede crear un detalle que apunte a un artículo de otro tenant")
    void pedidoNoPuedeReferenciarArticuloDeOtroTenant() throws Exception {
        mockMvc.perform(post("/api/pedidos-clientes")
                .header("Authorization", bearer(tokenEmpresa1))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cliente\":\"Cliente de prueba\",\"fechaComprometida\":\"%s\",\"lineas\":[{\"idArticulo\":%d,\"cantidad\":2}]}"
                        .formatted(LocalDate.now().plusWeeks(1), idArticuloT2)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("No se persiste una entidad tenant sin contexto ni se usa el tenant -1")
    void entidadTenant_sinContextoFallaYNoUsaTenantNegativo() {
        TenantContext.clear();
        assertThrows(RuntimeException.class, () -> almacenRepository.saveAndFlush(new Almacen("SIN-TENANT")));
        assertEquals(0L, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM almacen WHERE id_empresa = -1", Long.class));
        TenantContext.clear();
    }

    // =========================================================================
    // 2. Cabecera X-Tenant-Id enviada por usuario normal es ignorada
    // =========================================================================

    @Test
    @DisplayName("Cabecera X-Tenant-Id enviada por usuario normal es ignorada (solo ve datos de su JWT)")
    void cabeceraXTenantId_enviadaPorUsuarioNormal_esIgnorada() throws Exception {
        // Usuario 2 envía X-Tenant-Id: 1 intentando suplantar al Tenant 1
        MvcResult result = mockMvc.perform(get("/api/articulos")
                .header("Authorization", bearer(tokenEmpresa2))
                .header("X-Tenant-Id", "1"))
                .andExpect(status().isOk())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertTrue(body.contains("PT-T2"), "Debe listar el artículo de Tenant 2");
        assertFalse(body.contains("PT-T1"), "No debe listar el artículo de Tenant 1 a pesar del header X-Tenant-Id");
    }

    // =========================================================================
    // 3. Tabla Hija: mrp_matriz_periodo
    // =========================================================================

    @Test
    @DisplayName("mrp_matriz_periodo: no se puede leer directamente sin pasar por el padre corrida filtrado")
    void mrpMatrizPeriodo_aislamientoEstrictoPorPadreCorrida() throws Exception {
        // HTTP: Token T2 no puede consultar la matriz de una corrida de T1 -> 404
        mockMvc.perform(get("/api/mrp/corridas/" + idCorridaT1 + "/matriz")
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // Query Repository con JOIN al padre corrida anotado con @TenantId:
        TenantContext.setTenantId(2L);
        try {
            List<MrpMatrizPeriodo> resultado = mrpMatrizPeriodoRepository.findByCorridaIdWithArticulo(
                    idCorridaT1, 2L);
            assertTrue(resultado.isEmpty(), "La consulta con JOIN al padre corrida debe retornar vacío para Tenant 2");
        } finally {
            TenantContext.clear();
        }
    }

    // =========================================================================
    // 4. Tabla Hija: mrp_pegging
    // =========================================================================

    @Test
    @DisplayName("mrp_pegging: no se puede leer directamente sin pasar por el padre corrida filtrado")
    void mrpPegging_aislamientoEstrictoPorPadreCorrida() throws Exception {
        // HTTP: Token T2 no puede consultar el pegging de una corrida de T1 -> 404
        mockMvc.perform(get("/api/mrp/corridas/" + idCorridaT1 + "/pegging")
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // Query Repository con JOIN a orden/corrida con @TenantId:
        TenantContext.setTenantId(2L);
        try {
            List<MrpPegging> resultado = mrpPeggingRepository.listarPorCorrida(idCorridaT1, 2L, -1L);
            assertTrue(resultado.isEmpty(), "La consulta con JOIN al padre corrida debe retornar vacío para Tenant 2");
        } finally {
            TenantContext.clear();
        }
    }

    // =========================================================================
    // 5. Tabla Hija: articulo_proveedor
    // =========================================================================

    @Test
    @DisplayName("articulo_proveedor: operaciones sobre la asociación requieren pasar por el proveedor padre filtrado")
    void articuloProveedor_aislamientoEstrictoPorProveedorPadre() throws Exception {
        // Listar artículos de proveedor ajeno -> 404
        mockMvc.perform(get("/api/proveedores/" + idProveedorT1 + "/articulos")
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // Intentar actualizar asociación ajena -> 404
        mockMvc.perform(put("/api/proveedores/" + idProveedorT1 + "/articulos/" + idAsociacionArticuloProveedorT1)
                .header("Authorization", bearer(tokenEmpresa2))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"precioUnitario\":99.99}"))
                .andExpect(status().isNotFound());

        // Intentar eliminar asociación ajena -> 404
        mockMvc.perform(delete("/api/proveedores/" + idProveedorT1 + "/articulos/" + idAsociacionArticuloProveedorT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // Repositorio: findByProveedorIdAndArticuloId con empresaId 2 no encuentra la asociación de T1
        TenantContext.setTenantId(2L);
        try {
            var opt = articuloProveedorRepository.findByProveedorIdAndArticuloId(2L, idProveedorT1, idArticuloT1);
            assertTrue(opt.isEmpty(), "No debe encontrar la asociación de Empresa 1 consultando con Empresa 2");
        } finally {
            TenantContext.clear();
        }
    }

    // =========================================================================
    // 6. Tabla Hija: pedido_cliente_detalle
    // =========================================================================

    @Test
    @DisplayName("pedido_cliente_detalle: los detalles solo se acceden a través del pedido padre filtrado por idEmpresa")
    void pedidoClienteDetalle_aislamientoEstrictoPorPedidoPadre() throws Exception {
        // HTTP: Token T2 no puede consultar pedido de T1 -> 404 (detalles inaccesibles)
        mockMvc.perform(get("/api/pedidos-clientes/" + idPedidoT1)
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // Repositorio: findConDetalleById con empresaId 2 devuelve empty
        TenantContext.setTenantId(2L);
        try {
            var pedidoOpt = pedidoClienteRepository.findConDetalleById(idPedidoT1, 2L);
            assertTrue(pedidoOpt.isEmpty(), "findConDetalleById debe devolver empty para pedidos de otro tenant");
        } finally {
            TenantContext.clear();
        }
    }

    // =========================================================================
    // 7. Tabla Hija: notificacion (filtrado exclusivo por usuario autenticado JWT)
    // =========================================================================

    @Test
    @DisplayName("notificacion: filtrado siempre por id de usuario autenticado del JWT, nunca por email ajeno")
    void notificacion_filtradoExclusivoPorUsuarioAutenticadoJwt() throws Exception {
        // Usuario 2 consulta notificaciones: la lista debe estar vacía (no ve alertas de Usuario 1)
        mockMvc.perform(get("/api/notificaciones")
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Resumen de no leídas para Usuario 2: debe ser 0
        mockMvc.perform(get("/api/notificaciones/resumen")
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noLeidas").value(0));

        // Usuario 2 no puede marcar como leída la notificación de Usuario 1 -> 404
        mockMvc.perform(patch("/api/notificaciones/" + idNotificacionUser1 + "/leer")
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isNotFound());

        // Verificamos que la notificación de Usuario 1 sigue intacta y no leída
        TenantContext.setTenantId(1L);
        try {
            Notificacion n = notificacionRepository.findById(idNotificacionUser1).orElseThrow();
            assertFalse(n.isLeida(), "La notificación de Usuario 1 debe permanecer no leída");
        } finally {
            TenantContext.clear();
        }
    }

    // =========================================================================
    // 8. Tabla Hija: preferencia_notificacion (asociada al usuario del JWT)
    // =========================================================================

    @Test
    @DisplayName("preferencia_notificacion: consulta y actualización aislada por usuario autenticado del JWT")
    void preferenciaNotificacion_aisladaPorUsuarioAutenticado() throws Exception {
        // Usuario 2 consulta sus preferencias
        mockMvc.perform(get("/api/notificaciones/preferencias")
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.tipo == 'STOCK_BAJO')].habilitada").value(true));

        // Usuario 2 desactiva STOCK_BAJO para sí mismo
        mockMvc.perform(put("/api/notificaciones/preferencias")
                .header("Authorization", bearer(tokenEmpresa2))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"preferencias\":[{\"tipo\":\"STOCK_BAJO\",\"habilitada\":false}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.tipo == 'STOCK_BAJO')].habilitada").value(false));

        // Las preferencias de Usuario 1 deben seguir intactas (habilitada = true)
        TenantContext.setTenantId(1L);
        try {
            PreferenciaNotificacion prefUser1 = preferenciaRepository
                    .findByUsuarioIdAndTipo(idUsuario1, TipoNotificacion.STOCK_BAJO)
                    .orElseThrow();
            assertTrue(prefUser1.isHabilitada(), "La preferencia de Usuario 1 no debe haber sido afectada por Usuario 2");
        } finally {
            TenantContext.clear();
        }
    }

    // =========================================================================
    // 9. Corrida MRP de Empresa 2 no incluye artículos ni stock de Empresa 1
    // =========================================================================

    @Test
    @DisplayName("Corrida MRP de Empresa 2 procesa exclusivamente datos de Empresa 2")
    void corridaMrpEmpresa2_noIncluyeArticulosNiStockDeEmpresa1() throws Exception {
        // Crear MPS para Empresa 2
        TenantContext.setTenantId(2L);
        try {
            Articulo artT2 = articuloRepository.findById(idArticuloT2).orElseThrow();
            mpsRepository.save(new PlanMaestroProduccion(2L, artT2, 1, 2026, new BigDecimal("30.0000")));
        } finally {
            TenantContext.clear();
        }

        // Ejecutar MRP con token de Empresa 2
        MvcResult result = mockMvc.perform(post("/api/mrp/ejecutar")
                .header("Authorization", bearer(tokenEmpresa2))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipo\":\"OFICIAL\",\"observaciones\":\"Corrida aislada T2\"}"))
                .andExpect(status().isOk())
                .andReturn();

        Long idCorridaNuevaT2 = ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();

        // Consultar la matriz generada para esta corrida
        MvcResult matrizResult = mockMvc.perform(get("/api/mrp/corridas/" + idCorridaNuevaT2 + "/matriz")
                .header("Authorization", bearer(tokenEmpresa2)))
                .andExpect(status().isOk())
                .andReturn();

        String bodyMatriz = matrizResult.getResponse().getContentAsString();
        assertTrue(bodyMatriz.contains("PT-T2"), "La matriz debe contener el artículo de Tenant 2");
        assertFalse(bodyMatriz.contains("PT-T1"), "La matriz jamás debe contener el artículo de Tenant 1");
    }

    // =========================================================================
    // Métodos auxiliares
    // =========================================================================

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String obtenerToken(String email, String password) throws Exception {
        String jsonLogin = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonLogin))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }
}
