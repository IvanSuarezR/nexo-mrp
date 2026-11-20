package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.compras.Proveedor;
import bo.edu.uagrm.nexomrp.compras.ProveedorRepository;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.notification.NotificacionService;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Service
@Transactional
public class InventoryService {

    private final AlmacenRepository almacenRepository;
    private final UbicacionRepository ubicacionRepository;
    private final StockRepository stockRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;
    private final ArticuloRepository articuloRepository;
    private final UsuarioRepository usuarioRepository;
    private final DataSource dataSource;
    private final NotificacionService notificacionService;
    private final bo.edu.uagrm.nexomrp.saas.service.LimiteService limiteService;
    private final LoteRepository loteRepository;
    private final StockLoteRepository stockLoteRepository;
    private final RegistroRegularizacionLoteRepository registroRegularizacionLoteRepository;
    private final ProveedorRepository proveedorRepository;
    private final JdbcTemplate jdbcTemplate;
    private final JsonMapper jsonMapper;
    private Boolean triggerManaged;

    public InventoryService(
            AlmacenRepository almacenRepository,
            UbicacionRepository ubicacionRepository,
            StockRepository stockRepository,
            MovimientoInventarioRepository movimientoInventarioRepository,
            ArticuloRepository articuloRepository,
            UsuarioRepository usuarioRepository,
            DataSource dataSource,
            NotificacionService notificacionService,
            bo.edu.uagrm.nexomrp.saas.service.LimiteService limiteService,
            LoteRepository loteRepository,
            StockLoteRepository stockLoteRepository,
            RegistroRegularizacionLoteRepository registroRegularizacionLoteRepository,
            ProveedorRepository proveedorRepository,
            JdbcTemplate jdbcTemplate,
            JsonMapper jsonMapper) {
        this.almacenRepository = almacenRepository;
        this.ubicacionRepository = ubicacionRepository;
        this.stockRepository = stockRepository;
        this.movimientoInventarioRepository = movimientoInventarioRepository;
        this.articuloRepository = articuloRepository;
        this.usuarioRepository = usuarioRepository;
        this.dataSource = dataSource;
        this.notificacionService = notificacionService;
        this.limiteService = limiteService;
        this.loteRepository = loteRepository;
        this.stockLoteRepository = stockLoteRepository;
        this.registroRegularizacionLoteRepository = registroRegularizacionLoteRepository;
        this.proveedorRepository = proveedorRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.jsonMapper = jsonMapper;
    }

