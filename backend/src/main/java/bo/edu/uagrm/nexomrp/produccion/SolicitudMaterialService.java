package bo.edu.uagrm.nexomrp.produccion;

import java.math.BigDecimal;
import java.math.RoundingMode;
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

import bo.edu.uagrm.nexomrp.bom.BomDtos;
import bo.edu.uagrm.nexomrp.bom.BomService;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos;
import bo.edu.uagrm.nexomrp.inventory.InventoryService;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventario;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventarioRepository;
import bo.edu.uagrm.nexomrp.inventory.TipoMovimiento;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrp;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrpRepository;
import bo.edu.uagrm.nexomrp.mrp.TipoOrdenMrp;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Service
@Transactional
public class SolicitudMaterialService {

    private static final int MAX_TAMANO_PAGINA = 50;

    private final SolicitudMaterialRepository solicitudRepository;
    private final EntregaMaterialRepository entregaRepository;
    private final ArticuloRepository articuloRepository;
    private final OrdenPlanificadaMrpRepository ordenMrpRepository;
    private final BomService bomService;
    private final AlmacenRepository almacenRepository;
    private final UsuarioRepository usuarioRepository;
    private final MovimientoInventarioRepository movimientoRepository;
    private final InventoryService inventoryService;

    public SolicitudMaterialService(
            SolicitudMaterialRepository solicitudRepository,
            EntregaMaterialRepository entregaRepository,
            ArticuloRepository articuloRepository,
            OrdenPlanificadaMrpRepository ordenMrpRepository,
            BomService bomService,
            AlmacenRepository almacenRepository,
            UsuarioRepository usuarioRepository,
            MovimientoInventarioRepository movimientoRepository,
            InventoryService inventoryService) {
        this.solicitudRepository = solicitudRepository;
        this.entregaRepository = entregaRepository;
        this.articuloRepository = articuloRepository;
        this.ordenMrpRepository = ordenMrpRepository;
        this.bomService = bomService;
        this.almacenRepository = almacenRepository;
        this.usuarioRepository = usuarioRepository;
        this.movimientoRepository = movimientoRepository;
        this.inventoryService = inventoryService;
    }

    public SolicitudMaterialDtos.SolicitudResponse crear(
            SolicitudMaterialDtos.CrearSolicitudRequest request) {
        Long empresaId = empresaActual();
        Articulo fabricar = articuloRepository.findWithUnidadById(request.idArticuloFabricar())
                .filter(Articulo::isActivo)
                .orElseThrow(() -> new NotFoundException(
                        "Artículo activo para fabricar no encontrado con ID: " + request.idArticuloFabricar()));

        OrdenPlanificadaMrp ordenPlanificada = null;
        if (request.idOrdenPlanificada() != null) {
            ordenPlanificada = ordenMrpRepository.findByIdAndEmpresaId(
                            request.idOrdenPlanificada(), empresaId)
                    .orElseThrow(() -> new NotFoundException(
                            "Orden planificada MRP no encontrada con ID: " + request.idOrdenPlanificada()));
            if (ordenPlanificada.getTipoOrden() != TipoOrdenMrp.PRODUCCION
                    || !ordenPlanificada.getArticulo().getId().equals(fabricar.getId())
                    || ordenPlanificada.getCantidad().compareTo(request.cantidadPlanificada()) != 0
                    || ordenPlanificada.getEstado().name().equals("CANCELADA")) {
                throw new BadRequestException(
                        "La orden planificada debe ser de producción, corresponder al artículo y cantidad, y no estar cancelada.");
            }
        }

        Map<Long, BigDecimal> componentes = request.componentes() == null || request.componentes().isEmpty()
                ? calcularDesdeBom(fabricar.getId(), request.cantidadPlanificada())
                : validarComponentes(request.componentes());
        if (componentes.isEmpty()) {
            throw new BadRequestException("La solicitud debe contener al menos un componente requerido.");
        }

        SolicitudMaterial solicitud = new SolicitudMaterial();
        solicitud.setArticuloFabricar(fabricar);
        solicitud.setCantidadPlanificada(request.cantidadPlanificada());
        solicitud.setOrdenPlanificada(ordenPlanificada);

        for (Map.Entry<Long, BigDecimal> componente : componentes.entrySet()) {
            if (componente.getValue().precision() - componente.getValue().scale() > 15
                    || componente.getValue().scale() > 4) {
                throw new BadRequestException("La cantidad de un componente excede la precisión admitida.");
            }
            Articulo articulo = articuloRepository.findWithUnidadById(componente.getKey())
                    .filter(Articulo::isActivo)
                    .orElseThrow(() -> new NotFoundException(
                            "Componente activo no encontrado con ID: " + componente.getKey()));
            if (articulo.getId().equals(fabricar.getId())) {
                throw new BadRequestException("El artículo a fabricar no puede ser también una línea de componente.");
            }
            SolicitudMaterialDetalle detalle = new SolicitudMaterialDetalle();
            detalle.setArticulo(articulo);
            detalle.setCantidadSolicitada(componente.getValue());
            detalle.setCantidadEntregada(BigDecimal.ZERO);
            solicitud.agregarDetalle(detalle);
        }

        return SolicitudMaterialDtos.SolicitudResponse.from(solicitudRepository.saveAndFlush(solicitud));
    }

