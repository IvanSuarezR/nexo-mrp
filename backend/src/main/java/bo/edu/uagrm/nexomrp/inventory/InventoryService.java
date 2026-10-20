package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.empresa.Empresa;
import bo.edu.uagrm.nexomrp.empresa.EmpresaRepository;
import bo.edu.uagrm.nexomrp.notification.NotificacionService;
import bo.edu.uagrm.nexomrp.security.TenantContext;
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
    private final EmpresaRepository empresaRepository;
    private final TenantContext tenantContext;
    private final DataSource dataSource;
    private final NotificacionService notificacionService;
    private Boolean triggerManaged;

    public InventoryService(
            AlmacenRepository almacenRepository,
            UbicacionRepository ubicacionRepository,
            StockRepository stockRepository,
            MovimientoInventarioRepository movimientoInventarioRepository,
            ArticuloRepository articuloRepository,
            UsuarioRepository usuarioRepository,
            EmpresaRepository empresaRepository,
            TenantContext tenantContext,
            DataSource dataSource,
            NotificacionService notificacionService) {
        this.almacenRepository = almacenRepository;
        this.ubicacionRepository = ubicacionRepository;
        this.stockRepository = stockRepository;
        this.movimientoInventarioRepository = movimientoInventarioRepository;
        this.articuloRepository = articuloRepository;
        this.usuarioRepository = usuarioRepository;
        this.empresaRepository = empresaRepository;
        this.tenantContext = tenantContext;
        this.dataSource = dataSource;
        this.notificacionService = notificacionService;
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
    public List<InventoryDtos.AlmacenResponse> listAlmacenes() {
        return almacenRepository.findAll().stream()
                .map(InventoryDtos.AlmacenResponse::from)
                .toList();
    }

    public InventoryDtos.AlmacenResponse createAlmacen(InventoryDtos.CreateAlmacenRequest request) {
        tenantContext.requireTenantAccess();
        Long empresaId = tenantContext.getCurrentEmpresaId();
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new NotFoundException("Empresa no encontrada con ID: " + empresaId));

        String nombre = request.nombre().trim();
        if (almacenRepository.existsByEmpresaIdAndNombreIgnoreCase(empresaId, nombre)) {
            throw new ConflictException("Ya existe un almacén con el nombre: " + nombre + " para la empresa actual.");
        }
        Almacen entity = new Almacen(nombre);
        entity.setEmpresa(empresa);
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
                .map(InventoryDtos.UbicacionResponse::from)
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
            // SALIDA o AJUSTE_NEGATIVO: validación de stock disponible atómica
            int actualizados = stockRepository.descontarStockDisponible(articulo.getId(), almacen.getId(), cantidad);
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