    private boolean isTriggerManaged() {
        if (triggerManaged == null) {
            try (Connection connection = dataSource.getConnection()) {
                String productName = connection.getMetaData().getDatabaseProductName().toLowerCase();
                triggerManaged = productName.contains("postgresql");
            } catch (SQLException e) {
                throw new IllegalStateException("No se pudo determinar el motor de base de datos", e);
            }
        }
        return triggerManaged;
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Algoritmo SHA-256 no disponible", e);
        }
    }

    // --- Almacenes ---
    @Transactional(readOnly = true)
    public List<InventoryDtos.AlmacenResponse> listAlmacenes() {
        return almacenRepository.findAll().stream()
                .map(a -> InventoryDtos.AlmacenResponse.from(a))
                .toList();
    }

    public InventoryDtos.AlmacenResponse createAlmacen(InventoryDtos.CreateAlmacenRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            limiteService.validarAltaAlmacen(tenantId);
        }
        String nombre = request.nombre().trim();
        if (almacenRepository.existsByNombreIgnoreCase(nombre)) {
            throw new ConflictException("Ya existe un almacén con el nombre: " + nombre);
        }
        Almacen entity = new Almacen(nombre);
        return InventoryDtos.AlmacenResponse.from(almacenRepository.save(entity));
    }

    public InventoryDtos.AlmacenResponse updateAlmacen(Long id, InventoryDtos.UpdateAlmacenRequest request) {
        Almacen entity = almacenRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado con ID: " + id));

        String nombre = request.nombre().trim();
        if (almacenRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw new ConflictException("Ya existe un almacén con el nombre: " + nombre);
        }

        entity.setNombre(nombre);
        if (Boolean.FALSE.equals(request.activo()) && entity.isActivo()) {
            validarAlmacenSinStock(id);
        }
        if (request.activo() != null) {
            entity.setActivo(request.activo());
        }

        return InventoryDtos.AlmacenResponse.from(almacenRepository.save(entity));
    }

    public void disableAlmacen(Long id) {
        Almacen entity = almacenRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado con ID: " + id));
        validarAlmacenSinStock(id);
        entity.setActivo(false);
        almacenRepository.save(entity);
    }

    private void validarAlmacenSinStock(Long id) {
        if (stockRepository.existsByAlmacenIdAndCantidadDisponibleGreaterThan(id, BigDecimal.ZERO)) {
            throw new ConflictException("No se puede desactivar el almacén porque tiene stock disponible.");
        }
    }

    // --- Ubicaciones ---
    @Transactional(readOnly = true)
    public List<InventoryDtos.UbicacionResponse> listUbicaciones(Long almacenId) {
        return ubicacionRepository.findByAlmacenId(almacenId).stream()
                .map(u -> InventoryDtos.UbicacionResponse.from(u))
                .toList();
    }

    public InventoryDtos.UbicacionResponse createUbicacion(Long almacenId, InventoryDtos.CreateUbicacionRequest request) {
        Almacen almacen = almacenRepository.findById(almacenId)
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado con ID: " + almacenId));

        String nombre = request.nombre().trim();
        if (ubicacionRepository.existsByAlmacenIdAndNombreIgnoreCase(almacenId, nombre)) {
            throw new ConflictException("Ya existe una ubicación con el nombre '" + nombre + "' en el almacén especificado.");
        }

        Ubicacion ubicacion = new Ubicacion(almacen, nombre);
        return InventoryDtos.UbicacionResponse.from(ubicacionRepository.save(ubicacion));
    }

    public InventoryDtos.UbicacionResponse updateUbicacion(Long almacenId, Long id, InventoryDtos.UpdateUbicacionRequest request) {
        Ubicacion ubicacion = ubicacionRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Ubicación no encontrada con ID: " + id));

        if (!ubicacion.getAlmacen().getId().equals(almacenId)) {
            throw new NotFoundException("La ubicación no pertenece al almacén con ID: " + almacenId);
        }

        String nombre = request.nombre().trim();
        if (ubicacionRepository.existsByAlmacenIdAndNombreIgnoreCaseAndIdNot(almacenId, nombre, id)) {
            throw new ConflictException("Ya existe otra ubicación con el nombre '" + nombre + "' en este almacén.");
        }

        ubicacion.setNombre(nombre);
        return InventoryDtos.UbicacionResponse.from(ubicacionRepository.save(ubicacion));
    }

    public void deleteUbicacion(Long almacenId, Long id) {
        Ubicacion ubicacion = ubicacionRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Ubicación no encontrada con ID: " + id));
        if (!ubicacion.getAlmacen().getId().equals(almacenId)) {
            throw new NotFoundException("La ubicación no pertenece al almacén especificado.");
        }
        ubicacionRepository.delete(ubicacion);
    }

    // --- Stock y Saldos ---
    @Transactional(readOnly = true)
    public List<InventoryDtos.StockResponse> listSaldos(Long articuloId, Long almacenId) {
        List<Stock> stocks;
        if (articuloId != null && almacenId != null) {
            stocks = stockRepository.findByArticuloIdAndAlmacenId(articuloId, almacenId).stream().toList();
        } else if (articuloId != null) {
            stocks = stockRepository.findByArticuloId(articuloId);
        } else if (almacenId != null) {
            stocks = stockRepository.findByAlmacenId(almacenId);
        } else {
            stocks = stockRepository.findAllWithArticuloAndAlmacen();
        }
        return stocks.stream()
                .filter(stock -> stock.getAlmacen().isActivo())
                .map(s -> InventoryDtos.StockResponse.from(s))
                .toList();
    }

    @Transactional(readOnly = true)
    public BigDecimal disponibleTotal(Long articuloId) {
        BigDecimal total = stockRepository.obtenerDisponibleTotal(articuloId);
        return total != null ? total : BigDecimal.ZERO;
    }

    // --- Movimientos e Invariante de Stock (HU-14) ---
    public InventoryDtos.MovimientoResponse registrarMovimiento(InventoryDtos.CreateMovimientoRequest request, String userEmail) {
        Articulo articulo = articuloRepository.findWithUnidadById(request.idArticulo())
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + request.idArticulo()));

        Almacen almacen = almacenRepository.findById(request.idAlmacen())
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado con ID: " + request.idAlmacen()));

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado con correo: " + userEmail));

        if (!articulo.isActivo()) {
            throw new ConflictException("No se pueden registrar movimientos del artículo desactivado: " + articulo.getCodigo());
        }
        if (!almacen.isActivo()) {
            throw new ConflictException("No se pueden registrar movimientos en el almacén desactivado: " + almacen.getNombre());
        }
        if (!usuario.isActivo()) {
            throw new ConflictException("El usuario no está activo y no puede registrar movimientos.");
        }

        Ubicacion ubicacion = null;
        if (request.idUbicacion() != null) {
            ubicacion = ubicacionRepository.findById(request.idUbicacion())
                    .orElseThrow(() -> new NotFoundException("Ubicación no encontrada con ID: " + request.idUbicacion()));
            if (!ubicacion.getAlmacen().getId().equals(almacen.getId())) {
                throw new ConflictException("La ubicación no corresponde al almacén indicado.");
            }
        }

        BigDecimal cantidad = request.cantidad();
        TipoMovimiento tipo = request.tipo();
        String subtipo = request.subtipo() != null && !request.subtipo().isBlank() ? request.subtipo() : "ORDINARIO";

        // Validación de permisos de baja excepcional
        if ("BAJA_VENCIMIENTO".equals(subtipo) || "BAJA_CUARENTENA".equals(subtipo)) {
            if (tipo != TipoMovimiento.AJUSTE_NEGATIVO) {
                throw new BadRequestException("Las bajas excepcionales deben registrarse con tipo AJUSTE_NEGATIVO.");
            }
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            boolean autorizado = auth != null && auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("PERMISO_INVENTARIO_BAJA") ||
                                   a.getAuthority().equals("PERMISO_INVENTARIO_EDITAR") ||
                                   a.getAuthority().equals("ROLE_ADMIN") ||
                                   a.getAuthority().equals("ADMIN_EMPRESA"));
            if (!autorizado && userEmail != null) {
                Usuario u = usuarioRepository.findForAuthenticationByEmail(userEmail).orElse(null);
                if (u != null) {
                    autorizado = u.getRoles().stream()
                            .flatMap(r -> r.getPermisos().stream())
                            .anyMatch(p -> "INVENTARIO".equals(p.getModulo()) && ("BAJA".equals(p.getAccion()) || "EDITAR".equals(p.getAccion())));
                }
            }
            if (!autorizado) {
                throw new ConflictException("No cuenta con permisos para autorizar bajas excepcionales de inventario.");
            }
        }

        // Validación de lote según configuración del artículo
        Lote lote = null;
        if (articulo.isManejaLotes()) {
            if (request.idLote() == null) {
                throw new BadRequestException("El artículo " + articulo.getCodigo() + " gestiona lotes. idLote es obligatorio.");
            }
            lote = loteRepository.findById(request.idLote())
                    .orElseThrow(() -> new NotFoundException("Lote no encontrado con ID: " + request.idLote()));
            if (lote.getArticulo() == null || !lote.getArticulo().getId().equals(articulo.getId())) {
                throw new BadRequestException("El lote no corresponde al artículo indicado.");
            }
            if (lote.getEstado() == EstadoLote.AGOTADO && (tipo == TipoMovimiento.SALIDA || tipo == TipoMovimiento.AJUSTE_NEGATIVO)) {
                throw new ConflictException("No se permite registrar movimientos de salida o ajuste negativo en el lote " + lote.getId() + " porque se encuentra AGOTADO");
            }
            if (lote.getEstado() == EstadoLote.VENCIDO && (tipo == TipoMovimiento.ENTRADA || tipo == TipoMovimiento.AJUSTE_POSITIVO)) {
                throw new ConflictException("No se permite reingreso de stock al lote " + lote.getId() + " porque se encuentra VENCIDO");
            }
            if (lote.getEstado() == EstadoLote.CUARENTENA && (tipo == TipoMovimiento.SALIDA || (tipo == TipoMovimiento.AJUSTE_NEGATIVO && !"BAJA_CUARENTENA".equals(subtipo)))) {
                throw new ConflictException("El lote " + lote.getId() + " se encuentra en CUARENTENA. Salida no permitida salvo baja autorizada (subtipo BAJA_CUARENTENA).");
            }
            boolean caducado = lote.getEstado() == EstadoLote.VENCIDO ||
                    (lote.getFechaVencimiento() != null && lote.getFechaVencimiento().isBefore(LocalDate.now()));
            if (caducado && (tipo == TipoMovimiento.SALIDA || (tipo == TipoMovimiento.AJUSTE_NEGATIVO && !"BAJA_VENCIMIENTO".equals(subtipo)))) {
                throw new ConflictException("El lote " + lote.getId() + " se encuentra VENCIDO. Despacho no permitido salvo baja autorizada (subtipo BAJA_VENCIMIENTO).");
            }
        } else {
            if (request.idLote() != null) {
                throw new BadRequestException("El artículo " + articulo.getCodigo() + " no maneja lotes. idLote debe ser nulo.");
            }
        }

        if (isTriggerManaged()) {
            // PostgreSQL: el trigger (V43) es la fuente autoritativa transaccional
            if (tipo == TipoMovimiento.SALIDA || tipo == TipoMovimiento.AJUSTE_NEGATIVO) {
                BigDecimal disponible = stockRepository.obtenerDisponible(articulo.getId(), almacen.getId());
                if (disponible == null || disponible.compareTo(cantidad) < 0) {
                    throw new ConflictException("Stock insuficiente para movimiento " + tipo +
                            " (artículo " + articulo.getCodigo() + ", almacén " + almacen.getNombre() +
                            "). Disponible actual: " + (disponible == null ? BigDecimal.ZERO : disponible));
                }
            }

            MovimientoInventario mov = new MovimientoInventario(
                    articulo,
                    almacen,
                    usuario,
                    ubicacion,
                    tipo,
                    cantidad,
                    request.motivo().trim()
            );
            mov.setLote(lote);
            mov.setSubtipo(subtipo);

            MovimientoInventario savedMov = movimientoInventarioRepository.saveAndFlush(mov);
            BigDecimal saldo = stockRepository.obtenerDisponible(articulo.getId(), almacen.getId());
            notificacionService.evaluarStockBajo(savedMov.getId(), articulo);
            return InventoryDtos.MovimientoResponse.from(savedMov, saldo == null ? BigDecimal.ZERO : saldo);
        }

        // Modo H2 (tests unitarios/locales sin trigger de PostgreSQL)
        Stock stock = stockRepository.findByArticuloIdAndAlmacenId(articulo.getId(), almacen.getId())
                .orElseGet(() -> stockRepository.save(new Stock(articulo, almacen)));

        if (tipo == TipoMovimiento.ENTRADA || tipo == TipoMovimiento.AJUSTE_POSITIVO) {
            stock.setCantidadDisponible(stock.getCantidadDisponible().add(cantidad));
            stock = stockRepository.save(stock);
        } else {
            Long empresaId = stock.getIdEmpresa() != null ? stock.getIdEmpresa()
                    : (TenantContext.getTenantId() != null
                            ? TenantContext.getTenantId()
                            : TenantContext.requireTenantId());
            int actualizados = stockRepository.descontarStockDisponible(empresaId, articulo.getId(), almacen.getId(), cantidad);
            if (actualizados == 0) {
                throw new ConflictException("Stock insuficiente para movimiento " + tipo +
                        " (artículo " + articulo.getCodigo() + ", almacén " + almacen.getNombre() +
                        "). Disponible actual: " + stock.getCantidadDisponible());
            }
            stock.setCantidadDisponible(stock.getCantidadDisponible().subtract(cantidad));
            stock = stockRepository.save(stock);
        }

        // Réplica en H2 para stock_lote si aplica
        if (articulo.isManejaLotes() && lote != null) {
            final Lote finalLote = lote;
            StockLote sl = stockLoteRepository.findByLoteIdAndAlmacenId(finalLote.getId(), almacen.getId())
                    .orElseGet(() -> stockLoteRepository.save(new StockLote(finalLote, almacen, BigDecimal.ZERO)));
            if (tipo == TipoMovimiento.ENTRADA || tipo == TipoMovimiento.AJUSTE_POSITIVO) {
                sl.setCantidadDisponible(sl.getCantidadDisponible().add(cantidad));
                stockLoteRepository.save(sl);
                if (finalLote.getEstado() == EstadoLote.AGOTADO) {
                    finalLote.setEstado(EstadoLote.ACTIVO);
                    loteRepository.save(finalLote);
                }
            } else {
                if (sl.getCantidadDisponible().compareTo(cantidad) < 0) {
                    throw new ConflictException("Stock insuficiente en el lote " + finalLote.getNumeroLote() + " en el almacén " + almacen.getNombre());
                }
                sl.setCantidadDisponible(sl.getCantidadDisponible().subtract(cantidad));
                stockLoteRepository.save(sl);
                BigDecimal totalLote = stockLoteRepository.obtenerDisponibleTotalPorLote(finalLote.getId());
                if (totalLote == null || totalLote.compareTo(BigDecimal.ZERO) <= 0) {
                    if (finalLote.getEstado() == EstadoLote.ACTIVO) {
                        finalLote.setEstado(EstadoLote.AGOTADO);
                        loteRepository.save(finalLote);
                    }
                }
            }
        }

        MovimientoInventario mov = new MovimientoInventario(
                articulo,
                almacen,
                usuario,
                ubicacion,
                tipo,
                cantidad,
                request.motivo().trim()
        );
        mov.setLote(lote);
        mov.setSubtipo(subtipo);

        MovimientoInventario savedMov = movimientoInventarioRepository.save(mov);
        notificacionService.evaluarStockBajo(savedMov.getId(), articulo);
        return InventoryDtos.MovimientoResponse.from(savedMov, stock.getCantidadDisponible());
    }

    // --- Vista Previa de Salida FEFO (HU-14) ---
    @Transactional(readOnly = true)
    public InventoryDtos.SalidaFefoPreviewResponse previsualizarSalidaFefo(
            Long articuloId, Long almacenId, BigDecimal cantidad) {
        Long tenantId = TenantContext.requireTenantId();

        if (articuloId == null || almacenId == null || cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Parámetros de consulta FEFO inválidos. Se requiere articuloId, almacenId y cantidad estrictamente positiva.");
        }

        Articulo articulo = articuloRepository.findById(articuloId)
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + articuloId));

        if (articulo.getIdEmpresa() != null && !articulo.getIdEmpresa().equals(tenantId)) {
            throw new NotFoundException("Artículo no encontrado con ID: " + articuloId);
        }

        if (!articulo.isActivo()) {
            throw new ConflictException("Artículo desactivado: " + articulo.getCodigo());
        }
        if (!articulo.isManejaLotes()) {
            throw new BadRequestException("El artículo " + articulo.getCodigo() + " no gestiona lotes.");
        }

        Almacen almacen = almacenRepository.findById(almacenId)
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado con ID: " + almacenId));

        if (almacen.getIdEmpresa() != null && !almacen.getIdEmpresa().equals(tenantId)) {
            throw new NotFoundException("Almacén no encontrado con ID: " + almacenId);
        }

        // 1. Consulta candidatos FEFO en almacén
        List<Long> candidatosIds = stockLoteRepository.findCandidateLotIdsFefo(
                articuloId, almacenId, LocalDate.now()
        );

        if (candidatosIds.isEmpty()) {
            return new InventoryDtos.SalidaFefoPreviewResponse(
                    articuloId, almacenId, cantidad,
                    BigDecimal.ZERO, BigDecimal.ZERO, false,
                    Collections.emptyList()
            );
        }

        List<StockLote> saldos = stockLoteRepository.findByArticuloIdAndAlmacenIdWithLoteAndAlmacen(articuloId, almacenId);
        Map<Long, StockLote> stockLoteMap = saldos.stream()
                .filter(sl -> sl.getLote() != null && sl.getLote().getId() != null)
                .collect(Collectors.toMap(sl -> sl.getLote().getId(), sl -> sl, (a, b) -> a));

        List<Lote> lotes = loteRepository.findAllById(candidatosIds);
        Map<Long, Lote> loteMap = lotes.stream()
                .filter(l -> l != null && l.getId() != null)
                .collect(Collectors.toMap(l -> l.getId(), l -> l, (a, b) -> a));

        // Orden FEFO: fechaVencimiento ASC (nulls last) -> creadoEn ASC -> id ASC
        List<Lote> lotesOrdenadosFefo = candidatosIds.stream()
                .map(id -> loteMap.get(id))
                .filter(l -> l != null && l.getEstado() == EstadoLote.ACTIVO)
                .filter(l -> l.getFechaVencimiento() == null || !l.getFechaVencimiento().isBefore(LocalDate.now()))
                .sorted((l1, l2) -> {
                    if (l1.getFechaVencimiento() != null && l2.getFechaVencimiento() == null) {
                        return -1;
                    }
                    if (l1.getFechaVencimiento() == null && l2.getFechaVencimiento() != null) {
                        return 1;
                    }
                    if (l1.getFechaVencimiento() != null && l2.getFechaVencimiento() != null) {
                        int c = l1.getFechaVencimiento().compareTo(l2.getFechaVencimiento());
                        if (c != 0) {
                            return c;
                        }
                    }
                    if (l1.getCreadoEn() != null && l2.getCreadoEn() != null) {
                        int c = l1.getCreadoEn().compareTo(l2.getCreadoEn());
                        if (c != 0) {
                            return c;
                        }
                    }
                    if (l1.getId() != null && l2.getId() != null) {
                        return l1.getId().compareTo(l2.getId());
                    }
                    return 0;
                })
                .toList();

        BigDecimal cantidadPendiente = cantidad;
        BigDecimal cantidadTotalAsignada = BigDecimal.ZERO;
        BigDecimal totalDisponibleAlmacen = BigDecimal.ZERO;
        List<InventoryDtos.DetalleAsignacionLoteDto> asignaciones = new ArrayList<>();

        for (Lote l : lotesOrdenadosFefo) {
            StockLote sl = stockLoteMap.get(l.getId());
            BigDecimal disponible = sl != null ? sl.getCantidadDisponible() : BigDecimal.ZERO;
            if (disponible.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            totalDisponibleAlmacen = totalDisponibleAlmacen.add(disponible);

            if (cantidadPendiente.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal aConsumir = disponible.min(cantidadPendiente);
                asignaciones.add(new InventoryDtos.DetalleAsignacionLoteDto(
                        l.getId(),
                        l.getNumeroLote(),
                        l.getFechaVencimiento(),
                        l.getEstado(),
                        disponible,
                        aConsumir
                ));
                cantidadTotalAsignada = cantidadTotalAsignada.add(aConsumir);
                cantidadPendiente = cantidadPendiente.subtract(aConsumir);
            }
        }

        boolean suficiente = cantidadPendiente.compareTo(BigDecimal.ZERO) <= 0;

        return new InventoryDtos.SalidaFefoPreviewResponse(
                articuloId,
                almacenId,
                cantidad,
                cantidadTotalAsignada,
                totalDisponibleAlmacen,
                suficiente,
                asignaciones
        );
    }

    // --- Salida FEFO Multi-Lote (HU-14) ---
    public InventoryDtos.SalidaFefoResponse registrarSalidaFefo(InventoryDtos.SalidaFefoRequest request, String userEmail) {
        Long tenantId = TenantContext.requireTenantId();

        if (request.motivo() == null || request.motivo().trim().isBlank()) {
            throw new BadRequestException("El motivo del movimiento es obligatorio.");
        }

        // 1. Nivel 1: Bloqueo en Artículo (FOR SHARE)
        Articulo articulo = articuloRepository.findByIdForShare(request.idArticulo())
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + request.idArticulo()));

        if (articulo.getIdEmpresa() != null && !articulo.getIdEmpresa().equals(tenantId)) {
            throw new NotFoundException("Artículo no encontrado con ID: " + request.idArticulo());
        }

        if (!articulo.isActivo()) {
            throw new ConflictException("Artículo desactivado: " + articulo.getCodigo());
        }
        if (!articulo.isManejaLotes()) {
            throw new BadRequestException("El artículo " + articulo.getCodigo() + " no gestiona lotes.");
        }

        Almacen almacen = almacenRepository.findById(request.idAlmacen())
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado con ID: " + request.idAlmacen()));

        if (almacen.getIdEmpresa() != null && !almacen.getIdEmpresa().equals(tenantId)) {
            throw new NotFoundException("Almacén no encontrado con ID: " + request.idAlmacen());
        }

        // 2. Consulta de candidatos FEFO en el almacén
        List<Long> candidatosIds = stockLoteRepository.findCandidateLotIdsFefo(
                request.idArticulo(), request.idAlmacen(), LocalDate.now()
        );

        if (candidatosIds.isEmpty()) {
            throw new ConflictException("No existen lotes disponibles y aptos para el artículo en el almacén.");
        }

        // 3. Nivel 2: Bloqueo pesimista ordenado de Lotes (id_lote ASC)
        List<Long> idsOrdenados = candidatosIds.stream().sorted().toList();
        List<Lote> lotesBloqueados = loteRepository.findAllByIdInForUpdate(idsOrdenados);

        // 4. Nivel 4: Revalidación de saldos frescos bajo lock
        List<StockLote> saldosFrescos = stockLoteRepository.findAllByAlmacenIdAndLoteIdInForUpdate(
                request.idAlmacen(), idsOrdenados
        );

        Map<Long, BigDecimal> saldoDisponibleMap = saldosFrescos.stream()
                .filter(sl -> sl.getLote() != null && sl.getLote().getId() != null)
                .collect(Collectors.toMap(sl -> sl.getLote().getId(), sl -> sl.getCantidadDisponible() != null ? sl.getCantidadDisponible() : BigDecimal.ZERO));

        // 5. Recalcular distribución FEFO con los saldos frescos
        List<Lote> lotesOrdenadosFefo = lotesBloqueados.stream()
                .filter(l -> l != null && l.getEstado() == EstadoLote.ACTIVO)
                .filter(l -> l.getFechaVencimiento() == null || !l.getFechaVencimiento().isBefore(LocalDate.now()))
                .sorted((l1, l2) -> {
                    if (l1.getFechaVencimiento() != null && l2.getFechaVencimiento() == null) {
                        return -1;
                    }
                    if (l1.getFechaVencimiento() == null && l2.getFechaVencimiento() != null) {
                        return 1;
                    }
                    if (l1.getFechaVencimiento() != null && l2.getFechaVencimiento() != null) {
                        int c = l1.getFechaVencimiento().compareTo(l2.getFechaVencimiento());
                        if (c != 0) {
                            return c;
                        }
                    }
                    if (l1.getCreadoEn() != null && l2.getCreadoEn() != null) {
                        int c = l1.getCreadoEn().compareTo(l2.getCreadoEn());
                        if (c != 0) {
                            return c;
                        }
                    }
                    if (l1.getId() != null && l2.getId() != null) {
                        return l1.getId().compareTo(l2.getId());
                    }
                    return 0;
                })
                .toList();

        BigDecimal cantidadPendiente = request.cantidadTotal();
        List<InventoryDtos.AsignacionLoteDto> asignaciones = new ArrayList<>();

        for (Lote l : lotesOrdenadosFefo) {
            if (cantidadPendiente.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal disponibleFresco = saldoDisponibleMap.getOrDefault(l.getId(), BigDecimal.ZERO);
            if (disponibleFresco.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            BigDecimal aConsumir = disponibleFresco.min(cantidadPendiente);
            asignaciones.add(new InventoryDtos.AsignacionLoteDto(
                    l.getId(), l.getNumeroLote(), l.getFechaVencimiento(), l.getEstado(), aConsumir
            ));
            cantidadPendiente = cantidadPendiente.subtract(aConsumir);
        }

        if (cantidadPendiente.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal totalCubierto = request.cantidadTotal().subtract(cantidadPendiente);
            throw new ConflictException(String.format(
                    "Stock apto insuficiente tras revalidar saldos concurrentes. Solicitado: %s, Disponible real: %s",
                    request.cantidadTotal(), totalCubierto
            ));
        }

        // 6. Registro atómico de los movimientos en una sola transacción
        UUID grupoMovimiento = UUID.randomUUID();
        List<Long> movimientosIds = new ArrayList<>();
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado con correo: " + userEmail));
        Ubicacion ubicacion = request.idUbicacion() != null
                ? ubicacionRepository.findById(request.idUbicacion()).orElse(null)
                : null;

        for (InventoryDtos.AsignacionLoteDto asig : asignaciones) {
            Lote lote = lotesBloqueados.stream()
                    .filter(l -> l.getId() != null && l.getId().equals(asig.idLote()))
                    .findFirst()
                    .orElseThrow(() -> new NotFoundException("Lote asignado no encontrado en los lotes bloqueados: " + asig.idLote()));

            MovimientoInventario mov = new MovimientoInventario(
                    articulo,
                    almacen,
                    usuario,
                    ubicacion,
                    TipoMovimiento.SALIDA,
                    asig.cantidadAsignada(),
                    String.format("%s (FEFO Lote: %s)", request.motivo().trim(), asig.numeroLote())
            );
            mov.setLote(lote);
            mov.setSubtipo("ORDINARIO");
            mov.setReferenciaGrupo(grupoMovimiento);

            MovimientoInventario guardado = movimientoInventarioRepository.save(mov);
            movimientosIds.add(guardado.getId());
        }

        movimientoInventarioRepository.flush();

        return new InventoryDtos.SalidaFefoResponse(
                grupoMovimiento, request.idArticulo(), request.idAlmacen(),
                request.cantidadTotal(), asignaciones, movimientosIds
        );
    }

    // --- Regularización Atómica e Idempotente de Lotes (HU-14) ---
    public InventoryDtos.RegularizacionResponse regularizarLote(
            InventoryDtos.RegularizacionRequest request,
            String idempotencyKey,
            String userEmail) {

        if (request.idLoteOrigen().equals(request.idLoteDestino())) {
            throw new BadRequestException("El lote origen y el lote destino deben ser distintos.");
        }

        Long tenantId = TenantContext.requireTenantId();
        String payloadHash = sha256(request.toString());

        // 1. Inserción atómica de reserva de idempotencia (Single-Transaction)
        String sqlInsert = """
            INSERT INTO registro_regularizacion_lote (
                id_empresa, clave_idempotencia, hash_solicitud, referencia_grupo,
                id_articulo, id_almacen, id_lote_origen, id_lote_destino, cantidad,
                estado_operacion, creado_por, creado_en
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'PROCESANDO', ?, CURRENT_TIMESTAMP)
            ON CONFLICT (id_empresa, clave_idempotencia) DO NOTHING
            RETURNING id_registro
        """;

        List<Long> idsInsertados = jdbcTemplate.query(
            sqlInsert,
            (rs, rowNum) -> rs.getLong("id_registro"),
            tenantId, idempotencyKey, payloadHash, UUID.randomUUID(),
            request.idArticulo(), request.idAlmacen(), request.idLoteOrigen(),
            request.idLoteDestino(), request.cantidad(), userEmail
        );

        if (idsInsertados.isEmpty()) {
            // Clave ya confirmada por transacción previa
            RegistroRegularizacionLote existente = registroRegularizacionLoteRepository.findByClaveIdempotencia(idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException("Error de consistencia en clave idempotente"));

            if (!existente.getHashSolicitud().equals(payloadHash)) {
                throw new BadRequestException("La clave de idempotencia ya fue utilizada con una solicitud distinta.");
            }

            if ("COMPLETADO".equals(existente.getEstadoOperacion())) {
                try {
                    return jsonMapper.readValue(existente.getRespuestaJson(), InventoryDtos.RegularizacionResponse.class);
                } catch (JacksonException e) {
                    throw new IllegalStateException("Error al deserializar respuesta de regularización", e);
                }
            }

            throw new ConflictException("La operación previa con esta clave no pudo ser completada.");
        }

        Long idRegistroIdempotencia = idsInsertados.get(0);

        // Validaciones de negocio de la regularización
        if (request.idLoteOrigen().equals(request.idLoteDestino())) {
            throw new BadRequestException("El lote de origen y destino deben ser distintos.");
        }

        // Nivel 1: Bloqueo en Artículo (FOR SHARE)
        Articulo articulo = articuloRepository.findByIdForShare(request.idArticulo())
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado: " + request.idArticulo()));

        if (!articulo.isManejaLotes()) {
            throw new BadRequestException("El artículo no gestiona lotes.");
        }

        // Nivel 2: Bloqueo pesimista ordenado de Lotes (minId -> maxId ASC)
        Long minId = Math.min(request.idLoteOrigen(), request.idLoteDestino());
        Long maxId = Math.max(request.idLoteOrigen(), request.idLoteDestino());

        Lote lote1 = loteRepository.findByIdForUpdate(minId)
                .orElseThrow(() -> new NotFoundException("Lote no encontrado: " + minId));
        Lote lote2 = loteRepository.findByIdForUpdate(maxId)
                .orElseThrow(() -> new NotFoundException("Lote no encontrado: " + maxId));

        Lote origen = request.idLoteOrigen().equals(lote1.getId()) ? lote1 : lote2;
        Lote destino = request.idLoteDestino().equals(lote1.getId()) ? lote1 : lote2;

        if (origen.getArticulo() == null || destino.getArticulo() == null ||
            !origen.getArticulo().getId().equals(articulo.getId()) ||
            !destino.getArticulo().getId().equals(articulo.getId())) {
            throw new BadRequestException("Ambos lotes deben pertenecer al mismo artículo.");
        }

        Almacen almacen = almacenRepository.findById(request.idAlmacen())
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado: " + request.idAlmacen()));
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado: " + userEmail));

        // Nivel 4: Verificar existencia en origen en ese almacén
        BigDecimal disponibleOrigen = stockLoteRepository.obtenerDisponiblePorLoteYAlmacen(origen.getId(), almacen.getId());
        if (disponibleOrigen == null || disponibleOrigen.compareTo(request.cantidad()) < 0) {
            throw new ConflictException("Saldo insuficiente en el lote origen " + origen.getNumeroLote() +
                    " en el almacén " + almacen.getNombre() + ". Disponible: " + (disponibleOrigen != null ? disponibleOrigen : 0));
        }

        // Ejecutar los dos movimientos vinculados
        UUID grupo = UUID.randomUUID();

        // Movimiento 1: Descargo en origen
        MovimientoInventario movSalida = new MovimientoInventario(
                articulo, almacen, usuario, null,
                TipoMovimiento.AJUSTE_NEGATIVO, request.cantidad(),
                String.format("Regularización: transferencia a lote %s (%s)", destino.getNumeroLote(), request.motivo().trim())
        );
        movSalida.setLote(origen);
        movSalida.setSubtipo("REGULARIZACION");
        movSalida.setReferenciaGrupo(grupo);
        movimientoInventarioRepository.save(movSalida);

        // Movimiento 2: Abono en destino
        MovimientoInventario movEntrada = new MovimientoInventario(
                articulo, almacen, usuario, null,
                TipoMovimiento.AJUSTE_POSITIVO, request.cantidad(),
                String.format("Regularización: recibido desde lote %s (%s)", origen.getNumeroLote(), request.motivo().trim())
        );
        movEntrada.setLote(destino);
        movEntrada.setSubtipo("REGULARIZACION");
        movEntrada.setReferenciaGrupo(grupo);
        movimientoInventarioRepository.save(movEntrada);

        movimientoInventarioRepository.flush();

        // Consolidación en la misma transacción física
        InventoryDtos.RegularizacionResponse response = new InventoryDtos.RegularizacionResponse(
                grupo, request.idArticulo(), request.idAlmacen(),
                origen.getId(), origen.getNumeroLote(),
                destino.getId(), destino.getNumeroLote(),
                request.cantidad(), "COMPLETADO"
        );

        try {
            String respuestaJson = jsonMapper.writeValueAsString(response);
            jdbcTemplate.update("""
                UPDATE registro_regularizacion_lote
                SET estado_operacion = 'COMPLETADO', respuesta_json = ?, referencia_grupo = ?
                WHERE id_registro = ?
            """, respuestaJson, grupo, idRegistroIdempotencia);
        } catch (JacksonException e) {
            throw new IllegalStateException("Error al serializar respuesta de regularización", e);
        }

        return response;
    }

    // --- Activación de Lotes (HU-14) ---
    public Articulo activarSeguimientoLotes(Long articuloId, String userEmail) {
        Long tenantId = TenantContext.requireTenantId();
        Articulo articulo = articuloRepository.findByIdForUpdate(articuloId)
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + articuloId));

        if (articulo.isManejaLotes()) {
            return articulo; // Ya activo (idempotente)
        }

        if (isTriggerManaged()) {
            jdbcTemplate.update("CALL sp_activar_seguimiento_lotes(?, ?, ?)", tenantId, articuloId, userEmail);
            articulo.setManejaLotes(true);
            return articulo;
        }

        // Lógica H2 para tests
        BigDecimal stockTotal = stockRepository.obtenerDisponibleTotal(articuloId);
        if (stockTotal != null && stockTotal.compareTo(BigDecimal.ZERO) > 0) {
            Lote unbatched = new Lote(
                    articulo, "UNBATCHED", null, null,
                    BigDecimal.ZERO, null, "Lote de transicion historica sin trazabilidad individual previa", userEmail
            );
            unbatched = loteRepository.save(unbatched);

            List<Stock> stocks = stockRepository.findByArticuloId(articuloId);
            for (Stock s : stocks) {
                if (s.getCantidadDisponible().compareTo(BigDecimal.ZERO) > 0) {
                    StockLote sl = new StockLote(unbatched, s.getAlmacen(), s.getCantidadDisponible());
                    stockLoteRepository.save(sl);
                }
            }
        }
        articulo.setManejaLotes(true);
        return articuloRepository.save(articulo);
    }

    // --- Catálogo y Gestión de Lotes (HU-14) ---
    public InventoryDtos.LoteResponse createLote(InventoryDtos.CreateLoteRequest request, String userEmail) {
        Articulo articulo = articuloRepository.findById(request.idArticulo())
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + request.idArticulo()));

        if (!articulo.isManejaLotes()) {
            throw new BadRequestException("El artículo " + articulo.getCodigo() + " no tiene habilitado el seguimiento por lotes.");
        }

        String numeroLote = request.numeroLote().trim();
        if (loteRepository.existsByArticuloIdAndNumeroLoteIgnoreCase(articulo.getId(), numeroLote)) {
            throw new ConflictException("Ya existe el lote '" + numeroLote + "' para el artículo " + articulo.getCodigo());
        }

        Proveedor proveedor = null;
        if (request.idProveedor() != null) {
            proveedor = proveedorRepository.findById(request.idProveedor())
                    .orElseThrow(() -> new NotFoundException("Proveedor no encontrado con ID: " + request.idProveedor()));
        }

        if (request.fechaVencimiento() != null && request.fechaFabricacion() != null
                && request.fechaVencimiento().isBefore(request.fechaFabricacion())) {
            throw new BadRequestException("La fecha de vencimiento no puede ser anterior a la de fabricación.");
        }

        Lote lote = new Lote(
                articulo,
                numeroLote,
                request.fechaFabricacion(),
                request.fechaVencimiento(),
                request.costoUnitarioAdquisicion(),
                proveedor,
                request.notas(),
                userEmail
        );

        Lote guardado = loteRepository.save(lote);
        return InventoryDtos.LoteResponse.from(guardado, BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public List<InventoryDtos.LoteResponse> listLotesByArticulo(Long articuloId) {
        return loteRepository.findByArticuloIdOrderByFefo(articuloId).stream()
                .map(l -> {
                    BigDecimal total = stockLoteRepository.obtenerDisponibleTotalPorLote(l.getId());
                    return InventoryDtos.LoteResponse.from(l, total);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryDtos.StockLoteResponse> listStockLotesByArticulo(Long articuloId, Long almacenId) {
        List<StockLote> items;
        if (almacenId != null) {
            items = stockLoteRepository.findByArticuloIdAndAlmacenIdWithLoteAndAlmacen(articuloId, almacenId);
        } else {
            items = stockLoteRepository.findByArticuloIdWithLoteAndAlmacen(articuloId);
        }
        return items.stream()
                .map(sl -> InventoryDtos.StockLoteResponse.from(sl))
                .toList();
    }

    public InventoryDtos.LoteResponse updateEstadoLote(Long idLote, InventoryDtos.UpdateLoteEstadoRequest request, String userEmail) {
        Lote lote = loteRepository.findByIdForUpdate(idLote)
                .orElseThrow(() -> new NotFoundException("Lote no encontrado con ID: " + idLote));

        EstadoLote nuevoEstado = request.nuevoEstado();
        lote.setEstado(nuevoEstado);
        if (request.motivo() != null && !request.motivo().isBlank()) {
            String notaPrevia = lote.getNotas() != null ? lote.getNotas() + " | " : "";
            lote.setNotas(notaPrevia + "[" + nuevoEstado + " por " + userEmail + "]: " + request.motivo().trim());
        }

        Lote guardado = loteRepository.save(lote);
        BigDecimal total = stockLoteRepository.obtenerDisponibleTotalPorLote(guardado.getId());
        return InventoryDtos.LoteResponse.from(guardado, total);
    }

    // --- Kardex de inventario (HU-14) ---
    @Transactional(readOnly = true)
    public List<InventoryDtos.MovimientoResponse> getKardex(Long articuloId, Long almacenId, Instant desde, Instant hasta) {
        if (articuloId == null && almacenId == null) {
            throw new BadRequestException("El kardex requiere al menos un filtro de segmento: articuloId o almacenId.");
        }
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new BadRequestException("El parámetro 'desde' no puede ser posterior a 'hasta'.");
        }

        Long articuloEfectivo = articuloId != null ? articuloId : 0L;
        Long almacenEfectivo = almacenId != null ? almacenId : 0L;
        Instant desdeEfectivo = desde != null ? desde : Instant.EPOCH;
        Instant hastaEfectivo = hasta != null ? hasta : Instant.parse("9999-12-31T23:59:59Z");

        BigDecimal saldoAcumulado = movimientoInventarioRepository.obtenerSaldoApertura(
                articuloEfectivo, almacenEfectivo, desdeEfectivo);
        if (saldoAcumulado == null) {
            saldoAcumulado = BigDecimal.ZERO;
        }

        List<MovimientoInventario> movimientos = movimientoInventarioRepository.findKardex(
                articuloEfectivo, almacenEfectivo, desdeEfectivo, hastaEfectivo);

        List<InventoryDtos.MovimientoResponse> result = new ArrayList<>();
        for (MovimientoInventario m : movimientos) {
            if (m.getTipo() == TipoMovimiento.ENTRADA || m.getTipo() == TipoMovimiento.AJUSTE_POSITIVO) {
                saldoAcumulado = saldoAcumulado.add(m.getCantidad());
            } else {
                saldoAcumulado = saldoAcumulado.subtract(m.getCantidad());
            }
            result.add(InventoryDtos.MovimientoResponse.from(m, saldoAcumulado));
        }

        return result;
    }
}
