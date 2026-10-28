package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.sql.DataSource;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.notification.NotificacionService;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;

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
            bo.edu.uagrm.nexomrp.saas.service.LimiteService limiteService) {
        this.almacenRepository = almacenRepository;
        this.ubicacionRepository = ubicacionRepository;
        this.stockRepository = stockRepository;
        this.movimientoInventarioRepository = movimientoInventarioRepository;
        this.articuloRepository = articuloRepository;
        this.usuarioRepository = usuarioRepository;
        this.dataSource = dataSource;
        this.notificacionService = notificacionService;
        this.limiteService = limiteService;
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

    // --- Almacenes ---
    @Transactional(readOnly = true)
    public List<InventoryDtos.AlmacenResponse> listAlmacenes(String userEmail) {
        Set<Long> almacenesAsignados = obtenerAlmacenesAsignados(userEmail);
        if (almacenesAsignados != null && almacenesAsignados.isEmpty()) {
            return List.of();
        }
        List<Almacen> almacenes = almacenesAsignados == null
                ? almacenRepository.findAll()
                : almacenRepository.findAllByIdIn(almacenesAsignados);
        return almacenes.stream()
                .map(InventoryDtos.AlmacenResponse::from)
                .toList();
    }

    public InventoryDtos.AlmacenResponse createAlmacen(
            InventoryDtos.CreateAlmacenRequest request, String userEmail) {
        if (obtenerAlmacenesAsignados(userEmail) != null) {
            throw new AccessDeniedException("Los usuarios ALMACENERO no pueden crear almacenes.");
        }
        Long tenantId = bo.edu.uagrm.nexomrp.config.tenant.TenantContext.getTenantId();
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

    public InventoryDtos.AlmacenResponse updateAlmacen(
            Long id, InventoryDtos.UpdateAlmacenRequest request, String userEmail) {
        validarAlmacenAsignado(id, obtenerAlmacenesAsignados(userEmail));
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

    public void disableAlmacen(Long id, String userEmail) {
        validarAlmacenAsignado(id, obtenerAlmacenesAsignados(userEmail));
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
    public List<InventoryDtos.UbicacionResponse> listUbicaciones(Long almacenId, String userEmail) {
        validarAlmacenAsignado(almacenId, obtenerAlmacenesAsignados(userEmail));
        return ubicacionRepository.findByAlmacenId(almacenId).stream()
                .map(InventoryDtos.UbicacionResponse::from)
                .toList();
    }

    public InventoryDtos.UbicacionResponse createUbicacion(
            Long almacenId, InventoryDtos.CreateUbicacionRequest request, String userEmail) {
        validarAlmacenAsignado(almacenId, obtenerAlmacenesAsignados(userEmail));
        Almacen almacen = almacenRepository.findById(almacenId)
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado con ID: " + almacenId));

        String nombre = request.nombre().trim();
        if (ubicacionRepository.existsByAlmacenIdAndNombreIgnoreCase(almacenId, nombre)) {
            throw new ConflictException("Ya existe una ubicación con el nombre '" + nombre + "' en el almacén especificado.");
        }

        Ubicacion ubicacion = new Ubicacion(almacen, nombre);
        return InventoryDtos.UbicacionResponse.from(ubicacionRepository.save(ubicacion));
    }

    public InventoryDtos.UbicacionResponse updateUbicacion(
            Long almacenId, Long id, InventoryDtos.UpdateUbicacionRequest request, String userEmail) {
        validarAlmacenAsignado(almacenId, obtenerAlmacenesAsignados(userEmail));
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

    public void deleteUbicacion(Long almacenId, Long id, String userEmail) {
        validarAlmacenAsignado(almacenId, obtenerAlmacenesAsignados(userEmail));
        Ubicacion ubicacion = ubicacionRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Ubicación no encontrada con ID: " + id));
        if (!ubicacion.getAlmacen().getId().equals(almacenId)) {
            throw new NotFoundException("La ubicación no pertenece al almacén especificado.");
        }
        ubicacionRepository.delete(ubicacion);
    }

    // --- Stock y Saldos ---
    @Transactional(readOnly = true)
    public List<InventoryDtos.StockResponse> listSaldos(Long articuloId, Long almacenId, String userEmail) {
        Set<Long> almacenesAsignados = obtenerAlmacenesAsignados(userEmail);
        if (almacenesAsignados != null) {
            if (almacenId != null) {
                validarAlmacenAsignado(almacenId, almacenesAsignados);
            }
            if (almacenesAsignados.isEmpty()) {
                return List.of();
            }
            if (almacenId != null) {
                if (articuloId != null) {
                    return stockRepository.findByArticuloIdAndAlmacenId(articuloId, almacenId)
                            .stream()
                            .filter(stock -> stock.getAlmacen().isActivo())
                            .map(InventoryDtos.StockResponse::from)
                            .toList();
                }
                return stockRepository.findByAlmacenId(almacenId).stream()
                        .filter(stock -> stock.getAlmacen().isActivo())
                        .map(InventoryDtos.StockResponse::from)
                        .toList();
            }
            List<Stock> asignados = articuloId != null
                    ? stockRepository.findByArticuloIdAndAlmacenIdIn(articuloId, almacenesAsignados)
                    : stockRepository.findAllWithArticuloAndAlmacenByAlmacenIdIn(almacenesAsignados);
            return asignados.stream()
                    .filter(stock -> stock.getAlmacen().isActivo())
                    .map(InventoryDtos.StockResponse::from)
                    .toList();
        }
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
                .map(InventoryDtos.StockResponse::from)
                .toList();
    }

    /**
     * Cantidad disponible total de un artículo en almacenes activos.
     *
     * <p>Punto de acceso público para otros dominios que necesitan el stock sin acoplarse al
     * repositorio; lo consume el cálculo de ATP del MPS (HU-18).</p>
     */
    @Transactional(readOnly = true)
    public BigDecimal disponibleTotal(Long articuloId) {
        BigDecimal total = stockRepository.obtenerDisponibleTotal(articuloId);
        return total != null ? total : BigDecimal.ZERO;
    }

    // --- Movimientos e Invariante de Stock (Sp-41, Sp-42, Sp-48) ---
    public InventoryDtos.MovimientoResponse registrarMovimiento(InventoryDtos.CreateMovimientoRequest request, String userEmail) {
        Usuario usuario = usuarioRepository.findWithRolesAndAlmacenesByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado con correo: " + userEmail));
        Set<Long> almacenesAsignados = idsAlmacenesAsignados(usuario);
        validarAlmacenAsignado(request.idAlmacen(), almacenesAsignados);
        Articulo articulo = articuloRepository.findWithUnidadById(request.idArticulo())
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + request.idArticulo()));

        Almacen almacen = almacenRepository.findById(request.idAlmacen())
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado con ID: " + request.idAlmacen()));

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
            validarAlmacenAsignado(ubicacion.getAlmacen().getId(), almacenesAsignados);
            if (!ubicacion.getAlmacen().getId().equals(almacen.getId())) {
                throw new ConflictException("La ubicación no corresponde al almacén indicado.");
            }
        }

        BigDecimal cantidad = request.cantidad();
        TipoMovimiento tipo = request.tipo();

        if (isTriggerManaged()) {
            // PostgreSQL: el trigger (V5) es la única fuente del stock; el servicio solo valida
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

            MovimientoInventario savedMov = movimientoInventarioRepository.saveAndFlush(mov);
            BigDecimal saldo = stockRepository.obtenerDisponible(articulo.getId(), almacen.getId());
            notificacionService.evaluarStockBajo(savedMov.getId(), articulo);
            return InventoryDtos.MovimientoResponse.from(savedMov, saldo == null ? BigDecimal.ZERO : saldo);
        }

        // H2 (local/test, sin trigger): el servicio replica el invariante del trigger V5
        Stock stock = stockRepository.findByArticuloIdAndAlmacenId(articulo.getId(), almacen.getId())
                .orElseGet(() -> stockRepository.save(new Stock(articulo, almacen)));

        if (tipo == TipoMovimiento.ENTRADA || tipo == TipoMovimiento.AJUSTE_POSITIVO) {
            stock.setCantidadDisponible(stock.getCantidadDisponible().add(cantidad));
            stock = stockRepository.save(stock);
        } else {
            Long empresaId = stock.getIdEmpresa() != null ? stock.getIdEmpresa()
                    : (bo.edu.uagrm.nexomrp.config.tenant.TenantContext.getTenantId() != null
                            ? bo.edu.uagrm.nexomrp.config.tenant.TenantContext.getTenantId()
                            : bo.edu.uagrm.nexomrp.config.tenant.TenantContext.DEFAULT_TENANT_ID);
            int actualizados = stockRepository.descontarStockDisponible(empresaId, articulo.getId(), almacen.getId(), cantidad);
            if (actualizados == 0) {
                throw new ConflictException("Stock insuficiente para movimiento " + tipo +
                        " (artículo " + articulo.getCodigo() + ", almacén " + almacen.getNombre() +
                        "). Disponible actual: " + stock.getCantidadDisponible());
            }
            stock.setCantidadDisponible(stock.getCantidadDisponible().subtract(cantidad));
            stock = stockRepository.save(stock);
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

        MovimientoInventario savedMov = movimientoInventarioRepository.save(mov);
        notificacionService.evaluarStockBajo(savedMov.getId(), articulo);
        return InventoryDtos.MovimientoResponse.from(savedMov, stock.getCantidadDisponible());
    }

    // --- Kardex ---
    @Transactional(readOnly = true)
    public List<InventoryDtos.MovimientoResponse> getKardex(
            Long articuloId, Long almacenId, Instant desde, Instant hasta, String userEmail) {
        if (articuloId == null && almacenId == null) {
            throw new BadRequestException("El kardex requiere al menos un filtro de segmento: articuloId o almacenId.");
        }
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new BadRequestException("El parámetro 'desde' no puede ser posterior a 'hasta'.");
        }

        Set<Long> almacenesAsignados = obtenerAlmacenesAsignados(userEmail);
        if (almacenesAsignados != null) {
            if (almacenId != null) {
                validarAlmacenAsignado(almacenId, almacenesAsignados);
            }
            if (almacenesAsignados.isEmpty()) {
                return List.of();
            }
        }

        Long articuloEfectivo = articuloId != null ? articuloId : 0L;
        Long almacenEfectivo = almacenId != null ? almacenId : 0L;
        Instant desdeEfectivo = desde != null ? desde : Instant.EPOCH;
        Instant hastaEfectivo = hasta != null ? hasta : Instant.parse("9999-12-31T23:59:59Z");

        boolean consultarAlmacenesAsignados = almacenesAsignados != null && almacenId == null;
        List<Long> idsAlmacenesKardex = consultarAlmacenesAsignados
                ? List.copyOf(almacenesAsignados)
                : List.of();
        BigDecimal saldoAcumulado = consultarAlmacenesAsignados
                ? movimientoInventarioRepository.obtenerSaldoAperturaPorAlmacenes(
                        articuloId, idsAlmacenesKardex, desdeEfectivo)
                : movimientoInventarioRepository.obtenerSaldoApertura(
                        articuloEfectivo, almacenEfectivo, desdeEfectivo);
        if (saldoAcumulado == null) {
            saldoAcumulado = BigDecimal.ZERO;
        }

        List<MovimientoInventario> movimientos = consultarAlmacenesAsignados
                ? movimientoInventarioRepository.findKardexByAlmacenIds(
                        articuloId, idsAlmacenesKardex, desdeEfectivo, hastaEfectivo)
                : movimientoInventarioRepository.findKardex(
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

    private Set<Long> obtenerAlmacenesAsignados(String userEmail) {
        Usuario usuario = usuarioRepository.findWithRolesAndAlmacenesByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado con correo: " + userEmail));
        return idsAlmacenesAsignados(usuario);
    }

    private Set<Long> idsAlmacenesAsignados(Usuario usuario) {
        boolean esAlmaceneroEnBase = usuario.getRoles().stream()
                .anyMatch(rol -> "ALMACENERO".equalsIgnoreCase(rol.getNombre()));
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean esAlmaceneroEnSesion = authentication != null
                && authentication.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_ALMACENERO".equals(authority.getAuthority())
                                || "ALMACENERO".equals(authority.getAuthority()));
        if (!esAlmaceneroEnBase && !esAlmaceneroEnSesion) {
            return null;
        }
        return usuario.getAlmacenes().stream()
                .map(Almacen::getId)
                .collect(java.util.stream.Collectors.toSet());
    }

    private void validarAlmacenAsignado(Long almacenId, Set<Long> almacenesAsignados) {
        if (almacenesAsignados != null && !almacenesAsignados.contains(almacenId)) {
            throw new AccessDeniedException("El almacén solicitado no está asignado al usuario.");
        }
    }
}