    @Transactional(readOnly = true)
    public Page<SolicitudMaterialDtos.SolicitudResumenResponse> listar(boolean pendientes, int pagina, int tamano) {
        int paginaSegura = Math.max(0, pagina);
        int tamanoSeguro = Math.max(1, Math.min(tamano, MAX_TAMANO_PAGINA));
        PageRequest pageRequest = PageRequest.of(
                paginaSegura, tamanoSeguro, Sort.by(Sort.Direction.DESC, "creadaEn"));
        Page<SolicitudMaterial> solicitudes = pendientes
                ? solicitudRepository.findByEstadoInOrderByCreadaEnDesc(
                        List.of(EstadoSolicitudMaterial.PENDIENTE, EstadoSolicitudMaterial.PARCIAL), pageRequest)
                : solicitudRepository.findAllByOrderByCreadaEnDesc(pageRequest);
        return solicitudes.map(SolicitudMaterialDtos.SolicitudResumenResponse::from);
    }

    @Transactional(readOnly = true)
    public SolicitudMaterialDtos.SolicitudResponse obtener(Long id) {
        return SolicitudMaterialDtos.SolicitudResponse.from(buscarDetalle(id));
    }

    @Transactional(readOnly = true)
    public List<SolicitudMaterialDtos.EntregaResponse> listarEntregas(Long idSolicitud) {
        buscarDetalle(idSolicitud);
        return entregaRepository.listarHistorial(idSolicitud, empresaActual()).stream()
                .map(SolicitudMaterialDtos.EntregaResponse::from)
                .toList();
    }

    public SolicitudMaterialDtos.EntregaResponse entregar(
            Long idSolicitud,
            SolicitudMaterialDtos.RegistrarEntregaRequest request,
            String userEmail) {
        Long empresaId = empresaActual();
        SolicitudMaterial solicitud = solicitudRepository.buscarParaEntrega(idSolicitud, empresaId)
                .orElseThrow(() -> new NotFoundException(
                        "Solicitud de materiales no encontrada con ID: " + idSolicitud));

        InventoryDtos.AlmacenResponse almacenPermitido = inventoryService.listAlmacenes(userEmail).stream()
                .filter(almacen -> almacen.id().equals(request.idAlmacen()))
                .findFirst()
                .orElseThrow(() -> new AccessDeniedException("El almacén no está asignado al usuario."));

        Map<Long, BigDecimal> cantidades = validarLineasEntrega(request.detalles());
        String clave = request.claveIdempotencia().trim();
        var existente = entregaRepository.buscarPorClave(idSolicitud, clave, empresaId);
        if (existente.isPresent()) {
            if (!coincide(existente.get(), almacenPermitido.id(), cantidades)) {
                throw new ConflictException(
                        "La clave de idempotencia ya se utilizó con datos diferentes.");
            }
            return SolicitudMaterialDtos.EntregaResponse.from(existente.get());
        }

        if (solicitud.getEstado() == EstadoSolicitudMaterial.COMPLETA) {
            throw new ConflictException("La solicitud ya fue completada.");
        }

        Usuario usuario = usuarioRepository.findWithRolesAndAlmacenesByEmailIgnoreCase(userEmail)
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new NotFoundException("Usuario activo no encontrado."));
        Almacen almacen = almacenRepository.findById(almacenPermitido.id())
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado."));

        Map<Long, SolicitudMaterialDetalle> lineas = new HashMap<>();
        solicitud.getDetalles().forEach(detalle -> lineas.put(detalle.getId(), detalle));
        for (Map.Entry<Long, BigDecimal> entrada : cantidades.entrySet()) {
            SolicitudMaterialDetalle detalle = lineas.get(entrada.getKey());
            if (detalle == null) {
                throw new BadRequestException("La línea indicada no pertenece a esta solicitud.");
            }
            BigDecimal pendiente = detalle.getCantidadSolicitada().subtract(detalle.getCantidadEntregada());
            if (entrada.getValue().compareTo(pendiente) > 0) {
                throw new ConflictException(
                        "La cantidad supera lo pendiente para el artículo " + detalle.getArticulo().getCodigo() + ".");
            }
        }

        EntregaMaterial entrega = new EntregaMaterial();
        entrega.setSolicitud(solicitud);
        entrega.setAlmacen(almacen);
        entrega.setUsuario(usuario);
        entrega.setClaveIdempotencia(clave);
        entregaRepository.saveAndFlush(entrega);

