package bo.edu.uagrm.nexomrp.compras;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.compras.OrdenCompraDtos.CrearOrdenRequest;
import bo.edu.uagrm.nexomrp.compras.OrdenCompraDtos.OrdenResponse;
import bo.edu.uagrm.nexomrp.compras.OrdenCompraDtos.OrdenResumenResponse;
import bo.edu.uagrm.nexomrp.compras.OrdenCompraDtos.RegistrarRecepcionRequest;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos;
import bo.edu.uagrm.nexomrp.inventory.InventoryService;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.TipoMovimiento;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Service
@Transactional
public class OrdenCompraService {

    private static final int MAX_TAMANO_PAGINA = 50;

    private final OrdenCompraRepository ordenRepository;
    private final RecepcionCompraRepository recepcionRepository;
    private final ProveedorRepository proveedorRepository;
    private final ArticuloProveedorRepository articuloProveedorRepository;
    private final UsuarioRepository usuarioRepository;
    private final AlmacenRepository almacenRepository;
    private final InventoryService inventoryService;

    public OrdenCompraService(
            OrdenCompraRepository ordenRepository,
            RecepcionCompraRepository recepcionRepository,
            ProveedorRepository proveedorRepository,
            ArticuloProveedorRepository articuloProveedorRepository,
            UsuarioRepository usuarioRepository,
            AlmacenRepository almacenRepository,
            InventoryService inventoryService) {
        this.ordenRepository = ordenRepository;
        this.recepcionRepository = recepcionRepository;
        this.proveedorRepository = proveedorRepository;
        this.articuloProveedorRepository = articuloProveedorRepository;
        this.usuarioRepository = usuarioRepository;
        this.almacenRepository = almacenRepository;
        this.inventoryService = inventoryService;
    }

    public OrdenResponse crear(CrearOrdenRequest request) {
        Long empresaId = empresaActual();
        String codigo = request.codigo().trim();
        if (ordenRepository.existsByIdEmpresaAndCodigoIgnoreCase(empresaId, codigo)) {
            throw new ConflictException("Ya existe una orden de compra con el código " + codigo + ".");
        }

        Proveedor proveedor = proveedorRepository.findByEmpresaIdAndId(empresaId, request.idProveedor())
                .filter(Proveedor::isActivo)
                .orElseThrow(() -> new NotFoundException(
                        "Proveedor activo no encontrado con ID: " + request.idProveedor()));

        OrdenCompra orden = new OrdenCompra();
        orden.setCodigo(codigo);
        orden.setProveedor(proveedor);
        Set<Long> articulosIncluidos = new HashSet<>();

        for (var lineaRequest : request.detalles()) {
            if (!articulosIncluidos.add(lineaRequest.idArticulo())) {
                throw new BadRequestException("La orden no puede repetir el mismo artículo.");
            }
            ArticuloProveedor asociacion = articuloProveedorRepository
                    .findByProveedorIdAndArticuloId(empresaId, proveedor.getId(), lineaRequest.idArticulo())
                    .orElseThrow(() -> new BadRequestException(
                            "El artículo " + lineaRequest.idArticulo()
                                    + " no está asociado al proveedor seleccionado."));
            if (!asociacion.getArticulo().isActivo()) {
                throw new ConflictException("No se puede incluir un artículo desactivado en la orden.");
            }
            OrdenCompraDetalle detalle = new OrdenCompraDetalle();
            detalle.setArticulo(asociacion.getArticulo());
            detalle.setCantidadOrdenada(lineaRequest.cantidad());
            detalle.setCantidadRecibida(BigDecimal.ZERO);
            orden.agregarDetalle(detalle);
        }

        return OrdenResponse.from(ordenRepository.saveAndFlush(orden));
    }

    @Transactional(readOnly = true)
    public Page<OrdenResumenResponse> listar(boolean pendientes, int pagina, int tamano) {
        int paginaSegura = Math.max(0, pagina);
        int tamanoSeguro = Math.max(1, Math.min(tamano, MAX_TAMANO_PAGINA));
        PageRequest pageRequest = PageRequest.of(
                paginaSegura, tamanoSeguro, Sort.by(Sort.Direction.DESC, "creadaEn"));
        Page<OrdenCompra> ordenes = pendientes
                ? ordenRepository.findByEstadoInOrderByCreadaEnDesc(
                        List.of(EstadoOrdenCompra.PENDIENTE, EstadoOrdenCompra.PARCIAL), pageRequest)
                : ordenRepository.findAllByOrderByCreadaEnDesc(pageRequest);
        return ordenes.map(OrdenResumenResponse::from);
    }

    @Transactional(readOnly = true)
    public OrdenResponse obtener(Long id) {
        return OrdenResponse.from(buscarOrden(id));
    }

    @Transactional(readOnly = true)
    public List<OrdenCompraDtos.RecepcionResponse> listarRecepciones(Long idOrden) {
        buscarOrden(idOrden);
        return recepcionRepository.findByOrdenCompraIdOrderByRecibidaEnAsc(idOrden).stream()
                .map(OrdenCompraDtos.RecepcionResponse::from)
                .toList();
    }

