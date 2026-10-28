package bo.edu.uagrm.nexomrp.compras;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventarioRepository;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@SpringBootTest
@ActiveProfiles("test")
class OrdenCompraReceptionIntegrationTest {

    @Autowired private OrdenCompraService service;
    @Autowired private OrdenCompraRepository ordenRepository;
    @Autowired private RecepcionCompraRepository recepcionRepository;
    @Autowired private ArticuloProveedorRepository articuloProveedorRepository;
    @Autowired private ProveedorRepository proveedorRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private AlmacenRepository almacenRepository;
    @Autowired private ArticuloRepository articuloRepository;
    @Autowired private UnidadMedidaRepository unidadRepository;
    @Autowired private StockRepository stockRepository;
    @Autowired private MovimientoInventarioRepository movimientoRepository;

    private String email;
    private Long articuloId;
    private Long articuloNoSuministradoId;
    private Long proveedorId;
    private Long unidadId;
    private Long almacenAsignadoId;
    private Long almacenOtroId;
    private Long idOrden;
    private Long idDetalle;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        email = "recepcion-" + suffix + "@test.local";
        TenantContext.set(1L, false);

        Rol rol = rolRepository.findByNombreIgnoreCase("ALMACENERO")
                .orElseGet(() -> rolRepository.save(new Rol("ALMACENERO")));
        Almacen asignado = almacenRepository.save(new Almacen("Recepción asignado " + suffix));
        Almacen otro = almacenRepository.save(new Almacen("Recepción otro " + suffix));
        almacenAsignadoId = asignado.getId();
        almacenOtroId = otro.getId();

        Usuario usuario = new Usuario("Almacenero", "Recepción", email, "hash");
        usuario.setEmpresaId(1L);
        usuario.setRoles(Set.of(rol));
        usuario.setAlmacenes(Set.of(asignado));
        usuarioRepository.save(usuario);

