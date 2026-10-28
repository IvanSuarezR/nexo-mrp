package bo.edu.uagrm.nexomrp.produccion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;

import bo.edu.uagrm.nexomrp.bom.Bom;
import bo.edu.uagrm.nexomrp.bom.BomDetalle;
import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventarioRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.inventory.TipoMovimiento;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@SpringBootTest
@ActiveProfiles("test")
class SolicitudMaterialEntregaIntegrationTest {

    @Autowired private SolicitudMaterialService service;
    @Autowired private SolicitudMaterialRepository solicitudRepository;
    @Autowired private ArticuloRepository articuloRepository;
    @Autowired private BomRepository bomRepository;
    @Autowired private AlmacenRepository almacenRepository;
    @Autowired private StockRepository stockRepository;
    @Autowired private MovimientoInventarioRepository movimientoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private UnidadMedidaRepository unidadRepository;

    private String email;
    private Long articuloFabricadoId;
    private Long componenteId;
    private Long almacenAsignadoId;
    private Long almacenNoAsignadoId;
    private Long idSolicitud;
    private Long idDetalleSolicitud;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        email = "almacen-produccion-" + suffix + "@test.local";
        TenantContext.set(1L, false);

        Rol rol = rolRepository.findByNombreIgnoreCase("ALMACENERO")
                .orElseGet(() -> rolRepository.save(new Rol("ALMACENERO")));
        Almacen asignado = almacenRepository.save(new Almacen("Producción asignado " + suffix));
        Almacen noAsignado = almacenRepository.save(new Almacen("Producción otro " + suffix));
        almacenAsignadoId = asignado.getId();
        almacenNoAsignadoId = noAsignado.getId();

        Usuario usuario = new Usuario("Almacenero", "Producción", email, "hash");
        usuario.setEmpresaId(1L);
        usuario.setRoles(Set.of(rol));
        usuario.setAlmacenes(Set.of(asignado));
        usuarioRepository.save(usuario);

