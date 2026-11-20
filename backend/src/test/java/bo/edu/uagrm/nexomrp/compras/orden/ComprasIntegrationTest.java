package bo.edu.uagrm.nexomrp.compras.orden;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;

import org.hamcrest.Matchers;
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
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.compras.ArticuloProveedor;
import bo.edu.uagrm.nexomrp.compras.ArticuloProveedorRepository;
import bo.edu.uagrm.nexomrp.compras.Proveedor;
import bo.edu.uagrm.nexomrp.compras.ProveedorRepository;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.AlertaVencimientoService;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.LoteStockRepository;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventarioRepository;
import bo.edu.uagrm.nexomrp.inventory.OrigenMovimiento;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.mrp.EstadoCorrida;
import bo.edu.uagrm.nexomrp.mrp.MrpCorrida;
import bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrp;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrpRepository;
import bo.edu.uagrm.nexomrp.mrp.TipoCorrida;
import bo.edu.uagrm.nexomrp.mrp.TipoOrdenMrp;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
import bo.edu.uagrm.nexomrp.notification.TipoNotificacion;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/** HU-26 a HU-29 y HU-14: órdenes de compra, aprobación, recepción con lotes y evaluación del proveedor. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ComprasIntegrationTest {

    private static final String COMPRADORA = "carla.compras@nexo.test";
    private static final String GERENTE = "gerente.compras@nexo.test";

    @Autowired MockMvc mockMvc;
    @Autowired OrdenCompraRepository ordenRepository;
    @Autowired RecepcionCompraRepository recepcionRepository;
    @Autowired ProveedorRepository proveedorRepository;
    @Autowired ArticuloProveedorRepository articuloProveedorRepository;
    @Autowired ArticuloRepository articuloRepository;
    @Autowired UnidadMedidaRepository unidadRepository;
    @Autowired AlmacenRepository almacenRepository;
    @Autowired StockRepository stockRepository;
    @Autowired LoteStockRepository loteRepository;
    @Autowired MovimientoInventarioRepository movimientoRepository;
    @Autowired NotificacionRepository notificacionRepository;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired RolRepository rolRepository;
    @Autowired PermisoRepository permisoRepository;
    @Autowired MrpCorridaRepository corridaRepository;
    @Autowired OrdenPlanificadaMrpRepository planificadaRepository;
    @Autowired AlertaVencimientoService alertaVencimiento;

    private Proveedor maderas;
    private Proveedor quimicos;
    private Articulo tabla;
    private Articulo barniz;
    private Almacen almacen;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        limpiar();
        // Quien aprueba recibe el aviso de la compra por aprobar: necesita ver notificaciones y aprobar.
        Permiso verAvisos = permisoRepository.findByModuloAndAccion("NOTIFICACIONES", "CONSULTAR")
                .orElseGet(() -> permisoRepository.save(new Permiso("NOTIFICACIONES", "CONSULTAR")));
        Permiso aprobar = permisoRepository.findByModuloAndAccion("COMPRAS", "APROBAR")
                .orElseGet(() -> permisoRepository.save(new Permiso("COMPRAS", "APROBAR")));
        Permiso verInventario = permisoRepository.findByModuloAndAccion("INVENTARIO", "CONSULTAR")
                .orElseGet(() -> permisoRepository.save(new Permiso("INVENTARIO", "CONSULTAR")));
        Rol aprobador = new Rol("GERENTE_COMPRAS_PRUEBA");
        // También ve inventario: recibe los avisos de lotes por vencer.
        aprobador.setPermisos(Set.of(verAvisos, aprobar, verInventario));
        aprobador = rolRepository.save(aprobador);
        Usuario gerente = new Usuario("Gina", "Gerente", GERENTE, "hash");
        gerente.setRoles(Set.of(aprobador));
        usuarioRepository.save(gerente);
        usuarioRepository.save(new Usuario("Carla", "Compras", COMPRADORA, "hash"));

        UnidadMedida pieza = unidadRepository.save(new UnidadMedida("Pieza compras", "pzc"));
        tabla = articuloRepository.save(new Articulo(pieza, "MP-TABLA-OC", "Tabla de pino", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 7, BigDecimal.ONE));
        barniz = new Articulo(pieza, "MP-BARNIZ-OC", "Barniz al agua", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 5, BigDecimal.ONE);
        barniz.setControlaLote(true);
        barniz = articuloRepository.save(barniz);
        maderas = proveedorRepository.save(new Proveedor("Maderas del Oriente"));
        quimicos = proveedorRepository.save(new Proveedor("Químicos Andinos"));
        ArticuloProveedor ap = new ArticuloProveedor(tabla, maderas, new BigDecimal("12.50"), 7);
        ap.setEsPredeterminado(true);
        articuloProveedorRepository.save(ap);
        ArticuloProveedor ap2 = new ArticuloProveedor(barniz, quimicos, new BigDecimal("80"), 5);
        articuloProveedorRepository.save(ap2);
        almacen = almacenRepository.save(new Almacen("Materia prima OC"));
    }

    @AfterEach
    void tearDown() {
        TenantContext.setTenantId(1L);
        limpiar();
        TenantContext.clear();
    }

    private void limpiar() {
        notificacionRepository.deleteAll();
        recepcionRepository.deleteAll();
        ordenRepository.deleteAll();
        loteRepository.deleteAll();
        movimientoRepository.deleteAll();
        stockRepository.deleteAll();
        planificadaRepository.deleteAll();
        corridaRepository.deleteAll();
        articuloProveedorRepository.deleteAll();
        proveedorRepository.deleteAll();
        articuloRepository.deleteAll();
        almacenRepository.deleteAll();
        usuarioRepository.findByEmailIgnoreCase(GERENTE).ifPresent(usuarioRepository::delete);
        usuarioRepository.findByEmailIgnoreCase(COMPRADORA).ifPresent(usuarioRepository::delete);
        rolRepository.findByNombreIgnoreCase("GERENTE_COMPRAS_PRUEBA").ifPresent(rolRepository::delete);
    }

    private static RequestPostProcessor como(String email, String... permisos) {
        return user(email).authorities(Arrays.stream(permisos).map(p -> new SimpleGrantedAuthority("PERMISO_" + p)).toList());
    }

    private long crear(String lineasJson, LocalDate entrega) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/compras/ordenes").with(como(COMPRADORA, "COMPRAS_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proveedorId\": %d, \"fechaEntrega\": \"%s\", \"lineas\": [%s]}"
                                .formatted(maderas.getId(), entrega, lineasJson)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(Matchers.startsWith("OC-")))
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andReturn();
        TenantContext.setTenantId(1L);
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private void aprobar(long id) throws Exception {
        mockMvc.perform(post("/api/compras/ordenes/" + id + "/enviar").with(como(COMPRADORA, "COMPRAS_CREAR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("POR_APROBAR"));
        mockMvc.perform(post("/api/compras/ordenes/" + id + "/aprobar").with(como(GERENTE, "COMPRAS_APROBAR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("APROBADA"))
                .andExpect(jsonPath("$.aprobadoPor").value("Gina Gerente"));
        TenantContext.setTenantId(1L);
    }

    @Test
    void cicloCompletoConPrecioDelProveedorRecepcionParcialYEvaluacion() throws Exception {
        LocalDate hoy = LocalDate.now(OrdenCompraService.ZONA_NEGOCIO);
        // Sin precio: toma el de la ficha del proveedor (12,50).
        long id = crear("{\"articuloId\": %d, \"cantidad\": 100}".formatted(tabla.getId()), hoy.plusDays(3));
        mockMvc.perform(get("/api/compras/ordenes/" + id).with(como(COMPRADORA, "COMPRAS_CONSULTAR")))
                .andExpect(jsonPath("$.orden.total").value(1250.0))
                .andExpect(jsonPath("$.orden.lineas[0].precioUnitario").value(12.5));

        // La compradora no aprueba; el aviso le llega a quien puede aprobar.
        mockMvc.perform(post("/api/compras/ordenes/" + id + "/enviar").with(como(COMPRADORA, "COMPRAS_CREAR")))
                .andExpect(status().isOk());
        TenantContext.setTenantId(1L);
        // Solo los avisos de las cuentas de esta prueba: otra clase del mismo contexto puede dejar quien también aprueba.
        Long gerenteId = usuarioRepository.findByEmailIgnoreCase(GERENTE).orElseThrow().getId();
        Long compradoraId = usuarioRepository.findByEmailIgnoreCase(COMPRADORA).orElseThrow().getId();
        assertThat(notificacionRepository.findAll()).noneMatch(n -> n.getUsuario().getId().equals(compradoraId));
        assertThat(notificacionRepository.findAll()).filteredOn(n -> n.getUsuario().getId().equals(gerenteId))
                .singleElement().satisfies(n -> {
            assertThat(n.getTipo()).isEqualTo(TipoNotificacion.COMPRA_POR_APROBAR);
            assertThat(n.getTitulo()).startsWith("Compra por aprobar: OC-");
            assertThat(n.getDetalle()).contains("1.250,00");
        });
        mockMvc.perform(post("/api/compras/ordenes/" + id + "/aprobar").with(como(COMPRADORA, "COMPRAS_CREAR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/compras/ordenes/" + id + "/aprobar").with(como(GERENTE, "COMPRAS_APROBAR")))
                .andExpect(status().isOk());
        TenantContext.setTenantId(1L);
        long linea = ordenRepository.buscar(id).orElseThrow().getLineas().getFirst().getId();

        // Recepción parcial (60) y luego el resto (40): entra al almacén con el origen de la compra.
        recibir(id, linea, "60", null, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.orden.estado").value("PARCIAL"))
                .andExpect(jsonPath("$.orden.lineas[0].cantidadPendiente").value(40.0));
        recibir(id, linea, "41", null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(Matchers.containsString("faltan 40")));
        recibir(id, linea, "40", null, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.orden.estado").value("RECIBIDA"))
                .andExpect(jsonPath("$.recepciones.length()").value(2));

        TenantContext.setTenantId(1L);
        assertThat(stockRepository.obtenerDisponible(tabla.getId(), almacen.getId())).isEqualByComparingTo("100");
        assertThat(movimientoRepository.findAll()).hasSize(2).allSatisfy(m -> {
            assertThat(m.getOrigen()).isEqualTo(OrigenMovimiento.RECEPCION_COMPRA);
            assertThat(m.getReferencia()).startsWith("OC-");
        });

        // HU-29: todo a tiempo y completo.
        mockMvc.perform(get("/api/compras/evaluacion-proveedores").with(como(COMPRADORA, "PROVEEDORES_CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].proveedor").value("Maderas del Oriente"))
                .andExpect(jsonPath("$[0].puntaje").value(100.0))
                .andExpect(jsonPath("$[0].calificacion").value("A"))
                .andExpect(jsonPath("$[0].recepciones").value(2));

        mockMvc.perform(get("/api/compras/ordenes/" + id + "/pdf").with(como(COMPRADORA, "COMPRAS_CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(result -> assertThat(new String(result.getResponse().getContentAsByteArray(), 0, 4))
                        .isEqualTo("%PDF"));
    }

    private org.springframework.test.web.servlet.ResultActions recibir(long id, long linea, String cantidad, String lote,
            LocalDate vence) throws Exception {
        String extra = lote == null ? "" : ", \"lote\": \"%s\", \"fechaVencimiento\": \"%s\"".formatted(lote, vence);
        return mockMvc.perform(post("/api/compras/ordenes/" + id + "/recepciones").with(como(COMPRADORA, "COMPRAS_RECIBIR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"almacenId\": %d, \"lineas\": [{\"lineaId\": %d, \"cantidad\": %s%s}]}"
                        .formatted(almacen.getId(), linea, cantidad, extra)));
    }

    @Test
    void rechazoConMotivoSeCorrigeYSeVuelveAEnviar() throws Exception {
        LocalDate hoy = LocalDate.now(OrdenCompraService.ZONA_NEGOCIO);
        long id = crear("{\"articuloId\": %d, \"cantidad\": 10, \"precioUnitario\": 15}".formatted(tabla.getId()),
                hoy.plusDays(2));
        mockMvc.perform(post("/api/compras/ordenes/" + id + "/enviar").with(como(COMPRADORA, "COMPRAS_CREAR")));
        mockMvc.perform(post("/api/compras/ordenes/" + id + "/rechazar").with(como(GERENTE, "COMPRAS_APROBAR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"  \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/compras/ordenes/" + id + "/rechazar").with(como(GERENTE, "COMPRAS_APROBAR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"El precio subió\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECHAZADA"))
                .andExpect(jsonPath("$.motivo").value("El precio subió"));
        // No se recibe lo que no está aprobado.
        TenantContext.setTenantId(1L);
        long linea = ordenRepository.buscar(id).orElseThrow().getLineas().getFirst().getId();
        recibir(id, linea, "1", null, null).andExpect(status().isConflict());

        mockMvc.perform(put("/api/compras/ordenes/" + id).with(como(COMPRADORA, "COMPRAS_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proveedorId\": %d, \"fechaEntrega\": \"%s\", \"lineas\": [{\"articuloId\": %d, \"cantidad\": 10, \"precioUnitario\": 13}]}"
                                .formatted(maderas.getId(), hoy.plusDays(2), tabla.getId())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(130.0));
        mockMvc.perform(post("/api/compras/ordenes/" + id + "/enviar").with(como(COMPRADORA, "COMPRAS_CREAR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("POR_APROBAR"))
                .andExpect(jsonPath("$.motivo").doesNotExist());
    }

    @Test
    void elMrpSeAgrupaPorProveedorYLoQueNoTieneProveedorSeAvisa() throws Exception {
        LocalDate hoy = LocalDate.now(OrdenCompraService.ZONA_NEGOCIO);
        MrpCorrida corrida = corridaRepository.save(new MrpCorrida(1L, "MRP-OC-1", TipoCorrida.OFICIAL,
                EstadoCorrida.COMPLETADA, null));
        OrdenPlanificadaMrp t1 = planificadaRepository.save(new OrdenPlanificadaMrp(corrida, 1L, tabla, TipoOrdenMrp.COMPRA,
                new BigDecimal("50"), hoy.plusDays(9), hoy.plusDays(2), 48));
        OrdenPlanificadaMrp t2 = planificadaRepository.save(new OrdenPlanificadaMrp(corrida, 1L, tabla, TipoOrdenMrp.COMPRA,
                new BigDecimal("30"), hoy.plusDays(16), hoy.plusDays(9), 49));
        // El barniz tiene un único proveedor sin marcar como predeterminado: se usa ese.
        OrdenPlanificadaMrp b1 = planificadaRepository.save(new OrdenPlanificadaMrp(corrida, 1L, barniz, TipoOrdenMrp.COMPRA,
                new BigDecimal("4"), hoy.plusDays(9), hoy.plusDays(4), 48));

        mockMvc.perform(get("/api/compras/candidatas-mrp").with(como(COMPRADORA, "COMPRAS_CREAR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.articuloCodigo == 'MP-TABLA-OC')].proveedor").value(Matchers.everyItem(
                        Matchers.is("Maderas del Oriente"))));
        mockMvc.perform(post("/api/compras/ordenes/desde-mrp").with(como(COMPRADORA, "COMPRAS_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ordenesPlanificadas\": [%d, %d, %d]}".formatted(t1.getId(), t2.getId(), b1.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creadas.length()").value(2))
                .andExpect(jsonPath("$.omitidas.length()").value(0))
                .andExpect(jsonPath("$.creadas[?(@.proveedor == 'Maderas del Oriente')].lineas.length()").value(2));
        // Ya convertidas: no se repiten.
        mockMvc.perform(get("/api/compras/candidatas-mrp").with(como(COMPRADORA, "COMPRAS_CREAR")))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void lotesEntranConSuVencimientoSalenPrimeroLosQueVencenAntesYAvisan() throws Exception {
        LocalDate hoy = LocalDate.now(OrdenCompraService.ZONA_NEGOCIO);
        MvcResult r = mockMvc.perform(post("/api/compras/ordenes").with(como(COMPRADORA, "COMPRAS_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proveedorId\": %d, \"fechaEntrega\": \"%s\", \"lineas\": [{\"articuloId\": %d, \"cantidad\": 20}]}"
                                .formatted(quimicos.getId(), hoy, barniz.getId())))
                .andExpect(status().isCreated()).andReturn();
        TenantContext.setTenantId(1L);
        long id = ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
        aprobar(id);
        long linea = ordenRepository.buscar(id).orElseThrow().getLineas().getFirst().getId();
        recibir(id, linea, "8", "L-ABRIL", hoy.plusDays(120)).andExpect(status().isOk());
        recibir(id, linea, "12", "L-MARZO", hoy.plusDays(10)).andExpect(status().isOk());

        // Salida de 15 sin lote: 12 del lote que vence antes y 3 del siguiente.
        mockMvc.perform(post("/api/movimientos").with(como(COMPRADORA, "INVENTARIO_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idArticulo\": %d, \"idAlmacen\": %d, \"tipo\": \"SALIDA\", \"cantidad\": 15, \"motivo\": \"Pintado\"}"
                                .formatted(barniz.getId(), almacen.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lote").value("L-ABRIL"));
        mockMvc.perform(get("/api/lotes").param("articuloId", barniz.getId().toString())
                        .with(como(COMPRADORA, "INVENTARIO_CONSULTAR")))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].lote").value("L-ABRIL"))
                .andExpect(jsonPath("$[0].cantidad").value(5.0));

        // Una entrada manual de un artículo con lotes exige el lote.
        mockMvc.perform(post("/api/movimientos").with(como(COMPRADORA, "INVENTARIO_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idArticulo\": %d, \"idAlmacen\": %d, \"tipo\": \"ENTRADA\", \"cantidad\": 1, \"motivo\": \"Devolución\"}"
                                .formatted(barniz.getId(), almacen.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(Matchers.containsString("lote")));

        // Sp3-21: el lote que vence en 10 días ya se agotó; uno nuevo que vence en 5 avisa.
        mockMvc.perform(post("/api/movimientos").with(como(COMPRADORA, "INVENTARIO_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idArticulo\": %d, \"idAlmacen\": %d, \"tipo\": \"ENTRADA\", \"cantidad\": 2, \"motivo\": \"Muestra\", \"lote\": \"l-corto\", \"fechaVencimiento\": \"%s\"}"
                                .formatted(barniz.getId(), almacen.getId(), hoy.plusDays(5))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.lote").value("L-CORTO"));
        TenantContext.setTenantId(1L);
        assertThat(alertaVencimiento.revisar()).isEqualTo(1);
        assertThat(notificacionRepository.findAll()).anySatisfy(n -> {
            assertThat(n.getTipo()).isEqualTo(TipoNotificacion.LOTE_POR_VENCER);
            assertThat(n.getTitulo()).isEqualTo("Lote por vencer: MP-BARNIZ-OC · L-CORTO");
        });
        long avisos = notificacionRepository.count();
        alertaVencimiento.revisar();
        assertThat(notificacionRepository.count()).isEqualTo(avisos);
    }
}
