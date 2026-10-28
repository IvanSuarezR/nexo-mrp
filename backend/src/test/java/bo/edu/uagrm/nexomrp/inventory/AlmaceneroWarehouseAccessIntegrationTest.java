package bo.edu.uagrm.nexomrp.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioDtos;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.security.UsuarioService;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@SpringBootTest
@ActiveProfiles("test")
class AlmaceneroWarehouseAccessIntegrationTest {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private AlmacenRepository almacenRepository;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private UbicacionRepository ubicacionRepository;

    @Autowired
    private ArticuloRepository articuloRepository;

    @Autowired
    private UnidadMedidaRepository unidadMedidaRepository;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private InventoryService inventoryService;

    private String almaceneroEmail;
    private String planificadorEmail;
    private Long usuarioId;
    private Long planificadorId;
    private Long almacenAsignadoId;
    private Long otroAlmacenId;
    private Long almacenOtraEmpresaId;
    private Long ubicacionAsignadaId;
    private Long ubicacionOtroAlmacenId;
    private Long articuloId;
    private Long unidadId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        almaceneroEmail = "almacenero-" + suffix + "@test.local";
        planificadorEmail = "planificador-" + suffix + "@test.local";

        TenantContext.set(1L, false);
        Rol almacenRole = rolRepository.findByNombreIgnoreCase("ALMACENERO")
                .orElseGet(() -> rolRepository.save(new Rol("ALMACENERO")));
        Rol planificadorRole = rolRepository.findByNombreIgnoreCase("PLANIFICADOR")
                .orElseGet(() -> rolRepository.save(new Rol("PLANIFICADOR")));
        Almacen asignado = almacenRepository.save(new Almacen("Asignado-" + suffix));
        Almacen otro = almacenRepository.save(new Almacen("No asignado-" + suffix));

        Usuario almacenero = new Usuario("Almacenero", "Prueba", almaceneroEmail, "hash");
        almacenero.setEmpresaId(1L);
        almacenero.setRoles(Set.of(almacenRole));
        usuarioId = usuarioRepository.save(almacenero).getId();

        Usuario planificador = new Usuario("Planificador", "Prueba", planificadorEmail, "hash");
        planificador.setEmpresaId(1L);
        planificador.setRoles(Set.of(planificadorRole));
        planificadorId = usuarioRepository.save(planificador).getId();

        almacenAsignadoId = asignado.getId();
        otroAlmacenId = otro.getId();
        ubicacionAsignadaId = ubicacionRepository.save(new Ubicacion(asignado, "Ubicación asignada")).getId();
        ubicacionOtroAlmacenId = ubicacionRepository.save(new Ubicacion(otro, "Ubicación externa")).getId();