        UnidadMedida unidad = unidadRepository.save(new UnidadMedida("u-prod-" + suffix, "u"));
        Articulo producto = articuloRepository.save(new Articulo(
                unidad, "PT-" + suffix, "Producto fabricado", TipoArticulo.PRODUCTO_TERMINADO,
                OrigenArticulo.FABRICADO, 1, BigDecimal.ZERO));
        Articulo componente = articuloRepository.save(new Articulo(
                unidad, "MP-" + suffix, "Componente solicitado", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        articuloFabricadoId = producto.getId();
        componenteId = componente.getId();

        Bom bom = new Bom(producto);
        bom.addComponente(new BomDetalle(bom, componente, new BigDecimal("2"), BigDecimal.ZERO));
        bomRepository.saveAndFlush(bom);

        Stock stock = new Stock(componente, asignado);
        stock.setCantidadDisponible(new BigDecimal("20"));
        stockRepository.saveAndFlush(stock);

        var solicitud = service.crear(new SolicitudMaterialDtos.CrearSolicitudRequest(
                articuloFabricadoId, new BigDecimal("5"), null, null));
        idSolicitud = solicitud.id();
        idDetalleSolicitud = solicitud.detalles().getFirst().id();
    }

    @AfterEach
    void limpiarTenant() {
        TenantContext.clear();
    }

    @Test
    void creaSolicitudDesdeBomYPersisteSnapshotDeCantidades() {
        var detalle = service.obtener(idSolicitud);
        assertEquals(1, detalle.detalles().size());
        assertEquals(0, detalle.detalles().getFirst().cantidadSolicitada()
                .compareTo(new BigDecimal("10.0000")));
        assertEquals(EstadoSolicitudMaterial.PENDIENTE, detalle.estado());
        assertEquals(1, service.listar(true, 0, 20).getTotalElements());

        Bom bomActual = bomRepository.findWithDetallesById(
                bomRepository.findByArticuloId(articuloFabricadoId).getFirst().getId()).orElseThrow();
        bomActual.getComponentes().getFirst().setCantidad(new BigDecimal("9"));
        bomRepository.saveAndFlush(bomActual);
        assertEquals(0, service.obtener(idSolicitud).detalles().getFirst().cantidadSolicitada()
                .compareTo(new BigDecimal("10.0000")));
    }

    @Test
    void entregaParcialYCompletaActualizaEstadoStockHistorialYMovimiento() {
        var primerRequest = entrega(almacenAsignadoId, "parcial-a", new BigDecimal("4"));
        var primera = service.entregar(idSolicitud, primerRequest, email);
        long movimientosTrasPrimera = movimientoRepository.count();
        var reintento = service.entregar(idSolicitud, primerRequest, email);

        assertEquals(primera.id(), reintento.id());
        assertEquals(movimientosTrasPrimera, movimientoRepository.count());
        assertEquals(TipoMovimiento.SALIDA,
                movimientoRepository.findById(primera.detalles().getFirst().idMovimiento()).orElseThrow().getTipo());
        assertEquals(EstadoSolicitudMaterial.PARCIAL, service.obtener(idSolicitud).estado());
        assertEquals(0, stockRepository.findByArticuloIdAndAlmacenId(componenteId, almacenAsignadoId)
                .orElseThrow().getCantidadDisponible().compareTo(new BigDecimal("16")));

        service.entregar(idSolicitud, entrega(almacenAsignadoId, "parcial-b", new BigDecimal("6")), email);
        assertEquals(EstadoSolicitudMaterial.COMPLETA, service.obtener(idSolicitud).estado());
        assertEquals(0, stockRepository.findByArticuloIdAndAlmacenId(componenteId, almacenAsignadoId)
                .orElseThrow().getCantidadDisponible().compareTo(new BigDecimal("10")));
        assertEquals(2, service.listarEntregas(idSolicitud).size());
    }

    @Test
    void rechazaExcesoAlmacenAjenoYAccesoDesdeOtroTenant() {
        assertThrows(ConflictException.class,
                () -> service.entregar(idSolicitud,
                        entrega(almacenAsignadoId, "exceso", new BigDecimal("11")), email));
        assertThrows(AccessDeniedException.class,
                () -> service.entregar(idSolicitud,
                        entrega(almacenNoAsignadoId, "almacen-no-asignado", BigDecimal.ONE), email));

        TenantContext.set(2L, false);
        assertThrows(NotFoundException.class, () -> service.obtener(idSolicitud));
        assertThrows(NotFoundException.class, () -> service.entregar(
                idSolicitud, entrega(almacenAsignadoId, "tenant-ajeno", BigDecimal.ONE), email));
    }

    @Test
    void stockInsuficienteNoDejaEntregaNiMovimientoNiActualizacionParcial() {
        Stock stock = stockRepository.findByArticuloIdAndAlmacenId(componenteId, almacenAsignadoId).orElseThrow();
        stock.setCantidadDisponible(new BigDecimal("3"));
        stockRepository.saveAndFlush(stock);
        long movimientosAntes = movimientoRepository.count();

        assertThrows(ConflictException.class, () -> service.entregar(
                idSolicitud,
                entrega(almacenAsignadoId, "sin-stock", new BigDecimal("4")),
                email));

        assertEquals(0, service.listarEntregas(idSolicitud).size());
        assertEquals(0, service.obtener(idSolicitud).detalles().getFirst().cantidadEntregada().signum());
        assertEquals(movimientosAntes, movimientoRepository.count());
        assertEquals(0, stockRepository.findByArticuloIdAndAlmacenId(componenteId, almacenAsignadoId)
                .orElseThrow().getCantidadDisponible().compareTo(new BigDecimal("3")));
    }

    @Test
    void almaceneroSinAsignacionesNoPuedeRegistrarEntregas() {
        Usuario usuario = usuarioRepository.findWithRolesAndAlmacenesByEmailIgnoreCase(email).orElseThrow();
        usuario.setAlmacenes(Set.of());
        usuarioRepository.saveAndFlush(usuario);
        long movimientosAntes = movimientoRepository.count();

        assertThrows(AccessDeniedException.class, () -> service.entregar(
                idSolicitud,
                entrega(almacenAsignadoId, "sin-asignacion", BigDecimal.ONE),
                email));

        assertEquals(0, service.listarEntregas(idSolicitud).size());
        assertEquals(movimientosAntes, movimientoRepository.count());
    }

    @Test
    void solicitudesConcurrentesNoPuedenSuperarLoPendiente() throws Exception {
        CountDownLatch inicio = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Throwable> primera = executor.submit(() ->
                    entregarConcurrente(inicio, "concurrente-a"));
            Future<Throwable> segunda = executor.submit(() ->
                    entregarConcurrente(inicio, "concurrente-b"));
            inicio.countDown();
            Throwable resultadoA = primera.get();
            Throwable resultadoB = segunda.get();

            assertNotEquals(resultadoA == null, resultadoB == null);
            assertInstanceOf(ConflictException.class, resultadoA == null ? resultadoB : resultadoA);
            assertEquals(EstadoSolicitudMaterial.PARCIAL, service.obtener(idSolicitud).estado());
            assertEquals(1, service.listarEntregas(idSolicitud).size());
            assertEquals(0, service.obtener(idSolicitud).detalles().getFirst().cantidadEntregada()
                    .compareTo(new BigDecimal("7")));
            assertEquals(0, stockRepository.findByArticuloIdAndAlmacenId(componenteId, almacenAsignadoId)
                    .orElseThrow().getCantidadDisponible().compareTo(new BigDecimal("13")));
        }
    }