    public OrdenCompraDtos.RecepcionResponse recibir(
            Long idOrden, RegistrarRecepcionRequest request, String userEmail) {
        OrdenCompra orden = ordenRepository.buscarParaRecepcion(idOrden)
                .orElseThrow(() -> new NotFoundException("Orden de compra no encontrada con ID: " + idOrden));

        Map<Long, BigDecimal> cantidadesSolicitadas = validarLineas(request);
        InventoryDtos.AlmacenResponse almacenPermitido = inventoryService.listAlmacenes(userEmail).stream()
                .filter(almacen -> almacen.id().equals(request.idAlmacen()))
                .findFirst()
                .orElseThrow(() -> new AccessDeniedException(
                        "El almacén no está disponible para este usuario."));
        var recepcionExistente = recepcionRepository.findByOrdenCompraIdAndClaveIdempotencia(
                idOrden, request.claveIdempotencia().trim());
        if (recepcionExistente.isPresent()) {
            RecepcionCompra recepcion = recepcionExistente.get();
            if (!coincide(recepcion, request.idAlmacen(), cantidadesSolicitadas)) {
                throw new ConflictException(
                        "La clave de idempotencia ya se utilizó con datos diferentes.");
            }
            return OrdenCompraDtos.RecepcionResponse.from(recepcion);
        }

        if (orden.getEstado() == EstadoOrdenCompra.COMPLETADA) {
            throw new ConflictException("La orden ya fue recibida por completo.");
        }

        Almacen almacen = almacenRepository.findById(almacenPermitido.id())
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado."));

        Usuario usuario = usuarioRepository.findWithRolesAndAlmacenesByEmailIgnoreCase(userEmail)
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new NotFoundException("Usuario activo no encontrado."));

        Map<Long, OrdenCompraDetalle> lineasOrden = new HashMap<>();
        for (OrdenCompraDetalle detalle : orden.getDetalles()) {
            lineasOrden.put(detalle.getId(), detalle);
        }
        for (Map.Entry<Long, BigDecimal> solicitada : cantidadesSolicitadas.entrySet()) {
            OrdenCompraDetalle detalle = lineasOrden.get(solicitada.getKey());
            if (detalle == null) {
                throw new BadRequestException("La línea indicada no pertenece a esta orden.");
            }
            BigDecimal pendiente = detalle.getCantidadOrdenada().subtract(detalle.getCantidadRecibida());
            if (solicitada.getValue().compareTo(pendiente) > 0) {
                throw new ConflictException("La cantidad recibida supera lo pendiente para "
                        + detalle.getArticulo().getCodigo() + ".");
            }
        }

        RecepcionCompra recepcion = new RecepcionCompra();
        recepcion.setOrdenCompra(orden);
        recepcion.setAlmacen(almacen);
        recepcion.setUsuario(usuario);
        recepcion.setClaveIdempotencia(request.claveIdempotencia().trim());
        recepcionRepository.saveAndFlush(recepcion);

        for (Map.Entry<Long, BigDecimal> solicitada : cantidadesSolicitadas.entrySet()) {
            OrdenCompraDetalle detalle = lineasOrden.get(solicitada.getKey());
            BigDecimal cantidad = solicitada.getValue();
            RecepcionCompraDetalle lineaRecepcion = new RecepcionCompraDetalle();
            lineaRecepcion.setDetalleOrden(detalle);
            lineaRecepcion.setCantidad(cantidad);
            recepcion.agregarDetalle(lineaRecepcion);
            detalle.setCantidadRecibida(detalle.getCantidadRecibida().add(cantidad));

            inventoryService.registrarMovimiento(
                    new InventoryDtos.CreateMovimientoRequest(
                            detalle.getArticulo().getId(),
                            request.idAlmacen(),
                            null,
                            TipoMovimiento.ENTRADA,
                            cantidad,
                            "Recepción OC " + orden.getCodigo() + " #" + recepcion.getId()),
                    userEmail);
        }

        boolean completa = orden.getDetalles().stream()
                .allMatch(detalle -> detalle.getCantidadRecibida()
                        .compareTo(detalle.getCantidadOrdenada()) >= 0);
        orden.setEstado(completa ? EstadoOrdenCompra.COMPLETADA : EstadoOrdenCompra.PARCIAL);
        recepcionRepository.saveAndFlush(recepcion);
        ordenRepository.saveAndFlush(orden);
        return OrdenCompraDtos.RecepcionResponse.from(recepcion);
    }

    private Map<Long, BigDecimal> validarLineas(RegistrarRecepcionRequest request) {
        Map<Long, BigDecimal> cantidades = new HashMap<>();
        for (var linea : request.detalles()) {
            if (cantidades.putIfAbsent(linea.idDetalle(), linea.cantidad()) != null) {
                throw new BadRequestException("La recepción no puede repetir una línea de orden.");
            }
        }
        return cantidades;
    }

    private boolean coincide(
            RecepcionCompra existente, Long idAlmacen, Map<Long, BigDecimal> cantidadesSolicitadas) {
        if (!existente.getAlmacen().getId().equals(idAlmacen)
                || existente.getDetalles().size() != cantidadesSolicitadas.size()) {
            return false;
        }
        return existente.getDetalles().stream().allMatch(detalle ->
                cantidadesSolicitadas.containsKey(detalle.getDetalleOrden().getId())
                        && cantidadesSolicitadas.get(detalle.getDetalleOrden().getId())
                                .compareTo(detalle.getCantidad()) == 0);
    }

    private OrdenCompra buscarOrden(Long id) {
        return ordenRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Orden de compra no encontrada con ID: " + id));
    }

    private Long empresaActual() {
        Long tenantId = TenantContext.getTenantId();
        return tenantId != null ? tenantId : TenantContext.DEFAULT_TENANT_ID;
    }
}
