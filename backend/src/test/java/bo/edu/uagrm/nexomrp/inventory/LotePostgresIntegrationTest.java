package bo.edu.uagrm.nexomrp.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.CatalogDtos;
import bo.edu.uagrm.nexomrp.catalog.CatalogService;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.compras.Proveedor;
import bo.edu.uagrm.nexomrp.compras.ProveedorRepository;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.*;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/**
 * HU-14: Pruebas de integración sobre PostgreSQL real con Flyway V1-V43.
 * Valida disparadores plpgsql, integridad multi-tenant, procedimiento UNBATCHED,
 * algoritmos FEFO y regularizaciones idempotentes.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=clave-de-prueba-postgres-suficientemente-larga-123456",
        "stripe.mock-enabled=true",
        "stripe.mock-allowed=true"
})
@ActiveProfiles("postgres")
@EnabledIfEnvironmentVariable(named = "NEXOMRP_TEST_POSTGRES_URL", matches = ".+")
class LotePostgresIntegrationTest {

    private static final Long TENANT_A = 1L;
    private static final Long TENANT_B = 2L;
    private static final String USUARIO_TEST = "admin@nexomrp.local";

    @Autowired private InventoryService inventoryService;
    @Autowired private CatalogService catalogService;
    @Autowired private ArticuloRepository articuloRepository;
    @Autowired private AlmacenRepository almacenRepository;
    @Autowired private UnidadMedidaRepository unidadMedidaRepository;
    @Autowired private ProveedorRepository proveedorRepository;
    @Autowired private LoteRepository loteRepository;
    @Autowired private StockLoteRepository stockLoteRepository;
    @Autowired private StockRepository stockRepository;
    @Autowired private MovimientoInventarioRepository movimientoRepository;
    @Autowired private RegistroRegularizacionLoteRepository regularizacionRepository;
    @Autowired private JdbcTemplate jdbc;

    private UnidadMedida unidad;
    private Almacen almacenA1;
    private Almacen almacenA2;

    @DynamicPropertySource
    static void postgresTestProperties(DynamicPropertyRegistry registry) {
        String url = System.getenv("NEXOMRP_TEST_POSTGRES_URL");
        if (url == null) {
            url = System.getProperty("NEXOMRP_TEST_POSTGRES_URL");
        }
        if (url != null) {
            String database = url.substring(url.lastIndexOf('/') + 1).split("\\?")[0].toLowerCase();
            if (!database.contains("test")) {
                throw new IllegalStateException(
                        "NEXOMRP_TEST_POSTGRES_URL debe apuntar a una base de datos aislada cuyo nombre incluya 'test'.");
            }
            final String finalUrl = url;
            registry.add("spring.datasource.url", () -> finalUrl);
            registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("NEXOMRP_TEST_POSTGRES_USERNAME", "nexomrp"));
            registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("NEXOMRP_TEST_POSTGRES_PASSWORD", "nexomrp_dev"));
            registry.add("spring.flyway.enabled", () -> true);
            registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        }
    }

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(TENANT_A);
        limpiarDatos();

        unidad = unidadMedidaRepository.findAll().stream()
                .findFirst()
                .orElseGet(() -> unidadMedidaRepository.save(new UnidadMedida("Unidad", "UND")));

        almacenA1 = almacenRepository.save(new Almacen("Almacen Central A1"));
        almacenA2 = almacenRepository.save(new Almacen("Almacen Secundario A2"));
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private void limpiarDatos() {
        movimientoRepository.deleteAll();
        regularizacionRepository.deleteAll();
        stockLoteRepository.deleteAll();
        loteRepository.deleteAll();
        stockRepository.deleteAll();
        articuloRepository.deleteAll();
        almacenRepository.deleteAll();
    }

    private Articulo crearArticulo(String codigo, boolean manejaLotes) {
        Articulo a = new Articulo(
                unidad,
                codigo,
                "Descripcion " + codigo,
                TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO,
                5,
                BigDecimal.valueOf(100)
        );
        a.setManejaLotes(manejaLotes);
        return articuloRepository.save(a);
    }

    private BigDecimal obtenerStockLote(Long idLote, Long idAlmacen) {
        return stockLoteRepository.findByLoteIdAndAlmacenId(idLote, idAlmacen)
                .map(StockLote::getCantidadDisponible)
                .orElse(BigDecimal.ZERO);
    }

    private BigDecimal obtenerStockGeneral(Long idArticulo, Long idAlmacen) {
        BigDecimal val = stockRepository.obtenerDisponible(idArticulo, idAlmacen);
        return val != null ? val : BigDecimal.ZERO;
    }

    // -------------------------------------------------------------------------
    // 1. PROCEDIMIENTO ALMACENADO: ACTIVACIÓN HISTÓRICA UNBATCHED
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Activación histórica UNBATCHED migra saldos existentes con fechas nulas y preserva inventario")
    void activarSeguimientoHistoricoUnbatchedConExito() {
        Articulo art = crearArticulo("ART-HIST-1", false);

        // Registrar entrada ordinaria sin lote en Almacén 1 (50) y Almacén 2 (30)
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(50),
                "Entrada previa", null, "ORDINARIO"
        ), USUARIO_TEST);
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA2.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(30),
                "Entrada previa", null, "ORDINARIO"
        ), USUARIO_TEST);

        // Activar seguimiento por lotes
        inventoryService.activarSeguimientoLotes(art.getId(), USUARIO_TEST);

        // Verificar que el artículo ahora maneja lotes
        Articulo actualizado = articuloRepository.findById(art.getId()).orElseThrow();
        assertThat(actualizado.isManejaLotes()).isTrue();

        // Verificar lote UNBATCHED
        List<Lote> lotes = loteRepository.findAll();
        assertThat(lotes).hasSize(1);
        Lote loteUnbatched = lotes.get(0);
        assertThat(loteUnbatched.getNumeroLote()).isEqualTo("UNBATCHED");
        assertThat(loteUnbatched.getFechaFabricacion()).isNull();
        assertThat(loteUnbatched.getFechaVencimiento()).isNull();
        assertThat(loteUnbatched.getEstado()).isEqualTo(EstadoLote.ACTIVO);
        assertThat(loteUnbatched.getNotas()).contains("sin trazabilidad individual previa");

        // Verificar que stock_lote coincide exactamente con stock en ambos almacenes
        BigDecimal stockLote1 = obtenerStockLote(loteUnbatched.getId(), almacenA1.getId());
        BigDecimal stockLote2 = obtenerStockLote(loteUnbatched.getId(), almacenA2.getId());
        assertThat(stockLote1).isEqualByComparingTo(BigDecimal.valueOf(50));
        assertThat(stockLote2).isEqualByComparingTo(BigDecimal.valueOf(30));

        // Idempotencia: re-ejecutar activación no debe duplicar el lote ni alterar saldos
        inventoryService.activarSeguimientoLotes(art.getId(), "ADMIN");
        assertThat(loteRepository.findAll()).hasSize(1);
    }

    // -------------------------------------------------------------------------
    // 2. DISPARADOR: VALIDACIÓN OBLIGATORIA DE LOTE
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Trigger rechaza movimiento sin lote en artículo con maneja_lotes=true")
    void rechazarMovimientoSinLoteEnArticuloConLotes() {
        Articulo art = crearArticulo("ART-LOTE-OBL", true);

        assertThatThrownBy(() -> inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(10),
                "Prueba sin lote", null, "ORDINARIO"
        ), USUARIO_TEST)).hasMessageContaining("gestiona lotes");
    }

    @Test
    @DisplayName("Trigger rechaza movimiento con lote en artículo con maneja_lotes=false")
    void rechazarMovimientoConLoteEnArticuloSinLotes() {
        Articulo artSinLote = crearArticulo("ART-SIN-LOTE", false);
        Articulo artConLote = crearArticulo("ART-CON-LOTE", true);

        LoteResponse lote = inventoryService.createLote(new CreateLoteRequest(
                artConLote.getId(), "LOTE-X", LocalDate.now(), LocalDate.now().plusMonths(6),
                null, null, "Nota"
        ), "ADMIN");

        assertThatThrownBy(() -> inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                artSinLote.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(10),
                "Intento inválido", lote.id(), "ORDINARIO"
        ), USUARIO_TEST)).hasMessageContaining("no maneja lotes");
    }

    // -------------------------------------------------------------------------
    // 3. ENTRADA Y SALIDA ORDINARIA CON LOTE
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Entrada y salida ordinaria actualizan stock y stock_lote en perfecta sincronía")
    void entradaYSalidaOrdinariaLote() {
        Articulo art = crearArticulo("ART-TEST-FLOT", true);
        LoteResponse lote = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-001", LocalDate.now(), LocalDate.now().plusMonths(12),
                BigDecimal.valueOf(25), null, "Lote materia prima"
        ), "ADMIN");

        // Entrada de 100 unidades
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(100),
                "Entrada inicial lote", lote.id(), "ORDINARIO"
        ), USUARIO_TEST);

        BigDecimal stockGeneral = obtenerStockGeneral(art.getId(), almacenA1.getId());
        BigDecimal stockLote = obtenerStockLote(lote.id(), almacenA1.getId());
        assertThat(stockGeneral).isEqualByComparingTo(BigDecimal.valueOf(100));
        assertThat(stockLote).isEqualByComparingTo(BigDecimal.valueOf(100));

        // Salida de 35 unidades
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.SALIDA, BigDecimal.valueOf(35),
                "Despacho a planta", lote.id(), "ORDINARIO"
        ), USUARIO_TEST);

        stockGeneral = obtenerStockGeneral(art.getId(), almacenA1.getId());
        stockLote = obtenerStockLote(lote.id(), almacenA1.getId());
        assertThat(stockGeneral).isEqualByComparingTo(BigDecimal.valueOf(65));
        assertThat(stockLote).isEqualByComparingTo(BigDecimal.valueOf(65));
    }

    // -------------------------------------------------------------------------
    // 4. DESPACHO MULTILOTE FEFO
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Despacho FEFO distribuye cantidades por fecha de vencimiento y comparte referencia_grupo")
    void salidaFefoMultiLote() {
        Articulo art = crearArticulo("ART-FEFO", true);

        // Lote 1: vence en 1 mes (20 unidades)
        LoteResponse l1 = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-FEFO-1", LocalDate.now(), LocalDate.now().plusMonths(1),
                null, null, null
        ), "ADMIN");
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(20),
                "Carga 1", l1.id(), "ORDINARIO"
        ), USUARIO_TEST);

        // Lote 2: vence en 2 meses (30 unidades)
        LoteResponse l2 = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-FEFO-2", LocalDate.now(), LocalDate.now().plusMonths(2),
                null, null, null
        ), "ADMIN");
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(30),
                "Carga 2", l2.id(), "ORDINARIO"
        ), USUARIO_TEST);

        // Lote 3: vence en 3 meses (50 unidades)
        LoteResponse l3 = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-FEFO-3", LocalDate.now(), LocalDate.now().plusMonths(3),
                null, null, null
        ), "ADMIN");
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(50),
                "Carga 3", l3.id(), "ORDINARIO"
        ), USUARIO_TEST);

        // Solicitar salida FEFO de 45 unidades:
        // Debe tomar: 20 de L1 (se agota), 25 de L2 (quedan 5), 0 de L3 (quedan 50)
        SalidaFefoResponse resp = inventoryService.registrarSalidaFefo(new SalidaFefoRequest(
                art.getId(), almacenA1.getId(), null, BigDecimal.valueOf(45), "Orden de produccion OP-101"
        ), USUARIO_TEST);

        assertThat(resp.cantidadTotalDespachada()).isEqualByComparingTo(BigDecimal.valueOf(45));
        assertThat(resp.referenciaGrupo()).isNotNull();
        assertThat(resp.lotesConsumidos()).hasSize(2);

        assertThat(resp.lotesConsumidos().get(0).idLote()).isEqualTo(l1.id());
        assertThat(resp.lotesConsumidos().get(0).cantidadAsignada()).isEqualByComparingTo(BigDecimal.valueOf(20));

        assertThat(resp.lotesConsumidos().get(1).idLote()).isEqualTo(l2.id());
        assertThat(resp.lotesConsumidos().get(1).cantidadAsignada()).isEqualByComparingTo(BigDecimal.valueOf(25));

        // Comprobar saldos remanentes
        assertThat(obtenerStockLote(l1.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(obtenerStockLote(l2.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(5));
        assertThat(obtenerStockLote(l3.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(50));

        // Lote 1 debe estar AGOTADO automáticamente
        Lote lote1Db = loteRepository.findById(l1.id()).orElseThrow();
        assertThat(lote1Db.getEstado()).isEqualTo(EstadoLote.AGOTADO);

        // Movimientos deben compartir referencia_grupo
        List<MovimientoInventario> movs = movimientoRepository.findAll();
        List<MovimientoInventario> salidasFefo = movs.stream()
                .filter(m -> resp.referenciaGrupo().equals(m.getReferenciaGrupo()))
                .toList();
        assertThat(salidasFefo).hasSize(2);
    }

    // -------------------------------------------------------------------------
    // 5. TRANSICIÓN A AGOTADO Y REACTIVACIÓN AUTOMÁTICA
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Lote pasa a AGOTADO sólo cuando saldo en todos los almacenes es 0; se reactiva con nueva ENTRADA")
    void transicionAutomaticaAgotadoYReactivacion() {
        Articulo art = crearArticulo("ART-MULTI-ALM", true);
        LoteResponse lote = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-MA-1", LocalDate.now(), LocalDate.now().plusMonths(6),
                null, null, null
        ), "ADMIN");

        // Entrada en Almacén 1 (10) y en Almacén 2 (15)
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(10),
                "Entrada A1", lote.id(), "ORDINARIO"
        ), USUARIO_TEST);
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA2.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(15),
                "Entrada A2", lote.id(), "ORDINARIO"
        ), USUARIO_TEST);

        // Salida de los 10 de Almacén 1 -> saldo A1 = 0, pero A2 = 15 -> sigue ACTIVO
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.SALIDA, BigDecimal.valueOf(10),
                "Venta A1", lote.id(), "ORDINARIO"
        ), USUARIO_TEST);
        Lote dbLote = loteRepository.findById(lote.id()).orElseThrow();
        assertThat(dbLote.getEstado()).isEqualTo(EstadoLote.ACTIVO);

        // Salida de los 15 de Almacén 2 -> saldo total consolidado = 0 -> transita a AGOTADO
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA2.getId(), null, TipoMovimiento.SALIDA, BigDecimal.valueOf(15),
                "Venta A2", lote.id(), "ORDINARIO"
        ), USUARIO_TEST);
        dbLote = loteRepository.findById(lote.id()).orElseThrow();
        assertThat(dbLote.getEstado()).isEqualTo(EstadoLote.AGOTADO);

        // Intento de salida adicional sobre lote AGOTADO debe ser explícitamente rechazado
        assertThatThrownBy(() -> inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.SALIDA, BigDecimal.ONE,
                "Intento agotado", lote.id(), "ORDINARIO"
        ), USUARIO_TEST)).hasMessageContaining("AGOTADO");

        // Nueva entrada en el lote AGOTADO debe reactivarlo automáticamente a ACTIVO
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(20),
                "Reaprovisionamiento", lote.id(), "ORDINARIO"
        ), USUARIO_TEST);
        dbLote = loteRepository.findById(lote.id()).orElseThrow();
        assertThat(dbLote.getEstado()).isEqualTo(EstadoLote.ACTIVO);
    }

    // -------------------------------------------------------------------------
    // 6. BLOQUEO DE SALIDAS EN CUARENTENA Y VENCIDO VS BAJA EXCEPCIONAL
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Lotes en CUARENTENA o VENCIDOS bloquean salidas ordinarias pero permiten bajas excepcionales")
    void bloqueoDespachoVencidoYCuarentenaYPermisoBaja() {
        Articulo art = crearArticulo("ART-RESTRIC", true);

        // Lote en CUARENTENA
        LoteResponse loteC = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-CUAR", LocalDate.now(), LocalDate.now().plusMonths(6),
                null, null, null
        ), "ADMIN");
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(50),
                "Carga", loteC.id(), "ORDINARIO"
        ), USUARIO_TEST);
        inventoryService.updateEstadoLote(loteC.id(), new UpdateLoteEstadoRequest(EstadoLote.CUARENTENA, "Muestreo"), "ADMIN");

        // Salida ordinaria rechazada
        assertThatThrownBy(() -> inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.SALIDA, BigDecimal.valueOf(10),
                "Despacho", loteC.id(), "ORDINARIO"
        ), USUARIO_TEST)).hasMessageContaining("CUARENTENA");

        // Baja excepcional por cuarentena autorizada
        MovimientoResponse bajaC = inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.AJUSTE_NEGATIVO, BigDecimal.valueOf(5),
                "Muestra destruida", loteC.id(), "BAJA_CUARENTENA"
        ), USUARIO_TEST);
        assertThat(bajaC.subtipo()).isEqualTo("BAJA_CUARENTENA");

        // Lote VENCIDO
        LoteResponse loteV = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-VENC", LocalDate.now().minusMonths(2), LocalDate.now().minusDays(1),
                null, null, null
        ), "ADMIN");
        // Entrada previa cuando era activo
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(30),
                "Carga previa", loteV.id(), "ORDINARIO"
        ), USUARIO_TEST);
        inventoryService.updateEstadoLote(loteV.id(), new UpdateLoteEstadoRequest(EstadoLote.VENCIDO, "Expiró"), "ADMIN");

        // Salida ordinaria rechazada
        assertThatThrownBy(() -> inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.SALIDA, BigDecimal.valueOf(10),
                "Despacho vencido", loteV.id(), "ORDINARIO"
        ), USUARIO_TEST)).hasMessageContaining("VENCIDO");

        // Baja excepcional por vencimiento autorizada
        MovimientoResponse bajaV = inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.AJUSTE_NEGATIVO, BigDecimal.valueOf(30),
                "Destruccion por vencimiento", loteV.id(), "BAJA_VENCIMIENTO"
        ), USUARIO_TEST);
        assertThat(bajaV.subtipo()).isEqualTo("BAJA_VENCIMIENTO");

        // Intento de reingreso (ENTRADA) a lote vencido es rechazado por el trigger
        assertThatThrownBy(() -> inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(10),
                "Reingreso ilegal", loteV.id(), "ORDINARIO"
        ), USUARIO_TEST)).hasMessageContaining("se encuentra VENCIDO");
    }

    // -------------------------------------------------------------------------
    // 7. REGULARIZACIÓN IDEMPOTENTE EN TRANSACCIÓN ÚNICA
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Regularización transfiere saldo entre lotes con clave idempotente, reintento seguro y rechazo de payload alterado")
    void regularizacionLoteIdempotencia() {
        Articulo art = crearArticulo("ART-REG", true);

        LoteResponse lOrigen = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-ORIGEN", LocalDate.now(), LocalDate.now().plusMonths(6),
                null, null, null
        ), "ADMIN");
        LoteResponse lDestino = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-DESTINO", LocalDate.now(), LocalDate.now().plusMonths(6),
                null, null, null
        ), "ADMIN");

        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(50),
                "Stock inicial", lOrigen.id(), "ORDINARIO"
        ), USUARIO_TEST);

        String claveIdempotencia = UUID.randomUUID().toString();
        RegularizacionRequest req = new RegularizacionRequest(
                art.getId(), almacenA1.getId(),
                lOrigen.id(), lDestino.id(), BigDecimal.valueOf(15), "Ajuste de reclasificacion"
        );

        // 1. Ejecución inicial exitosa
        RegularizacionResponse resp1 = inventoryService.regularizarLote(req, claveIdempotencia, USUARIO_TEST);
        assertThat(resp1.estadoOperacion()).isEqualTo("COMPLETADO");
        assertThat(resp1.cantidad()).isEqualByComparingTo(BigDecimal.valueOf(15));

        // Verificar saldos
        assertThat(obtenerStockLote(lOrigen.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(35));
        assertThat(obtenerStockLote(lDestino.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(15));
        // Stock general del artículo no varía
        assertThat(obtenerStockGeneral(art.getId(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(50));

        // 2. Reintento idéntico con la misma clave debe ser idempotente (devolver el mismo resultado sin duplicar)
        RegularizacionResponse resp2 = inventoryService.regularizarLote(req, claveIdempotencia, USUARIO_TEST);
        assertThat(resp2.referenciaGrupo()).isEqualTo(resp1.referenciaGrupo());
        assertThat(obtenerStockLote(lOrigen.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(35));
        assertThat(obtenerStockLote(lDestino.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(15));

        // 3. Reintento con la misma clave pero diferente payload debe ser rechazado
        RegularizacionRequest reqAlterado = new RegularizacionRequest(
                art.getId(), almacenA1.getId(),
                lOrigen.id(), lDestino.id(), BigDecimal.valueOf(25), "Payload alterado"
        );
        assertThatThrownBy(() -> inventoryService.regularizarLote(reqAlterado, claveIdempotencia, USUARIO_TEST))
                .hasMessageContaining("ya fue utilizada con");

        // 4. Rechazo de origen igual a destino
        RegularizacionRequest reqMismoLote = new RegularizacionRequest(
                art.getId(), almacenA1.getId(),
                lOrigen.id(), lOrigen.id(), BigDecimal.valueOf(5), "Mismo lote"
        );
        assertThatThrownBy(() -> inventoryService.regularizarLote(reqMismoLote, UUID.randomUUID().toString(), USUARIO_TEST))
                .hasMessageContaining("deben ser distintos");
    }

    // -------------------------------------------------------------------------
    // 8. INTEGRIDAD MULTI-TENANT EN POSTGRESQL (FKs COMPUESTAS Y ON DELETE SET NULL)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Integridad multi-tenant compuesta: FK parcial ON DELETE SET NULL en proveedor y aislamiento por tenant")
    void integridadMultiTenantPostgres() {
        // Crear proveedor en Tenant A
        Proveedor provA = new Proveedor("Proveedor Nacional S.A.");
        provA = proveedorRepository.save(provA);

        Articulo artA = crearArticulo("ART-TENANT-A", true);

        LoteResponse lote = inventoryService.createLote(new CreateLoteRequest(
                artA.getId(), "LOTE-PROV-TEST", LocalDate.now(), LocalDate.now().plusMonths(6),
                BigDecimal.valueOf(10), provA.getId(), "Lote de proveedor"
        ), "ADMIN");

        // Eliminar proveedor: PostgreSQL 18 debe ejecutar ON DELETE SET NULL (id_proveedor)
        // dejando id_empresa intacto
        proveedorRepository.delete(provA);
        proveedorRepository.flush();

        Lote loteRecuperado = loteRepository.findById(lote.id()).orElseThrow();
        assertThat(loteRecuperado.getProveedor()).isNull();
        assertThat(loteRecuperado.getIdEmpresa()).isEqualTo(TENANT_A);

        // Aislamiento: Tenant B no puede ver ni modificar lotes del Tenant A
        TenantContext.setTenantId(TENANT_B);
        assertThat(loteRepository.findById(lote.id())).isEmpty();
    }

    // -------------------------------------------------------------------------
    // 9. CONFIGURACIÓN Y ACTIVACIÓN DE LOTES DESDE CATÁLOGO (HU-14)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Catálogo: creación con manejaLotes=true, activación sobre artículo existente y bloqueo de desactivación si hay lotes")
    void configuracionManejaLotesCatalogoIntegracionPostgres() {
        TenantContext.setTenantId(TENANT_A);

        // 1. Crear artículo nuevo con manejaLotes = true
        CatalogDtos.ArticuloResponse nuevoArt = catalogService.createArticulo(new CatalogDtos.CreateArticuloRequest(
                unidad.getId(), "ART-CAT-LOT-1", "Artículo nuevo con lotes",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 5, BigDecimal.valueOf(100), true
        ));
        assertThat(nuevoArt.manejaLotes()).isTrue();

        Articulo artPersistido = articuloRepository.findById(nuevoArt.id()).orElseThrow();
        assertThat(artPersistido.isManejaLotes()).isTrue();

        // 2. Crear artículo sin lotes y luego activarlo con updateArticulo
        CatalogDtos.ArticuloResponse artSinLotes = catalogService.createArticulo(new CatalogDtos.CreateArticuloRequest(
                unidad.getId(), "ART-CAT-HIST-2", "Artículo histórico sin lotes",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 3, BigDecimal.valueOf(50), false
        ));
        assertThat(artSinLotes.manejaLotes()).isFalse();

        // Registrar stock previo ordinario
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                artSinLotes.id(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(40),
                "Stock histórico previo", null, "ORDINARIO"
        ), USUARIO_TEST);

        // Activar seguimiento vía updateArticulo
        CatalogDtos.ArticuloResponse artActivado = catalogService.updateArticulo(artSinLotes.id(), new CatalogDtos.UpdateArticuloRequest(
                unidad.getId(), "ART-CAT-HIST-2", "Artículo histórico con lotes activados",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 3, true, BigDecimal.valueOf(50), true
        ));
        assertThat(artActivado.manejaLotes()).isTrue();

        // Verificar que se creó UNBATCHED y se migró el saldo
        List<Lote> lotes = loteRepository.findByArticuloId(artSinLotes.id());
        assertThat(lotes).hasSize(1);
        assertThat(lotes.get(0).getNumeroLote()).isEqualTo("UNBATCHED");
        BigDecimal saldoLote = obtenerStockLote(lotes.get(0).getId(), almacenA1.getId());
        assertThat(saldoLote).isEqualByComparingTo(BigDecimal.valueOf(40));

        // 3. Intentar desactivar manejaLotes cuando el artículo ya tiene lotes debe fallar
        assertThatThrownBy(() -> catalogService.updateArticulo(artSinLotes.id(), new CatalogDtos.UpdateArticuloRequest(
                unidad.getId(), "ART-CAT-HIST-2", "Intento desactivar lotes",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 3, true, BigDecimal.valueOf(50), false
        ))).hasMessageContaining("No es posible desactivar");
    }

    // -------------------------------------------------------------------------
    // 11. VALIDACIÓN ENTRADA POR LOTE, SALIDA FEFO Y ARTÍCULO SIN TRAZABILIDAD
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Movimientos: Entrada con lote obligatorio para manejaLotes=true, rechazo sin lote, salida FEFO multilote y compatibilidad sin trazabilidad")
    void validacionMovimientosEntradaSalidaFefoIntegracionPostgres() {
        TenantContext.setTenantId(TENANT_A);

        Articulo artConLotes = crearArticulo("ART-MOV-LOTES", true);
        Articulo artSinLotes = crearArticulo("ART-MOV-ESTANDAR", false);

        // 1. Entrada en artículo con lotes SIN especificar idLote debe ser rechazada
        assertThatThrownBy(() -> inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                artConLotes.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(10),
                "Entrada sin lote", null, "ORDINARIO"
        ), USUARIO_TEST))
                .isInstanceOf(bo.edu.uagrm.nexomrp.common.BadRequestException.class)
                .hasMessageContaining("gestiona lotes. idLote es obligatorio");

        // 2. Crear lote existente L001 y registrar Entrada asociando al lote
        LoteResponse l001 = inventoryService.createLote(new CreateLoteRequest(
                artConLotes.getId(), "L001", LocalDate.now(), LocalDate.now().plusMonths(6),
                BigDecimal.valueOf(15), null, "Lote 001 recepcion"
        ), "ADMIN");

        MovimientoResponse movEntrada = inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                artConLotes.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(50),
                "Recepción lote L001", l001.id(), "ORDINARIO"
        ), USUARIO_TEST);

        assertThat(movEntrada).isNotNull();
        assertThat(obtenerStockGeneral(artConLotes.getId(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(50));
        assertThat(obtenerStockLote(l001.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(50));

        // 3. Crear segundo lote L002 con vencimiento posterior y recepcionar
        LoteResponse l002 = inventoryService.createLote(new CreateLoteRequest(
                artConLotes.getId(), "L002", LocalDate.now(), LocalDate.now().plusMonths(12),
                BigDecimal.valueOf(18), null, "Lote 002 recepcion"
        ), "ADMIN");

        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                artConLotes.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(30),
                "Recepción lote L002", l002.id(), "ORDINARIO"
        ), USUARIO_TEST);

        // 4. Salida FEFO distribuida entre varios lotes:
        // Solicitamos 60 unidades. L001 (50 uds, vence en 6m) se agota. L002 (vence en 12m) cubre las 10 restantes.
        SalidaFefoResponse salidaFefo = inventoryService.registrarSalidaFefo(new SalidaFefoRequest(
                artConLotes.getId(), almacenA1.getId(), null, BigDecimal.valueOf(60), "Despacho producción FEFO"
        ), USUARIO_TEST);

        assertThat(salidaFefo.cantidadTotalDespachada()).isEqualByComparingTo(BigDecimal.valueOf(60));
        assertThat(salidaFefo.lotesConsumidos()).hasSize(2);
        assertThat(salidaFefo.lotesConsumidos().get(0).idLote()).isEqualTo(l001.id());
        assertThat(salidaFefo.lotesConsumidos().get(0).cantidadAsignada()).isEqualByComparingTo(BigDecimal.valueOf(50));
        assertThat(salidaFefo.lotesConsumidos().get(1).idLote()).isEqualTo(l002.id());
        assertThat(salidaFefo.lotesConsumidos().get(1).cantidadAsignada()).isEqualByComparingTo(BigDecimal.valueOf(10));

        assertThat(obtenerStockLote(l001.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(obtenerStockLote(l002.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(20));
        assertThat(obtenerStockGeneral(artConLotes.getId(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(20));

        // 5. Artículo SIN trazabilidad:
        // Intento de pasar idLote debe fallar
        assertThatThrownBy(() -> inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                artSinLotes.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(15),
                "Entrada con lote indebido", l001.id(), "ORDINARIO"
        ), USUARIO_TEST))
                .isInstanceOf(bo.edu.uagrm.nexomrp.common.BadRequestException.class)
                .hasMessageContaining("no maneja lotes. idLote debe ser nulo");

        // Entrada normal con idLote=null funciona exactamente como antes
        MovimientoResponse movSinLotes = inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                artSinLotes.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(15),
                "Entrada estándar sin lote", null, "ORDINARIO"
        ), USUARIO_TEST);

        assertThat(movSinLotes).isNotNull();
        assertThat(obtenerStockGeneral(artSinLotes.getId(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(15));

        // 6. listSaldos refleja el campo manejaLotes correctamente
        List<StockResponse> saldos = inventoryService.listSaldos(null, almacenA1.getId());
        StockResponse saldoConLotes = saldos.stream().filter(s -> s.idArticulo().equals(artConLotes.getId())).findFirst().orElseThrow();
        StockResponse saldoSinLotes = saldos.stream().filter(s -> s.idArticulo().equals(artSinLotes.getId())).findFirst().orElseThrow();

        assertThat(saldoConLotes.manejaLotes()).isTrue();
        assertThat(saldoSinLotes.manejaLotes()).isFalse();
    }

    // -------------------------------------------------------------------------
    // 12. VISTA PREVIA FEFO, REGLAS FIFO SIN VENCIMIENTO, EXCLUSIONES Y CONCURRENCIA
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Vista previa FEFO: orden de vencimiento, FIFO sin vencimiento, exclusión de no aptos y no alteración de stock")
    void testPrevisualizacionFefoCompleta() {
        TenantContext.setTenantId(TENANT_A);

        Articulo art = crearArticulo("ART-PREV-FEFO", true);

        // L1: Vence en 1 mes (20 uds)
        LoteResponse l1 = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-P-1", LocalDate.now(), LocalDate.now().plusMonths(1), null, null, null
        ), USUARIO_TEST);
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(20),
                "Entrada L1", l1.id(), "ORDINARIO"
        ), USUARIO_TEST);

        // L2: Vence en 3 meses (30 uds)
        LoteResponse l2 = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-P-2", LocalDate.now(), LocalDate.now().plusMonths(3), null, null, null
        ), USUARIO_TEST);
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(30),
                "Entrada L2", l2.id(), "ORDINARIO"
        ), USUARIO_TEST);

        // L3: Sin vencimiento (25 uds) -> Debe salir por FIFO tras los que tienen vencimiento
        LoteResponse l3 = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-P-3-SINFEC", LocalDate.now(), null, null, null, null
        ), USUARIO_TEST);
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(25),
                "Entrada L3 sin vencimiento", l3.id(), "ORDINARIO"
        ), USUARIO_TEST);

        // L4: Lote en Cuarentena (20 uds) -> Excluido de FEFO
        LoteResponse l4 = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-P-4-CUAR", LocalDate.now(), LocalDate.now().plusMonths(2), null, null, null
        ), USUARIO_TEST);
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(20),
                "Entrada L4 cuarentena", l4.id(), "ORDINARIO"
        ), USUARIO_TEST);
        inventoryService.updateEstadoLote(l4.id(), new UpdateLoteEstadoRequest(EstadoLote.CUARENTENA, "Observado"), USUARIO_TEST);

        // 1. Previsualizar 35 unidades (L1 debe cubrir 20, L2 debe cubrir 15)
        SalidaFefoPreviewResponse preview35 = inventoryService.previsualizarSalidaFefo(
                art.getId(), almacenA1.getId(), BigDecimal.valueOf(35)
        );

        assertThat(preview35.suficiente()).isTrue();
        assertThat(preview35.cantidadSolicitada()).isEqualByComparingTo(BigDecimal.valueOf(35));
        assertThat(preview35.cantidadTotalAsignada()).isEqualByComparingTo(BigDecimal.valueOf(35));
        assertThat(preview35.cantidadDisponibleAlmacen()).isEqualByComparingTo(BigDecimal.valueOf(75)); // 20 + 30 + 25
        assertThat(preview35.asignaciones()).hasSize(2);

        assertThat(preview35.asignaciones().get(0).idLote()).isEqualTo(l1.id());
        assertThat(preview35.asignaciones().get(0).cantidadAExtraer()).isEqualByComparingTo(BigDecimal.valueOf(20));
        assertThat(preview35.asignaciones().get(0).estadoLote()).isEqualTo(EstadoLote.ACTIVO);
        assertThat(preview35.asignaciones().get(0).fechaVencimiento()).isEqualTo(LocalDate.now().plusMonths(1));

        assertThat(preview35.asignaciones().get(1).idLote()).isEqualTo(l2.id());
        assertThat(preview35.asignaciones().get(1).cantidadAExtraer()).isEqualByComparingTo(BigDecimal.valueOf(15));
        assertThat(preview35.asignaciones().get(1).saldoDisponibleLote()).isEqualByComparingTo(BigDecimal.valueOf(30));

        // 2. Comprobar que la vista previa NO alteró los saldos en absoluto
        assertThat(obtenerStockLote(l1.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(20));
        assertThat(obtenerStockLote(l2.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(30));
        assertThat(obtenerStockLote(l3.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(25));
        assertThat(obtenerStockGeneral(art.getId(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(95)); // 75 apto + 20 cuarentena

        // 3. Previsualizar 60 unidades -> Demuestra orden FIFO para lotes sin vencimiento:
        // L1 cubre 20, L2 cubre 30, L3 cubre 10 restantes
        SalidaFefoPreviewResponse preview60 = inventoryService.previsualizarSalidaFefo(
                art.getId(), almacenA1.getId(), BigDecimal.valueOf(60)
        );

        assertThat(preview60.suficiente()).isTrue();
        assertThat(preview60.asignaciones()).hasSize(3);
        assertThat(preview60.asignaciones().get(0).idLote()).isEqualTo(l1.id());
        assertThat(preview60.asignaciones().get(0).cantidadAExtraer()).isEqualByComparingTo(BigDecimal.valueOf(20));
        assertThat(preview60.asignaciones().get(1).idLote()).isEqualTo(l2.id());
        assertThat(preview60.asignaciones().get(1).cantidadAExtraer()).isEqualByComparingTo(BigDecimal.valueOf(30));
        assertThat(preview60.asignaciones().get(2).idLote()).isEqualTo(l3.id());
        assertThat(preview60.asignaciones().get(2).fechaVencimiento()).isNull();
        assertThat(preview60.asignaciones().get(2).cantidadAExtraer()).isEqualByComparingTo(BigDecimal.valueOf(10));

        // 4. Previsualizar 100 unidades -> Disponibilidad insuficiente (solo hay 75 aptas)
        SalidaFefoPreviewResponse preview100 = inventoryService.previsualizarSalidaFefo(
                art.getId(), almacenA1.getId(), BigDecimal.valueOf(100)
        );

        assertThat(preview100.suficiente()).isFalse();
        assertThat(preview100.cantidadSolicitada()).isEqualByComparingTo(BigDecimal.valueOf(100));
        assertThat(preview100.cantidadTotalAsignada()).isEqualByComparingTo(BigDecimal.valueOf(75));
        assertThat(preview100.cantidadDisponibleAlmacen()).isEqualByComparingTo(BigDecimal.valueOf(75));
        assertThat(preview100.asignaciones()).hasSize(3);
    }

    @Test
    @DisplayName("Concurrencia: rechazo atómico si la disponibilidad cambia entre vista previa y confirmación")
    void testConcurrenciaCambioDisponibilidadEntreVistaPreviaYConfirmacion() {
        TenantContext.setTenantId(TENANT_A);

        Articulo art = crearArticulo("ART-CONCURR-FEFO", true);

        // Lote único con 20 unidades
        LoteResponse l1 = inventoryService.createLote(new CreateLoteRequest(
                art.getId(), "LOTE-CONC-1", LocalDate.now(), LocalDate.now().plusMonths(2), null, null, null
        ), USUARIO_TEST);
        inventoryService.registrarMovimiento(new CreateMovimientoRequest(
                art.getId(), almacenA1.getId(), null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(20),
                "Entrada inicial", l1.id(), "ORDINARIO"
        ), USUARIO_TEST);

        // Cliente A obtiene vista previa para 20 unidades -> Suficiente = true
        SalidaFefoPreviewResponse previewA = inventoryService.previsualizarSalidaFefo(
                art.getId(), almacenA1.getId(), BigDecimal.valueOf(20)
        );
        assertThat(previewA.suficiente()).isTrue();

        // En el interín, otra transacción (Cliente B) consume 15 unidades del mismo lote
        SalidaFefoResponse salidaB = inventoryService.registrarSalidaFefo(new SalidaFefoRequest(
                art.getId(), almacenA1.getId(), null, BigDecimal.valueOf(15), "Consumo concurrente cliente B"
        ), USUARIO_TEST);
        assertThat(salidaB.cantidadTotalDespachada()).isEqualByComparingTo(BigDecimal.valueOf(15));
        assertThat(obtenerStockLote(l1.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(5));

        // Cliente A intenta confirmar su solicitud original de 20 unidades confiando en su vista previa.
        // El backend revalida bajo bloqueo pesimista y RECHAZA la confirmación con ConflictException.
        assertThatThrownBy(() -> inventoryService.registrarSalidaFefo(new SalidaFefoRequest(
                art.getId(), almacenA1.getId(), null, BigDecimal.valueOf(20), "Confirmación desfasada cliente A"
        ), USUARIO_TEST))
                .isInstanceOf(bo.edu.uagrm.nexomrp.common.ConflictException.class)
                .hasMessageContaining("Stock apto insuficiente tras revalidar saldos concurrentes");

        // El saldo permanece seguro en 5 unidades (sin movimientos inconsistentes)
        assertThat(obtenerStockLote(l1.id(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(5));
        assertThat(obtenerStockGeneral(art.getId(), almacenA1.getId())).isEqualByComparingTo(BigDecimal.valueOf(5));
    }
}