        UnidadMedida unidad = unidadRepository.save(new UnidadMedida("u-" + suffix, "u"));
        unidadId = unidad.getId();
        Articulo articulo = articuloRepository.save(new Articulo(
                unidad, "REC-" + suffix, "Artículo recepción", TipoArticulo.COMPONENTE,
                OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        articuloId = articulo.getId();

        Proveedor proveedor = new Proveedor("Proveedor recepción " + suffix);
        proveedor.setEmpresaId(1L);
        proveedor = proveedorRepository.save(proveedor);
        proveedorId = proveedor.getId();
        articuloProveedorRepository.save(new ArticuloProveedor(articulo, proveedor, BigDecimal.TEN, 2));

        var orden = service.crear(new OrdenCompraDtos.CrearOrdenRequest(
                "OC-" + suffix,
                proveedor.getId(),
                List.of(new OrdenCompraDtos.LineaOrdenRequest(articuloId, new BigDecimal("10.0000")))));
        idOrden = orden.id();
        idDetalle = orden.detalles().getFirst().id();
    }

    @AfterEach
    void limpiarTenant() {
        TenantContext.set(1L, false);
        if (idOrden != null) {
            recepcionRepository.deleteAll(
                    recepcionRepository.findByOrdenCompraIdOrderByRecibidaEnAsc(idOrden));
            ordenRepository.deleteById(idOrden);
        }
        if (articuloId != null) {
            movimientoRepository.findKardex(
                            articuloId, 0L, Instant.EPOCH, Instant.now().plusSeconds(60))
                    .forEach(movimientoRepository::delete);
            stockRepository.findByArticuloId(articuloId).forEach(stockRepository::delete);
        }
        if (proveedorId != null && articuloId != null) {
            articuloProveedorRepository.findByProveedorIdAndArticuloId(1L, proveedorId, articuloId)
                    .ifPresent(articuloProveedorRepository::delete);
        }
        if (proveedorId != null) {
            proveedorRepository.deleteById(proveedorId);
        }
        if (email != null) {
            usuarioRepository.findByEmailIgnoreCase(email)
                    .ifPresent(usuario -> usuarioRepository.deleteById(usuario.getId()));
        }
        if (articuloNoSuministradoId != null) {
            articuloRepository.deleteById(articuloNoSuministradoId);
        }
        if (articuloId != null) {
            articuloRepository.deleteById(articuloId);
        }
        if (almacenAsignadoId != null) {
            almacenRepository.deleteById(almacenAsignadoId);
        }
        if (almacenOtroId != null) {
            almacenRepository.deleteById(almacenOtroId);
        }
        if (unidadId != null) {
            unidadRepository.deleteById(unidadId);
        }
        TenantContext.clear();
    }

    @Test
    void permiteRecepcionesParcialesYReintentoIdempotenteSinDuplicarStock() {
        var request = recepcion(almacenAsignadoId, "parcial-1", new BigDecimal("4"));
        var primera = service.recibir(idOrden, request, email);
        var reintento = service.recibir(idOrden, request, email);

        assertEquals(primera.id(), reintento.id());
        assertEquals(1, recepcionRepository.findByOrdenCompraIdOrderByRecibidaEnAsc(idOrden).size());
        assertEquals(0, stockRepository.findByArticuloIdAndAlmacenId(articuloId, almacenAsignadoId)
                .orElseThrow().getCantidadDisponible().compareTo(new BigDecimal("4")));
        assertEquals(EstadoOrdenCompra.PARCIAL, service.obtener(idOrden).estado());

        service.recibir(idOrden, recepcion(almacenAsignadoId, "parcial-2", new BigDecimal("6")), email);
        assertEquals(0, stockRepository.findByArticuloIdAndAlmacenId(articuloId, almacenAsignadoId)
                .orElseThrow().getCantidadDisponible().compareTo(new BigDecimal("10")));
        assertEquals(EstadoOrdenCompra.COMPLETADA, service.obtener(idOrden).estado());
        assertEquals(2, service.listarRecepciones(idOrden).size());
    }

    @Test
    void rechazaAlmacenNoAsignadoCantidadExcesivaYClaveConPayloadDiferente() {
        assertThrows(AccessDeniedException.class,
                () -> service.recibir(idOrden, recepcion(almacenOtroId, "no-autorizada", BigDecimal.ONE), email));
        assertThrows(ConflictException.class,
                () -> service.recibir(idOrden, recepcion(almacenAsignadoId, "exceso", new BigDecimal("11")), email));

        var request = recepcion(almacenAsignadoId, "misma-clave", new BigDecimal("2"));
        service.recibir(idOrden, request, email);
        assertThrows(ConflictException.class, () -> service.recibir(
                idOrden, recepcion(almacenAsignadoId, "misma-clave", new BigDecimal("3")), email));
        assertEquals(1, recepcionRepository.findByOrdenCompraIdOrderByRecibidaEnAsc(idOrden).size());
    }

    @Test
    void validaArticuloSuministradoYRevierteRecepcionSiInventarioFalla() {
        Articulo articuloNoSuministrado = articuloRepository.save(new Articulo(
                articuloRepository.findById(articuloId).orElseThrow().getUnidadMedida(),
                "SIN-PROVEEDOR-" + UUID.randomUUID(),
                "Artículo no suministrado",
                TipoArticulo.COMPONENTE,
                OrigenArticulo.COMPRADO,
                1,
                BigDecimal.ZERO));
        articuloNoSuministradoId = articuloNoSuministrado.getId();
        Long proveedorId = ordenRepository.findById(idOrden).orElseThrow().getProveedor().getId();
        assertThrows(BadRequestException.class, () -> service.crear(new OrdenCompraDtos.CrearOrdenRequest(
                "OC-SIN-PROVEEDOR-" + UUID.randomUUID(),
                proveedorId,
                List.of(new OrdenCompraDtos.LineaOrdenRequest(
                        articuloNoSuministrado.getId(), BigDecimal.ONE)))));

        var request = recepcion(almacenAsignadoId, "rollback", BigDecimal.ONE);
        Articulo articulo = articuloRepository.findById(articuloId).orElseThrow();
        articulo.setActivo(false);
        articuloRepository.saveAndFlush(articulo);

        assertThrows(ConflictException.class, () -> service.recibir(idOrden, request, email));
        assertTrue(recepcionRepository.findByOrdenCompraIdOrderByRecibidaEnAsc(idOrden).isEmpty());
        assertEquals(EstadoOrdenCompra.PENDIENTE, service.obtener(idOrden).estado());
        assertTrue(stockRepository.findByArticuloIdAndAlmacenId(articuloId, almacenAsignadoId).isEmpty());
    }

    @Test
    void rechazaOrdenConProveedorDeOtroTenant() {
        TenantContext.set(2L, false);
        Proveedor deOtraEmpresa = new Proveedor("Proveedor tenant distinto " + UUID.randomUUID());
        deOtraEmpresa.setEmpresaId(2L);
        deOtraEmpresa = proveedorRepository.save(deOtraEmpresa);
        TenantContext.set(1L, false);

        Long proveedorIdOtraEmpresa = deOtraEmpresa.getId();
        assertThrows(NotFoundException.class, () -> service.crear(new OrdenCompraDtos.CrearOrdenRequest(
                "OC-TENANT-" + UUID.randomUUID(),
                proveedorIdOtraEmpresa,
                List.of(new OrdenCompraDtos.LineaOrdenRequest(articuloId, BigDecimal.ONE)))));
    }

    private OrdenCompraDtos.RegistrarRecepcionRequest recepcion(
            Long almacenId, String clave, BigDecimal cantidad) {
        return new OrdenCompraDtos.RegistrarRecepcionRequest(
                almacenId,
                clave,
                List.of(new OrdenCompraDtos.LineaRecepcionRequest(idDetalle, cantidad)));
    }
}
