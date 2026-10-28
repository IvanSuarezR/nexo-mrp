package bo.edu.uagrm.nexomrp;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.ClasificacionAbc;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventarioRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.inventory.UbicacionRepository;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.CalendarioFabricaRepository;
import bo.edu.uagrm.nexomrp.settings.ParametroSistema;
import bo.edu.uagrm.nexomrp.settings.ParametroSistemaRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Sprint1BusinessFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PermisoRepository permisoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ParametroSistemaRepository parametroSistemaRepository;

    @Autowired
    private CalendarioFabricaRepository calendarioFabricaRepository;

    @Autowired
    private UnidadMedidaRepository unidadMedidaRepository;

    @Autowired
    private ArticuloRepository articuloRepository;

    @Autowired
    private ParametroPlanificacionRepository parametroPlanificacionRepository;

    @Autowired
    private BomRepository bomRepository;

    @Autowired
    private AlmacenRepository almacenRepository;

    @Autowired
    private UbicacionRepository ubicacionRepository;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private MovimientoInventarioRepository movimientoInventarioRepository;

    @Autowired(required = false)
    private bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrpRepository ordenPlanificadaMrpRepository;

    @Autowired(required = false)
    private bo.edu.uagrm.nexomrp.mrp.MrpMatrizPeriodoRepository mrpMatrizPeriodoRepository;

    @Autowired(required = false)
    private bo.edu.uagrm.nexomrp.mrp.MensajeExcepcionMrpRepository mensajeExcepcionMrpRepository;

    @Autowired(required = false)
    private bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository mrpCorridaRepository;

    @Autowired(required = false)
    private bo.edu.uagrm.nexomrp.mrp.PlanMaestroProduccionRepository planMaestroProduccionRepository;

    private String adminToken;
    private String planificadorToken;
    private String compradorToken;
    private String almaceneroToken;
    private String jefeProduccionToken;

    @BeforeEach
    void setUp() throws Exception {
        if (ordenPlanificadaMrpRepository != null) ordenPlanificadaMrpRepository.deleteAll();
        if (mrpMatrizPeriodoRepository != null) mrpMatrizPeriodoRepository.deleteAll();
        if (mensajeExcepcionMrpRepository != null) mensajeExcepcionMrpRepository.deleteAll();
        if (mrpCorridaRepository != null) mrpCorridaRepository.deleteAll();
        if (planMaestroProduccionRepository != null) planMaestroProduccionRepository.deleteAll();

        movimientoInventarioRepository.deleteAll();
        stockRepository.deleteAll();
        bomRepository.deleteAll();
        parametroPlanificacionRepository.deleteAll();
        usuarioRepository.deleteAll();
        ubicacionRepository.deleteAll();
        articuloRepository.deleteAll();
        almacenRepository.deleteAll();
        unidadMedidaRepository.deleteAll();
        parametroSistemaRepository.deleteAll();
        calendarioFabricaRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();

        // 1. Permisos
        Permiso pParamConsultar = permisoRepository.save(new Permiso("PARAMETROS_SISTEMA", "CONSULTAR"));
        Permiso pParamEditar = permisoRepository.save(new Permiso("PARAMETROS_SISTEMA", "EDITAR"));
        Permiso pParamCrear = permisoRepository.save(new Permiso("PARAMETROS_SISTEMA", "CREAR"));

        Permiso pArtConsultar = permisoRepository.save(new Permiso("ARTICULOS", "CONSULTAR"));
        Permiso pArtCrear = permisoRepository.save(new Permiso("ARTICULOS", "CREAR"));
        Permiso pArtEditar = permisoRepository.save(new Permiso("ARTICULOS", "EDITAR"));
        Permiso pArtDesactivar = permisoRepository.save(new Permiso("ARTICULOS", "DESACTIVAR"));

        Permiso pBomConsultar = permisoRepository.save(new Permiso("BOM", "CONSULTAR"));
        Permiso pBomCrear = permisoRepository.save(new Permiso("BOM", "CREAR"));
        Permiso pBomEditar = permisoRepository.save(new Permiso("BOM", "EDITAR"));
        Permiso pBomDesactivar = permisoRepository.save(new Permiso("BOM", "DESACTIVAR"));

        Permiso pAlmConsultar = permisoRepository.save(new Permiso("ALMACENES", "CONSULTAR"));
        Permiso pAlmCrear = permisoRepository.save(new Permiso("ALMACENES", "CREAR"));
        Permiso pAlmEditar = permisoRepository.save(new Permiso("ALMACENES", "EDITAR"));
        Permiso pAlmDesactivar = permisoRepository.save(new Permiso("ALMACENES", "DESACTIVAR"));

        Permiso pInvConsultar = permisoRepository.save(new Permiso("INVENTARIO", "CONSULTAR"));
        Permiso pInvCrear = permisoRepository.save(new Permiso("INVENTARIO", "CREAR"));

        // 2. Roles
        Rol rolAdmin = new Rol("ADMINISTRADOR");
        rolAdmin.setPermisos(Set.of(
                pParamConsultar, pParamEditar, pParamCrear,
                pArtConsultar, pArtCrear, pArtEditar, pArtDesactivar,
                pBomConsultar, pBomCrear, pBomEditar, pBomDesactivar,
                pAlmConsultar, pAlmCrear, pAlmEditar, pAlmDesactivar,
                pInvConsultar, pInvCrear
        ));
        rolAdmin = rolRepository.save(rolAdmin);

        Rol rolPlanificador = new Rol("PLANIFICADOR");
        rolPlanificador.setPermisos(Set.of(
                pParamConsultar,
                pArtConsultar, pArtCrear, pArtEditar,
                pBomConsultar, pBomCrear, pBomEditar,
                pInvConsultar
        ));
        rolPlanificador = rolRepository.save(rolPlanificador);

        Rol rolComprador = new Rol("COMPRADOR");
        rolComprador.setPermisos(Set.of(
                pArtConsultar,
                pInvConsultar
        ));
        rolComprador = rolRepository.save(rolComprador);

        Rol rolAlmacenero = new Rol("ALMACENERO");
        rolAlmacenero.setPermisos(Set.of(
                pParamConsultar,
                pArtConsultar,
                pBomConsultar,
                pAlmConsultar,
                pInvConsultar, pInvCrear
        ));
        rolAlmacenero = rolRepository.save(rolAlmacenero);

        Rol rolJefeProduccion = new Rol("JEFE_PRODUCCION");
        rolJefeProduccion.setPermisos(Set.of(
                pParamConsultar,
                pArtConsultar, pArtCrear, pArtEditar, pArtDesactivar,
                pBomConsultar, pBomCrear, pBomEditar, pBomDesactivar
        ));
        rolJefeProduccion = rolRepository.save(rolJefeProduccion);

        // 3. Usuarios
        Usuario admin = new Usuario("Admin", "Nexo", "admin@nexo.test", passwordEncoder.encode("Admin123!"));
        admin.setRoles(Set.of(rolAdmin));
        usuarioRepository.save(admin);

        Usuario plan = new Usuario("Plan", "Nexo", "plan@nexo.test", passwordEncoder.encode("Plan123!"));
        plan.setRoles(Set.of(rolPlanificador));
        usuarioRepository.save(plan);

        Usuario comp = new Usuario("Comp", "Nexo", "comp@nexo.test", passwordEncoder.encode("Comp123!"));
        comp.setRoles(Set.of(rolComprador));
        usuarioRepository.save(comp);

        Usuario alma = new Usuario("Alma", "Nexo", "alma@nexo.test", passwordEncoder.encode("Alma123!"));
        alma.setRoles(Set.of(rolAlmacenero));
        usuarioRepository.save(alma);

        Usuario jefe = new Usuario("Jefe", "Nexo", "jefe@nexo.test", passwordEncoder.encode("Jefe123!"));
        jefe.setRoles(Set.of(rolJefeProduccion));
        usuarioRepository.save(jefe);

        // Obtener tokens
        adminToken = obtenerToken("admin@nexo.test", "Admin123!");
        planificadorToken = obtenerToken("plan@nexo.test", "Plan123!");
        compradorToken = obtenerToken("comp@nexo.test", "Comp123!");
        almaceneroToken = obtenerToken("alma@nexo.test", "Alma123!");
        jefeProduccionToken = obtenerToken("jefe@nexo.test", "Jefe123!");
    }

    private String obtenerToken(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(res.getResponse().getContentAsString(), "$.accessToken");
    }

    @Test
    void settingsAndCalendarFlow() throws Exception {
        // Consultar configuración por defecto
        mockMvc.perform(get("/api/configuracion")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.horizonteSemanas").value(12))
                .andExpect(jsonPath("$.moneda").value("BOB"));

        // Actualizar configuración
        mockMvc.perform(put("/api/configuracion")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"horizonteSemanas\":16,\"unidadTiempoDefecto\":\"SEMANA\",\"moneda\":\"USD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.horizonteSemanas").value(16))
                .andExpect(jsonPath("$.moneda").value("USD"));

        // Crear día no laborable en el calendario
        mockMvc.perform(post("/api/configuracion/calendario")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\":\"2026-12-25\",\"esLaborable\":false,\"motivoNoLaborable\":\"Navidad\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.esLaborable").value(false));

        // Crear unidad de medida
        mockMvc.perform(post("/api/unidades-medida")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Pieza\",\"simbolo\":\"pz\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.simbolo").value("pz"));
    }

    @Test
    void articlesAndAbcCalculation() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad", "und"));

        // Crear artículos con consumos anuales dispares para cálculo ABC
        Long idProdA = crearArticulo("ART-A", "Producto Alta Demanda", und.getId(), new BigDecimal("10000.0"));
        Long idProdB = crearArticulo("ART-B", "Producto Media Demanda", und.getId(), new BigDecimal("2000.0"));
        Long idProdC = crearArticulo("ART-C", "Producto Baja Demanda", und.getId(), new BigDecimal("500.0"));

        // Ejecutar cálculo ABC 80/15/5
        mockMvc.perform(post("/api/articulos/calcular-abc")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk());

        // Verificar clasificaciones calculadas
        mockMvc.perform(get("/api/articulos/" + idProdA)
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clasificacionAbc").value("A"));

        mockMvc.perform(get("/api/articulos/" + idProdB)
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clasificacionAbc").value("B"));

        mockMvc.perform(get("/api/articulos/" + idProdC)
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clasificacionAbc").value("C"));

        // Corrección manual de clase ABC
        mockMvc.perform(put("/api/articulos/" + idProdC + "/clase-abc")
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clase\":\"A\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clasificacionAbc").value("A"))
                .andExpect(jsonPath("$.abcManual").value(true));

        mockMvc.perform(get("/api/articulos/" + idProdC)
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clasificacionAbc").value("A"))
                .andExpect(jsonPath("$.abcManual").value(true));

        Articulo persisted = articuloRepository.findById(idProdC).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(persisted.getClasificacionAbc())
                .isEqualTo(ClasificacionAbc.A);
        org.assertj.core.api.Assertions.assertThat(persisted.isAbcManual()).isTrue();
    }

    @Test
    void bomExplosionAndCircularRejection() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad", "und"));

        // Nivel 0: Producto Terminado
        Articulo pt = articuloRepository.save(new Articulo(und, "BIC-100", "Bicicleta de Paseo", TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 2, BigDecimal.ZERO));
        // Nivel 1: Subensamble
        Articulo subRueda = articuloRepository.save(new Articulo(und, "RUE-01", "Rueda Armada", TipoArticulo.SUBENSAMBLE, OrigenArticulo.FABRICADO, 1, BigDecimal.ZERO));
        // Nivel 2: Componentes / Materia Prima
        Articulo llanta = articuloRepository.save(new Articulo(und, "LLA-01", "Llanta de Caucho", TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 3, BigDecimal.ZERO));
        Articulo radio = articuloRepository.save(new Articulo(und, "RAD-01", "Radio de Acero", TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 2, BigDecimal.ZERO));

        // BOM para Rueda Armada (subensamble): 1 Llanta (0% merma) y 36 Radios (5% merma)
        mockMvc.perform(post("/api/boms")
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "componentes": [
                                    {"idComponente": %d, "cantidad": 1.0, "merma": 0.0},
                                    {"idComponente": %d, "cantidad": 36.0, "merma": 5.0}
                                  ]
                                }
                                """, subRueda.getId(), llanta.getId(), radio.getId())))
                .andExpect(status().isCreated());

        // BOM para Bicicleta: 2 Ruedas Armadas
        mockMvc.perform(post("/api/boms")
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "componentes": [
                                    {"idComponente": %d, "cantidad": 2.0, "merma": 0.0}
                                  ]
                                }
                                """, pt.getId(), subRueda.getId())))
                .andExpect(status().isCreated());

        // Verificar Explosión multinivel
        mockMvc.perform(get("/api/articulos/" + pt.getId() + "/explosion")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("BIC-100"))
                .andExpect(jsonPath("$.componentes[0].codigo").value("RUE-01"))
                .andExpect(jsonPath("$.componentes[0].componentes").isArray());

        // Verificar Low-Level Code automático
        mockMvc.perform(get("/api/articulos/" + radio.getId())
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lowLevelCode").value(2));

        // Verificar Implosión ("dónde se usa"): el radio se usa en la Rueda Armada
        mockMvc.perform(get("/api/articulos/" + radio.getId() + "/implosion")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codigoPadre").value("RUE-01"))
                .andExpect(jsonPath("$[0].cantidadRequerida").value(36.0))
                .andExpect(jsonPath("$[0].merma").value(5.0));

        // Intento de Referencia Circular: intentar agregar BIC-100 dentro de Llanta
        mockMvc.perform(post("/api/boms")
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "componentes": [
                                    {"idComponente": %d, "cantidad": 1.0, "merma": 0.0}
                                  ]
                                }
                                """, llanta.getId(), pt.getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void inventoryKardexAndNegativeStockRejection() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad", "und"));
        Articulo art = articuloRepository.save(new Articulo(und, "MAT-01", "Tornillo 3/8", TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        Almacen alm = almacenRepository.save(new Almacen("Almacén Principal"));

        // 1. ENTRADA de 100 unidades
        mockMvc.perform(post("/api/movimientos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "idAlmacen": %d,
                                  "tipo": "ENTRADA",
                                  "cantidad": 100.0,
                                  "motivo": "Compra inicial a proveedor"
                                }
                                """, art.getId(), alm.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldoResultante").value(100.0));

        // 2. SALIDA de 40 unidades -> Saldo resultante 60
        mockMvc.perform(post("/api/movimientos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "idAlmacen": %d,
                                  "tipo": "SALIDA",
                                  "cantidad": 40.0,
                                  "motivo": "Consumo para ensamble"
                                }
                                """, art.getId(), alm.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldoResultante").value(60.0));

        // 3. Intento de SALIDA de 80 unidades (excede 60 disponibles) -> Rechazo con 409 Conflict
        mockMvc.perform(post("/api/movimientos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "idAlmacen": %d,
                                  "tipo": "SALIDA",
                                  "cantidad": 80.0,
                                  "motivo": "Intento salida excesiva"
                                }
                                """, art.getId(), alm.getId())))
                .andExpect(status().isConflict());

        // 4. Verificar consulta de saldos
        mockMvc.perform(get("/api/saldos?articuloId=" + art.getId() + "&almacenId=" + alm.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cantidadDisponible").value(60.0));

        // 5. Verificar Kardex
        mockMvc.perform(get("/api/movimientos?articuloId=" + art.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].tipo").value("ENTRADA"))
                .andExpect(jsonPath("$[1].tipo").value("SALIDA"))
                .andExpect(jsonPath("$[1].saldoResultante").value(60.0));
    }

    @Test
    void testSecurityPermissionsBoundary() throws Exception {
        // Comprador intentando crear un BOM -> 403 Forbidden (no tiene PERMISO_BOM_CREAR)
        mockMvc.perform(post("/api/boms")
                        .header("Authorization", "Bearer " + compradorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idArticulo\":1,\"componentes\":[{\"idComponente\":2,\"cantidad\":1.0,\"merma\":0.0}]}"))
                .andExpect(status().isForbidden());

        // Comprador intentando editar configuración del sistema -> 403 Forbidden
        mockMvc.perform(put("/api/configuracion")
                        .header("Authorization", "Bearer " + compradorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"horizonteSemanas\":20,\"unidadTiempoDefecto\":\"SEMANA\",\"moneda\":\"BOB\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void testSP14RolesAlmaceneroYJefeProduccion() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad", "und"));
        Articulo mat = articuloRepository.save(new Articulo(und, "MAT-X", "Material de Prueba", TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));

        // ALMACENERO no administra almacenes; un administrador lo crea y lo asigna.
        mockMvc.perform(post("/api/almacenes")
                        .header("Authorization", "Bearer " + almaceneroToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Almacén Almacenero\"}"))
                .andExpect(status().isForbidden());

        MvcResult res = mockMvc.perform(post("/api/almacenes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Almacén Almacenero\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long almId = ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.id")).longValue();
        Long almaceneroId = usuarioRepository.findByEmailIgnoreCase("alma@nexo.test")
                .orElseThrow().getId();
        mockMvc.perform(put("/api/users/" + almaceneroId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "nombre": "Alma",
                                  "apellido": "Nexo",
                                  "email": "alma@nexo.test",
                                  "activo": true,
                                  "almacenIds": [%d]
                                }
                                """, almId)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/movimientos")
                        .header("Authorization", "Bearer " + almaceneroToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "idAlmacen": %d,
                                  "tipo": "ENTRADA",
                                  "cantidad": 25.0,
                                  "motivo": "Recepción de almacén"
                                }
                                """, mat.getId(), almId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldoResultante").value(25.0));

        mockMvc.perform(get("/api/saldos?almacenId=" + almId)
                        .header("Authorization", "Bearer " + almaceneroToken))
                .andExpect(status().isOk());

        // ALMACENERO no puede crear artículos, administrar almacenes ni editar configuración
        mockMvc.perform(post("/api/almacenes")
                        .header("Authorization", "Bearer " + almaceneroToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Almacén no autorizado\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/articulos")
                        .header("Authorization", "Bearer " + almaceneroToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idUnidad\":1,\"codigo\":\"X\",\"descripcion\":\"X\",\"tipo\":\"COMPONENTE\",\"leadTime\":1,\"consumoAnual\":0}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/configuracion")
                        .header("Authorization", "Bearer " + almaceneroToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"horizonteSemanas\":8,\"unidadTiempoDefecto\":\"SEMANA\",\"moneda\":\"BOB\"}"))
                .andExpect(status().isForbidden());

        // JEFE_PRODUCCION consulta y arma BOM, pero no gestiona inventario/almacenes
        Articulo pt = articuloRepository.save(new Articulo(und, "PT-09", "Producto Terminado", TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 2, BigDecimal.ZERO));

        mockMvc.perform(post("/api/boms")
                        .header("Authorization", "Bearer " + jefeProduccionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "componentes": [
                                    {"idComponente": %d, "cantidad": 2.0, "merma": 0.0}
                                  ]
                                }
                                """, pt.getId(), mat.getId())))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/articulos/" + pt.getId() + "/explosion")
                        .header("Authorization", "Bearer " + jefeProduccionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.componentes[0].codigo").value("MAT-X"));

        mockMvc.perform(post("/api/almacenes")
                        .header("Authorization", "Bearer " + jefeProduccionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"No debería\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/movimientos")
                        .header("Authorization", "Bearer " + jefeProduccionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"idArticulo\":%d,\"idAlmacen\":%d,\"tipo\":\"ENTRADA\",\"cantidad\":1.0,\"motivo\":\"x\"}",
                                mat.getId(), almId)))
                .andExpect(status().isForbidden());
    }

    @Test
    void testSP39AlmacenesUbicacionesCRUD() throws Exception {
        mockMvc.perform(post("/api/almacenes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Planta A\"}"))
                .andExpect(status().isCreated());

        // Duplicado case-insensitive -> 409
        mockMvc.perform(post("/api/almacenes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"planta a\"}"))
                .andExpect(status().isConflict());

        MvcResult res = mockMvc.perform(post("/api/almacenes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Planta B\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long almB = ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(put("/api/almacenes/" + almB)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Planta Beta\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Planta Beta"));

        // 404 al actualizar almacén inexistente
        mockMvc.perform(put("/api/almacenes/999999")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"X\"}"))
                .andExpect(status().isNotFound());

        // Ubicaciones: crear, duplicado 409, actualizar, eliminar
        mockMvc.perform(post("/api/almacenes/" + almB + "/ubicaciones")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"A-01\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/almacenes/" + almB + "/ubicaciones")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"a-01\"}"))
                .andExpect(status().isConflict());

        MvcResult resUbi = mockMvc.perform(post("/api/almacenes/" + almB + "/ubicaciones")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"B-01\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long ubiId = ((Number) JsonPath.read(resUbi.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(put("/api/almacenes/" + almB + "/ubicaciones/" + ubiId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"B-02\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("B-02"));

        mockMvc.perform(delete("/api/almacenes/" + almB + "/ubicaciones/" + ubiId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // Desactivar almacén (soft delete)
        mockMvc.perform(delete("/api/almacenes/" + almB)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/almacenes")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + almB + ")].activo").value(false));
    }

    @Test
    void testDisableAlmacenWithStockIsRejectedAndSaldosExcludeInactive() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad Inventario", "uinv"));
        Articulo art = articuloRepository.save(new Articulo(und, "INV-01", "Artículo con stock",
                TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));

        // Almacén con stock: no puede desactivarse ni por DELETE ni por PUT (activo=false)
        Almacen conStock = almacenRepository.save(new Almacen("Almacén con stock"));
        registrarMovimiento(art.getId(), conStock.getId(), "ENTRADA", 10.0, adminToken);

        mockMvc.perform(delete("/api/almacenes/" + conStock.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/almacenes/" + conStock.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Almacén con stock\",\"activo\":false}"))
                .andExpect(status().isConflict());

        // Almacén sin stock puede desactivarse y sus saldos se excluyen del listado
        Almacen sinStock = almacenRepository.save(new Almacen("Almacén sin stock"));
        Stock stockCero = new Stock(art, sinStock);
        stockCero.setCantidadDisponible(BigDecimal.ZERO);
        stockRepository.save(stockCero);

        mockMvc.perform(delete("/api/almacenes/" + sinStock.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/saldos?articuloId=" + art.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombreAlmacen == 'Almacén sin stock')]").isEmpty());
    }

    @Test
    void testSP44AjustesDeInventario() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad", "und"));
        Articulo art = articuloRepository.save(new Articulo(und, "AJ-01", "Artículo con ajustes", TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        Almacen alm = almacenRepository.save(new Almacen("Almacén Ajustes"));

        registrarMovimiento(art.getId(), alm.getId(), "ENTRADA", 100.0, adminToken);

        mockMvc.perform(post("/api/movimientos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "idAlmacen": %d,
                                  "tipo": "AJUSTE_POSITIVO",
                                  "cantidad": 30.0,
                                  "motivo": "Conteo físico a favor"
                                }
                                """, art.getId(), alm.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldoResultante").value(130.0));

        // Ajuste negativo excesivo -> 409
        mockMvc.perform(post("/api/movimientos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "idAlmacen": %d,
                                  "tipo": "AJUSTE_NEGATIVO",
                                  "cantidad": 300.0,
                                  "motivo": "Merma detectada excesiva"
                                }
                                """, art.getId(), alm.getId())))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/movimientos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "idAlmacen": %d,
                                  "tipo": "AJUSTE_NEGATIVO",
                                  "cantidad": 20.0,
                                  "motivo": "Merma real detectada"
                                }
                                """, art.getId(), alm.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldoResultante").value(110.0));
    }

    @Test
    void testSP46KardexFiltradoPorRangoDeFechas() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad", "und"));
        Articulo art = articuloRepository.save(new Articulo(und, "KF-01", "Artículo para kardex", TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        Almacen alm = almacenRepository.save(new Almacen("Almacén Kardex"));

        registrarMovimiento(art.getId(), alm.getId(), "ENTRADA", 100.0, adminToken);

        mockMvc.perform(post("/api/movimientos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "idAlmacen": %d,
                                  "tipo": "SALIDA",
                                  "cantidad": 40.0,
                                  "motivo": "Salida filtrable"
                                }
                                """, art.getId(), alm.getId())))
                .andExpect(status().isCreated());

        // Leer el kardex completo para usar las fechas tal y como se persisten
        MvcResult kardexRes = mockMvc.perform(get("/api/movimientos?articuloId=" + art.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andReturn();
        String fechaEntrada = JsonPath.read(kardexRes.getResponse().getContentAsString(), "$[0].fecha");
        String fechaSalida = JsonPath.read(kardexRes.getResponse().getContentAsString(), "$[1].fecha");

        // Rango acotado a la ENTRADA: solo debe devolver ese movimiento
        mockMvc.perform(get("/api/movimientos?articuloId=" + art.getId()
                        + "&desde=" + fechaEntrada
                        + "&hasta=" + fechaEntrada)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tipo").value("ENTRADA"))
                .andExpect(jsonPath("$[0].saldoResultante").value(100.0));

        // Rango acotado a la SALIDA: solo ese movimiento, con saldo acumulado absoluto (100 - 40)
        mockMvc.perform(get("/api/movimientos?articuloId=" + art.getId()
                        + "&desde=" + fechaSalida
                        + "&hasta=" + fechaSalida)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tipo").value("SALIDA"))
                .andExpect(jsonPath("$[0].saldoResultante").value(60.0));
    }

    @Test
    void testSP52ParametrosPlanificacion() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad", "und"));
        Articulo art = articuloRepository.save(new Articulo(und, "PP-01", "Artículo con parámetros", TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));

        mockMvc.perform(get("/api/articulos/" + art.getId() + "/parametros-planificacion")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/articulos/" + art.getId() + "/parametros-planificacion")
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stockSeguridad": 50.0,
                                  "puntoReorden": 120.0,
                                  "loteMinimo": 10.0,
                                  "loteMultiplo": 5.0,
                                  "politicaLote": "POQ"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockSeguridad").value(50.0))
                .andExpect(jsonPath("$.puntoReorden").value(120.0))
                .andExpect(jsonPath("$.loteMinimo").value(10.0))
                .andExpect(jsonPath("$.loteMultiplo").value(5.0))
                .andExpect(jsonPath("$.politicaLote").value("POQ"));

        // Persistido: releer
        mockMvc.perform(get("/api/articulos/" + art.getId() + "/parametros-planificacion")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.politicaLote").value("POQ"));
    }

    @Test
    void testSP22FiltrosDeArticulos() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad", "und"));
        crearArticulo("AB-A", "Producto Técnico A", und.getId(), new BigDecimal("10000.0"));
        crearArticulo("AB-B", "Producto Técnico B", und.getId(), new BigDecimal("2000.0"));
        crearArticulo("AB-C", "Repuesto Común C", und.getId(), new BigDecimal("500.0"));

        mockMvc.perform(post("/api/articulos/calcular-abc")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk());

        // Filtro por texto (código)
        mockMvc.perform(get("/api/articulos?q=AB-B")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].codigo").value("AB-B"));

        // Filtro por tipo
        mockMvc.perform(get("/api/articulos?tipo=PRODUCTO_TERMINADO")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        // Filtro por clase ABC (80/15/5)
        mockMvc.perform(get("/api/articulos?clase=A")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].codigo").value("AB-A"));
    }

    @Test
    void testSettingsCalendarioAndUnidadesMedidaCrud() throws Exception {
        // --- Calendario: crear, duplicado y validación de motivo ---
        MvcResult creado = mockMvc.perform(post("/api/configuracion/calendario")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\":\"2026-11-02\",\"esLaborable\":false,\"motivoNoLaborable\":\"Día de Difuntos\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fecha").value("2026-11-02"))
                .andExpect(jsonPath("$.esLaborable").value(false))
                .andExpect(jsonPath("$.motivoNoLaborable").value("Día de Difuntos"))
                .andReturn();
        Long calendarioId = ((Number) JsonPath.read(creado.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(post("/api/configuracion/calendario")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\":\"2026-11-02\",\"esLaborable\":true}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/configuracion/calendario")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fecha\":\"2026-11-03\",\"esLaborable\":false}"))
                .andExpect(status().isBadRequest());

        // --- Calendario: listar con filtro de rango ---
        mockMvc.perform(get("/api/configuracion/calendario?desde=2026-11-02&hasta=2026-11-02")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(calendarioId))
                .andExpect(jsonPath("$[0].motivoNoLaborable").value("Día de Difuntos"));

        mockMvc.perform(get("/api/configuracion/calendario?desde=2026-11-05&hasta=2026-11-01")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        // --- Calendario: actualizar y eliminar ---
        mockMvc.perform(put("/api/configuracion/calendario/" + calendarioId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"esLaborable\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.esLaborable").value(true));

        mockMvc.perform(delete("/api/configuracion/calendario/" + calendarioId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/configuracion/calendario?desde=2026-11-02&hasta=2026-11-02")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(delete("/api/configuracion/calendario/" + calendarioId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // --- Unidades de medida: listar y actualizar ---
        UnidadMedida metro = unidadMedidaRepository.save(new UnidadMedida("Metro", "m"));

        mockMvc.perform(get("/api/unidades-medida")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.simbolo == 'm')].nombre").value("Metro"));

        mockMvc.perform(put("/api/unidades-medida/" + metro.getId())
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Metro lineal\",\"simbolo\":\"ml\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Metro lineal"))
                .andExpect(jsonPath("$.simbolo").value("ml"));

        mockMvc.perform(put("/api/unidades-medida/999999")
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Inexistente\",\"simbolo\":\"inex\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void testArticuloUpdateAndDisableCoverage() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad Catálogo", "ucat"));
        Long articuloId = crearArticulo("CAT-01", "Artículo editable", und.getId(), new BigDecimal("100.0"));

        // PUT con permiso ARTICULOS_EDITAR
        mockMvc.perform(put("/api/articulos/" + articuloId)
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idUnidad": %d,
                                  "codigo": "CAT-01B",
                                  "descripcion": "Artículo editado",
                                  "tipo": "COMPONENTE",
                                  "origen": "COMPRADO",
                                  "leadTime": 5,
                                  "consumoAnual": 250.0
                                }
                                """, und.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("CAT-01B"))
                .andExpect(jsonPath("$.descripcion").value("Artículo editado"))
                .andExpect(jsonPath("$.tipo").value("COMPONENTE"))
                .andExpect(jsonPath("$.leadTime").value(5));

        // Desactivar vía PUT sin permiso ARTICULOS_DESACTIVAR -> 403
        mockMvc.perform(put("/api/articulos/" + articuloId)
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"idUnidad": %d, "codigo": "CAT-01B", "descripcion": "Artículo editado",
                                 "tipo": "COMPONENTE", "leadTime": 5, "activo": false}
                                """, und.getId())))
                .andExpect(status().isForbidden());

        // Jefe de producción sí tiene ARTICULOS_DESACTIVAR
        mockMvc.perform(put("/api/articulos/" + articuloId)
                        .header("Authorization", "Bearer " + jefeProduccionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"idUnidad": %d, "codigo": "CAT-01B", "descripcion": "Artículo editado",
                                 "tipo": "COMPONENTE", "leadTime": 5, "activo": false}
                                """, und.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        // DELETE (soft delete) y verificación
        mockMvc.perform(delete("/api/articulos/" + articuloId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/articulos/" + articuloId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mockMvc.perform(get("/api/articulos/999999")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void testUbicacionesListingEndpoint() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/almacenes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Almacén Ubicaciones\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long almacenId = ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(post("/api/almacenes/" + almacenId + "/ubicaciones")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"U-01\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/almacenes/" + almacenId + "/ubicaciones")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"U-02\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/almacenes/" + almacenId + "/ubicaciones")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.nombre == 'U-01')].nombreAlmacen").value("Almacén Ubicaciones"));

        mockMvc.perform(get("/api/almacenes/999999/ubicaciones")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void testBomListGetUpdateAndDisableCoverage() throws Exception {
        UnidadMedida und = unidadMedidaRepository.save(new UnidadMedida("Unidad BOM", "ubom"));
        Articulo padre = articuloRepository.save(new Articulo(und, "BOM-PT", "Padre BOM", TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 1, BigDecimal.ZERO));
        Articulo componente1 = articuloRepository.save(new Articulo(und, "BOM-C1", "Componente 1", TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        Articulo componente2 = articuloRepository.save(new Articulo(und, "BOM-C2", "Componente 2", TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));

        MvcResult creado = mockMvc.perform(post("/api/boms")
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"idArticulo": %d, "componentes": [{"idComponente": %d, "cantidad": 2.0, "merma": 0.0}]}
                                """, padre.getId(), componente1.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        Long bomId = ((Number) JsonPath.read(creado.getResponse().getContentAsString(), "$.id")).longValue();

        // Listar colección completa y filtrada
        mockMvc.perform(get("/api/boms")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].codigoArticulo").value("BOM-PT"));

        mockMvc.perform(get("/api/boms?articuloId=" + padre.getId())
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].componentes[0].codigoComponente").value("BOM-C1"));

        // Consultar por id y 404 para inexistente
        mockMvc.perform(get("/api/boms/" + bomId)
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bomId))
                .andExpect(jsonPath("$.componentes.length()").value(1));

        mockMvc.perform(get("/api/boms/999999")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isNotFound());

        // PUT reemplaza componentes (C1 -> C2)
        mockMvc.perform(put("/api/boms/" + bomId)
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"componentes": [{"idComponente": %d, "cantidad": 3.0, "merma": 2.5}]}
                                """, componente2.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.componentes.length()").value(1))
                .andExpect(jsonPath("$.componentes[0].codigoComponente").value("BOM-C2"))
                .andExpect(jsonPath("$.componentes[0].cantidad").value(3.0))
                .andExpect(jsonPath("$.componentes[0].merma").value(2.5));

        // PUT que intenta desactivar sin permiso BOM_DESACTIVAR -> 403
        mockMvc.perform(put("/api/boms/" + bomId)
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"estado": "INACTIVO", "componentes": [{"idComponente": %d, "cantidad": 3.0, "merma": 2.5}]}
                                """, componente2.getId())))
                .andExpect(status().isForbidden());

        // DELETE (admin tiene BOM_DESACTIVAR) -> queda INACTIVO
        mockMvc.perform(delete("/api/boms/" + bomId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/boms/" + bomId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INACTIVO"));
    }

    @Test
    void testSystemInfoPublicEndpoint() throws Exception {
        mockMvc.perform(get("/api/system/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("NexoMRP"))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.architecture").value("modular-monolith"));
    }

    private void registrarMovimiento(Long articuloId, Long almacenId, String tipo, double cantidad, String token) throws Exception {
        mockMvc.perform(post("/api/movimientos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idArticulo": %d,
                                  "idAlmacen": %d,
                                  "tipo": "%s",
                                  "cantidad": %s,
                                  "motivo": "Test"
                                }
                                """, articuloId, almacenId, tipo, Double.toString(cantidad))))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private Long crearArticulo(String codigo, String descripcion, Long idUnidad, BigDecimal consumo) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/articulos")
                        .header("Authorization", "Bearer " + planificadorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "idUnidad": %d,
                                  "codigo": "%s",
                                  "descripcion": "%s",
                                  "tipo": "PRODUCTO_TERMINADO",
                                  "leadTime": 3,
                                  "consumoAnual": %s
                                }
                                """, idUnidad, codigo, descripcion, consumo.toString())))
                .andExpect(status().isCreated())
                .andReturn();

        return ((Number) JsonPath.read(res.getResponse().getContentAsString(), "$.id")).longValue();
    }
}