        for (Map.Entry<Long, BigDecimal> entrada : cantidades.entrySet()) {
            SolicitudMaterialDetalle detalleSolicitud = lineas.get(entrada.getKey());
            InventoryDtos.MovimientoResponse movimientoResponse = inventoryService.registrarMovimiento(
                    new InventoryDtos.CreateMovimientoRequest(
                            detalleSolicitud.getArticulo().getId(),
                            almacen.getId(),
                            null,
                            TipoMovimiento.SALIDA,
                            entrada.getValue(),
                            "Entrega solicitud producción #" + solicitud.getId()
                                    + " / entrega #" + entrega.getId()),
                    userEmail);
            if (movimientoResponse.id() == null) {
                throw new IllegalStateException("El movimiento de inventario no devolvió identificador.");
            }
            MovimientoInventario movimiento = movimientoRepository.findById(movimientoResponse.id())
                    .orElseThrow(() -> new IllegalStateException(
                            "No se pudo recuperar el movimiento de inventario recién registrado."));

            EntregaMaterialDetalle detalleEntrega = new EntregaMaterialDetalle();
            detalleEntrega.setDetalleSolicitud(detalleSolicitud);
            detalleEntrega.setMovimiento(movimiento);
            detalleEntrega.setCantidad(entrada.getValue());
            entrega.agregarDetalle(detalleEntrega);
            detalleSolicitud.setCantidadEntregada(
                    detalleSolicitud.getCantidadEntregada().add(entrada.getValue()));
        }

        boolean completa = solicitud.getDetalles().stream()
                .allMatch(detalle -> detalle.getCantidadEntregada()
                        .compareTo(detalle.getCantidadSolicitada()) >= 0);
        solicitud.setEstado(completa ? EstadoSolicitudMaterial.COMPLETA : EstadoSolicitudMaterial.PARCIAL);
        entregaRepository.saveAndFlush(entrega);
        solicitudRepository.saveAndFlush(solicitud);
        return SolicitudMaterialDtos.EntregaResponse.from(entrega);
    }

    private Map<Long, BigDecimal> calcularDesdeBom(Long articuloId, BigDecimal cantidadPlanificada) {
        BomDtos.ExplosionNodoResponse explosion = bomService.explosion(articuloId);
        Map<Long, BigDecimal> resultado = new HashMap<>();
        acumularHojas(explosion, cantidadPlanificada, resultado, true);
        if (resultado.isEmpty()) {
            throw new BadRequestException("El artículo no tiene componentes terminales en una BOM activa.");
        }
        return resultado;
    }

    private void acumularHojas(
            BomDtos.ExplosionNodoResponse nodo,
            BigDecimal cantidadPlanificada,
            Map<Long, BigDecimal> cantidades,
            boolean raiz) {
        if (nodo.componentes().isEmpty()) {
            if (!raiz) {
                BigDecimal cantidad = nodo.cantidadRequeridaAcumulada()
                        .multiply(cantidadPlanificada)
                        .setScale(4, RoundingMode.HALF_UP);
                cantidades.merge(nodo.idArticulo(), cantidad, BigDecimal::add);
            }
            return;
        }
        for (BomDtos.ExplosionNodoResponse componente : nodo.componentes()) {
            acumularHojas(componente, cantidadPlanificada, cantidades, false);
        }
    }

    private Map<Long, BigDecimal> validarComponentes(List<SolicitudMaterialDtos.ComponenteRequest> componentes) {
        Map<Long, BigDecimal> resultado = new HashMap<>();
        for (SolicitudMaterialDtos.ComponenteRequest componente : componentes) {
            if (resultado.putIfAbsent(componente.idArticulo(), componente.cantidad()) != null) {
                throw new BadRequestException("No se puede repetir un artículo en las líneas de solicitud.");
            }
        }
        return resultado;
    }

    private Map<Long, BigDecimal> validarLineasEntrega(
            List<SolicitudMaterialDtos.LineaEntregaRequest> detalles) {
        Map<Long, BigDecimal> resultado = new HashMap<>();
        for (SolicitudMaterialDtos.LineaEntregaRequest detalle : detalles) {
            if (resultado.putIfAbsent(detalle.idDetalle(), detalle.cantidad()) != null) {
                throw new BadRequestException("No se puede repetir una línea de solicitud en una entrega.");
            }
        }
        return resultado;
    }

    private boolean coincide(
            EntregaMaterial existente, Long idAlmacen, Map<Long, BigDecimal> cantidades) {
        if (!existente.getAlmacen().getId().equals(idAlmacen)
                || existente.getDetalles().size() != cantidades.size()) {
            return false;
        }
        return existente.getDetalles().stream().allMatch(detalle ->
                cantidades.containsKey(detalle.getDetalleSolicitud().getId())
                        && cantidades.get(detalle.getDetalleSolicitud().getId())
                                .compareTo(detalle.getCantidad()) == 0);
    }

    private SolicitudMaterial buscarDetalle(Long id) {
        return solicitudRepository.buscarDetalle(id, empresaActual())
                .orElseThrow(() -> new NotFoundException("Solicitud de materiales no encontrada con ID: " + id));
    }

    private Long empresaActual() {
        Long empresaId = TenantContext.getTenantId();
        if (empresaId == null) {
            throw new IllegalStateException("La petición no tiene un contexto de tenant activo.");
        }
        return empresaId;
    }
}