    @Test
    void creaSolicitudConComponentesExplicitosYRechazaArticuloDeOtroTenant() {
        var solicitudManual = service.crear(new SolicitudMaterialDtos.CrearSolicitudRequest(
                articuloFabricadoId,
                BigDecimal.ONE,
                null,
                List.of(new SolicitudMaterialDtos.ComponenteRequest(componenteId, new BigDecimal("3")))));
        assertEquals(0, solicitudManual.detalles().getFirst().cantidadSolicitada()
                .compareTo(new BigDecimal("3")));

        TenantContext.set(2L, false);
        UnidadMedida unidadOtraEmpresa = unidadRepository.save(new UnidadMedida(
                "u-tenant-" + UUID.randomUUID(), "u"));
        Articulo articuloAjeno = articuloRepository.save(new Articulo(
                unidadOtraEmpresa, "AJENO-" + UUID.randomUUID(), "Componente de otra empresa",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        TenantContext.set(1L, false);

        assertThrows(NotFoundException.class, () -> service.crear(
                new SolicitudMaterialDtos.CrearSolicitudRequest(
                        articuloFabricadoId,
                        BigDecimal.ONE,
                        null,
                        List.of(new SolicitudMaterialDtos.ComponenteRequest(
                                articuloAjeno.getId(), BigDecimal.ONE)))));
    }

    private Throwable entregarConcurrente(CountDownLatch inicio, String clave) {
        try {
            inicio.await();
            TenantContext.set(1L, false);
            service.entregar(idSolicitud, entrega(almacenAsignadoId, clave, new BigDecimal("7")), email);
            return null;
        } catch (Throwable error) {
            return error;
        } finally {
            TenantContext.clear();
        }
    }

    private SolicitudMaterialDtos.RegistrarEntregaRequest entrega(
            Long almacenId, String clave, BigDecimal cantidad) {
        return new SolicitudMaterialDtos.RegistrarEntregaRequest(
                almacenId,
                clave,
                List.of(new SolicitudMaterialDtos.LineaEntregaRequest(idDetalleSolicitud, cantidad)));
    }
}