        UnidadMedida unidad = unidadMedidaRepository.save(new UnidadMedida("Unidad-" + suffix, "u"));
        unidadId = unidad.getId();
        Articulo articulo = articuloRepository.save(new Articulo(
                unidad, "ART-" + suffix, "Artículo de prueba", TipoArticulo.COMPONENTE,
                OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        articuloId = articulo.getId();
        Stock stockAsignado = new Stock(articulo, asignado);
        stockAsignado.setCantidadDisponible(BigDecimal.valueOf(8));
        stockAsignado.setCantidadReservada(BigDecimal.valueOf(2));
        stockRepository.save(stockAsignado);
        Stock stockNoAsignado = new Stock(articulo, otro);
        stockNoAsignado.setCantidadDisponible(BigDecimal.valueOf(5));
        stockRepository.save(stockNoAsignado);

        TenantContext.set(2L, false);
        almacenOtraEmpresaId = almacenRepository.save(new Almacen("Otra empresa-" + suffix)).getId();
        TenantContext.set(1L, false);
    }

    @AfterEach
    void limpiarTenant() {
        TenantContext.set(1L, false);
        if (usuarioId != null) {
            usuarioRepository.deleteById(usuarioId);
        }
        if (planificadorId != null) {
            usuarioRepository.deleteById(planificadorId);
        }
        if (articuloId != null) {
            stockRepository.findByArticuloId(articuloId).forEach(stockRepository::delete);
        }
        if (ubicacionAsignadaId != null) {
            ubicacionRepository.deleteById(ubicacionAsignadaId);
        }
        if (ubicacionOtroAlmacenId != null) {
            ubicacionRepository.deleteById(ubicacionOtroAlmacenId);
        }
        if (almacenAsignadoId != null) {
            almacenRepository.deleteById(almacenAsignadoId);
        }
        if (otroAlmacenId != null) {
            almacenRepository.deleteById(otroAlmacenId);
        }
        TenantContext.set(2L, false);
        if (almacenOtraEmpresaId != null) {
            almacenRepository.deleteById(almacenOtraEmpresaId);
        }
        TenantContext.set(1L, false);
        if (articuloId != null) {
            articuloRepository.deleteById(articuloId);
        }
        if (unidadId != null) {
            unidadMedidaRepository.deleteById(unidadId);
        }
        TenantContext.clear();
    }

    @Test
    void asignaAlmacenesDelTenantYRechazaIdsDeOtraEmpresa() {
        UsuarioDtos.UsuarioResponse actualizado = usuarioService.update(
                usuarioId,
                solicitud(Set.of(almacenAsignadoId)),
                "admin@test.local");

        assertEquals(Set.of(almacenAsignadoId), actualizado.almacenIds());
        UsuarioDtos.UsuarioResponse retirada = usuarioService.update(
                usuarioId,
                solicitud(Set.of()),
                "admin@test.local");
        assertTrue(retirada.almacenIds().isEmpty());
        usuarioService.update(usuarioId, solicitud(Set.of(almacenAsignadoId)), "admin@test.local");
        assertThrows(NotFoundException.class, () -> usuarioService.update(
                usuarioId,
                solicitud(Set.of(almacenOtraEmpresaId)),
                "admin@test.local"));
    }

    @Test
    void limitaLecturasDeAlmacenesSaldosUbicacionesYKardex() {
        usuarioService.update(usuarioId, solicitud(Set.of(almacenAsignadoId)), "admin@test.local");

        assertEquals(Set.of(almacenAsignadoId), inventoryService.listAlmacenes(almaceneroEmail)
                .stream().map(InventoryDtos.AlmacenResponse::id).collect(java.util.stream.Collectors.toSet()));
        assertEquals(ubicacionAsignadaId,
                inventoryService.listUbicaciones(almacenAsignadoId, almaceneroEmail).getFirst().id());
        assertThrows(AccessDeniedException.class,
                () -> inventoryService.listUbicaciones(otroAlmacenId, almaceneroEmail));
        assertThrows(AccessDeniedException.class,
                () -> inventoryService.listSaldos(null, otroAlmacenId, almaceneroEmail));
        assertThrows(AccessDeniedException.class,
                () -> inventoryService.getKardex(null, otroAlmacenId, null, null, almaceneroEmail));
        var saldosAlmacenero = inventoryService.listSaldos(null, null, almaceneroEmail);
        assertEquals(1, saldosAlmacenero.size());
        assertEquals(almacenAsignadoId, saldosAlmacenero.getFirst().idAlmacen());
        assertTrue(inventoryService.getKardex(articuloId, null, null, null, almaceneroEmail).isEmpty());
    }

    @Test
    void rechazaMovimientosEnAlmacenesYUbicacionesNoAutorizados() {
        usuarioService.update(usuarioId, solicitud(Set.of(almacenAsignadoId)), "admin@test.local");
        InventoryDtos.CreateMovimientoRequest haciaOtroAlmacen = movimiento(otroAlmacenId, null);
        assertThrows(AccessDeniedException.class,
                () -> inventoryService.registrarMovimiento(haciaOtroAlmacen, almaceneroEmail));

        InventoryDtos.CreateMovimientoRequest conUbicacionAjena = movimiento(
                almacenAsignadoId, ubicacionOtroAlmacenId);
        assertThrows(AccessDeniedException.class,
                () -> inventoryService.registrarMovimiento(conUbicacionAjena, almaceneroEmail));
    }

    @Test
    void almaceneroSinAsignacionesQuedaSinAccesoYOtrosRolesMantienenElAlcanceDelTenant() {
        assertTrue(inventoryService.listAlmacenes(almaceneroEmail).isEmpty());
        assertThrows(AccessDeniedException.class,
                () -> inventoryService.listSaldos(null, almacenAsignadoId, almaceneroEmail));
        assertThrows(AccessDeniedException.class,
                () -> inventoryService.registrarMovimiento(movimiento(almacenAsignadoId, null), almaceneroEmail));

        Set<Long> almacenesDelTenant = inventoryService.listAlmacenes(planificadorEmail)
                .stream().map(InventoryDtos.AlmacenResponse::id).collect(java.util.stream.Collectors.toSet());
        assertTrue(almacenesDelTenant.contains(almacenAsignadoId));
        assertTrue(almacenesDelTenant.contains(otroAlmacenId));
        assertFalse(almacenesDelTenant.contains(almacenOtraEmpresaId));
        Set<Long> saldosDelTenant = inventoryService.listSaldos(null, null, planificadorEmail)
                .stream().map(InventoryDtos.StockResponse::idAlmacen)
                .collect(java.util.stream.Collectors.toSet());
        assertTrue(saldosDelTenant.contains(almacenAsignadoId));
        assertTrue(saldosDelTenant.contains(otroAlmacenId));
        assertFalse(saldosDelTenant.contains(almacenOtraEmpresaId));
    }

    private UsuarioDtos.UpdateUsuarioRequest solicitud(Set<Long> almacenIds) {
        return new UsuarioDtos.UpdateUsuarioRequest(
                "Almacenero", "Prueba", almaceneroEmail, null, null, null, true, null, almacenIds);
    }

    private InventoryDtos.CreateMovimientoRequest movimiento(Long almacenId, Long ubicacionId) {
        return new InventoryDtos.CreateMovimientoRequest(
                articuloId, almacenId, ubicacionId, TipoMovimiento.ENTRADA, BigDecimal.ONE, "Prueba de autorización");
    }
}
