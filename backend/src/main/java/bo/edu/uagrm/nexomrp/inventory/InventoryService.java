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
    private final LoteStockRepository loteStockRepository;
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
            LoteStockRepository loteStockRepository) {
        this.almacenRepository = almacenRepository;
        this.ubicacionRepository = ubicacionRepository;
        this.stockRepository = stockRepository;
        this.movimientoInventarioRepository = movimientoInventarioRepository;
        this.articuloRepository = articuloRepository;
        this.usuarioRepository = usuarioRepository;
        this.dataSource = dataSource;
        this.notificacionService = notificacionService;
        this.limiteService = limiteService;
        this.loteStockRepository = loteStockRepository;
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
        return registrar(request.idArticulo(), request.idAlmacen(), request.idUbicacion(), request.tipo(),
                request.cantidad(), request.motivo(), userEmail, OrigenMovimiento.MANUAL, null, request.lote(),
                request.fechaVencimiento());
    }

    /**
     * Movimiento originado por otro dominio (Sprint 3): recepción de compras, producción o inventario físico. Sigue
     * las mismas reglas que uno manual (stock nunca negativo, artículo y almacén activos) y deja en el Kárdex el
     * origen y el código del documento. Corre dentro de la transacción de quien lo llama: si algo falla, no queda
     * nada a medias.
     */
    public InventoryDtos.MovimientoResponse registrarMovimientoInterno(MovimientoInterno movimiento) {
        return registrar(movimiento.articuloId(), movimiento.almacenId(), null, movimiento.tipo(),
                movimiento.cantidad(), movimiento.motivo(), movimiento.emailUsuario(), movimiento.origen(),
                movimiento.referencia(), movimiento.lote(), movimiento.fechaVencimiento());
    }

    /**
     * Lo que otro dominio necesita para mover stock con su documento de origen. Sin lote, una entrada de un artículo
     * con lotes usa la referencia del documento como lote, y una salida toma el lote que vence primero (HU-14).
     */
    public record MovimientoInterno(Long articuloId, Long almacenId, TipoMovimiento tipo, BigDecimal cantidad,
            String motivo, String emailUsuario, OrigenMovimiento origen, String referencia, String lote,
            java.time.LocalDate fechaVencimiento) {

        public MovimientoInterno(Long articuloId, Long almacenId, TipoMovimiento tipo, BigDecimal cantidad,
                String motivo, String emailUsuario, OrigenMovimiento origen, String referencia) {
            this(articuloId, almacenId, tipo, cantidad, motivo, emailUsuario, origen, referencia, null, null);
        }
    }

    /**
     * HU-35 y HU-36: consumo (salidas) por artículo y semana (lunes), desde una fecha. Las semanas sin salidas no
     * aparecen: quien lo usa completa con cero.
     */
    @Transactional(readOnly = true)
    public java.util.Map<Long, java.util.Map<java.time.LocalDate, BigDecimal>> salidasSemanales(java.time.LocalDate desde) {
        java.util.Map<Long, java.util.Map<java.time.LocalDate, BigDecimal>> resultado = new java.util.HashMap<>();
        for (Object[] fila : movimientoInventarioRepository.salidasDesde(desde.atStartOfDay(ZONA_NEGOCIO).toInstant())) {
            java.time.LocalDate lunes = ((Instant) fila[1]).atZone(ZONA_NEGOCIO).toLocalDate()
                    .with(java.time.DayOfWeek.MONDAY);
            resultado.computeIfAbsent((Long) fila[0], k -> new java.util.TreeMap<>())
                    .merge(lunes, (BigDecimal) fila[2], BigDecimal::add);
        }
        return resultado;
    }

    // --- HU-14: lotes ---

    @Transactional(readOnly = true)
    public List<InventoryDtos.LoteResponse> listarLotes(Long articuloId, Long almacenId) {
        java.time.LocalDate hoy = java.time.LocalDate.now(ZONA_NEGOCIO);
        return loteStockRepository.conSaldo(articuloId, almacenId).stream()
                .filter(l -> l.getAlmacen().isActivo())
                .map(l -> InventoryDtos.LoteResponse.from(l, hoy))
                .toList();
    }

    /** Lotes con existencias que vencen dentro de {@code dias} (o ya vencieron). */
    @Transactional(readOnly = true)
    public List<InventoryDtos.LoteResponse> lotesPorVencer(int dias) {
        java.time.LocalDate hoy = java.time.LocalDate.now(ZONA_NEGOCIO);
        return loteStockRepository.porVencer(hoy.plusDays(Math.max(0, dias))).stream()
                .filter(l -> l.getAlmacen().isActivo())
                .map(l -> InventoryDtos.LoteResponse.from(l, hoy))
                .toList();
    }

    private static final java.time.ZoneId ZONA_NEGOCIO = java.time.ZoneId.of("America/La_Paz");

    /**
     * Aplica las reglas de lotes y registra el o los movimientos. Una salida sin lote de un artículo con lotes se reparte
     * entre sus lotes, primero el que vence antes; lo que no cubren los lotes (stock anterior a activarlos) sale sin
     * lote. Devuelve el último movimiento.
     */
    private InventoryDtos.MovimientoResponse registrar(Long idArticulo, Long idAlmacen, Long idUbicacion,
            TipoMovimiento tipo, BigDecimal cantidad, String motivo, String userEmail,
            OrigenMovimiento origen, String referencia, String lote, java.time.LocalDate vencimiento) {
        Articulo articulo = articuloRepository.findWithUnidadById(idArticulo)
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + idArticulo));
        String loteLimpio = lote == null || lote.isBlank() ? null : lote.trim().toUpperCase();
        if (!articulo.isControlaLote()) {
            return registrarUno(articulo, idAlmacen, idUbicacion, tipo, cantidad, motivo, userEmail, origen, referencia,
                    loteLimpio, vencimiento);
        }
        boolean entra = tipo == TipoMovimiento.ENTRADA || tipo == TipoMovimiento.AJUSTE_POSITIVO;
        if (entra) {
            if (loteLimpio == null) {
                if (origen == OrigenMovimiento.MANUAL || referencia == null) {
                    throw new BadRequestException("Indica el lote de " + articulo.getCodigo()
                            + ": este artículo se controla por lote.");
                }
                loteLimpio = referencia;
            }
            return registrarUno(articulo, idAlmacen, idUbicacion, tipo, cantidad, motivo, userEmail, origen, referencia,
                    loteLimpio, vencimiento);
        }
        if (loteLimpio != null) {
            LoteStock elegido = loteStockRepository.buscar(articulo.getId(), idAlmacen, loteLimpio)
                    .orElseThrow(() -> new NotFoundException("No hay un lote " + lote.trim() + " de "
                            + articulo.getCodigo() + " en ese almacén."));
            if (elegido.getCantidad().compareTo(cantidad) < 0) {
                throw new ConflictException("El lote " + elegido.getLote() + " de " + articulo.getCodigo() + " tiene "
                        + elegido.getCantidad().stripTrailingZeros().toPlainString() + "; no alcanza para "
                        + cantidad.stripTrailingZeros().toPlainString() + ".");
            }
            return registrarUno(articulo, idAlmacen, idUbicacion, tipo, cantidad, motivo, userEmail, origen, referencia,
                    elegido.getLote(), elegido.getFechaVencimiento());
        }
        BigDecimal falta = cantidad;
        InventoryDtos.MovimientoResponse ultimo = null;
        for (LoteStock l : loteStockRepository.conSaldoFefo(articulo.getId(), idAlmacen)) {
            if (falta.signum() <= 0) {
                break;
            }
            BigDecimal tomar = falta.min(l.getCantidad());
            ultimo = registrarUno(articulo, idAlmacen, idUbicacion, tipo, tomar, motivo, userEmail, origen, referencia,
                    l.getLote(), l.getFechaVencimiento());
            falta = falta.subtract(tomar);
        }
        if (falta.signum() > 0) {
            ultimo = registrarUno(articulo, idAlmacen, idUbicacion, tipo, falta, motivo, userEmail, origen, referencia,
                    null, null);
        }
        return ultimo;
    }

    /** Lleva el saldo del lote junto con el del almacén (en PostgreSQL y en H2). */
    private void moverLote(Articulo articulo, Almacen almacen, TipoMovimiento tipo, BigDecimal cantidad, String lote,
            java.time.LocalDate vencimiento) {
        if (!articulo.isControlaLote() || lote == null) {
            return;
        }
        LoteStock saldo = loteStockRepository.buscar(articulo.getId(), almacen.getId(), lote)
                .orElseGet(() -> new LoteStock(articulo, almacen, lote, vencimiento));
        if (saldo.getFechaVencimiento() == null && vencimiento != null) {
            saldo.setFechaVencimiento(vencimiento);
        }
        boolean entra = tipo == TipoMovimiento.ENTRADA || tipo == TipoMovimiento.AJUSTE_POSITIVO;
        BigDecimal nuevo = entra ? saldo.getCantidad().add(cantidad) : saldo.getCantidad().subtract(cantidad);
        saldo.setCantidad(nuevo.max(BigDecimal.ZERO));
        loteStockRepository.save(saldo);
    }

    /** Disponible de un artículo en un almacén (cero si nunca tuvo stock). Lo usa la liberación de producción. */
    @Transactional(readOnly = true)
    public BigDecimal disponibleEnAlmacen(Long articuloId, Long almacenId) {
        BigDecimal disponible = stockRepository.obtenerDisponible(articuloId, almacenId);
        return disponible != null ? disponible : BigDecimal.ZERO;
    }

    /** El almacén, si existe y está activo. Para validar el almacén que eligen otros dominios. */
    @Transactional(readOnly = true)
    public InventoryDtos.AlmacenResponse almacenActivo(Long almacenId) {
        Almacen almacen = almacenRepository.findById(almacenId)
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado con ID: " + almacenId));
        if (!almacen.isActivo()) {
            throw new ConflictException("El almacén " + almacen.getNombre() + " está desactivado.");
        }
        return InventoryDtos.AlmacenResponse.from(almacen);
    }

    private InventoryDtos.MovimientoResponse registrarUno(Articulo articulo, Long idAlmacen, Long idUbicacion,
            TipoMovimiento tipo, BigDecimal cantidad, String motivo, String userEmail,
            OrigenMovimiento origen, String referencia, String lote, java.time.LocalDate vencimiento) {
        Almacen almacen = almacenRepository.findById(idAlmacen)
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado con ID: " + idAlmacen));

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
        if (idUbicacion != null) {
            ubicacion = ubicacionRepository.findById(idUbicacion)
                    .orElseThrow(() -> new NotFoundException("Ubicación no encontrada con ID: " + idUbicacion));
            if (!ubicacion.getAlmacen().getId().equals(almacen.getId())) {
                throw new ConflictException("La ubicación no corresponde al almacén indicado.");
            }
        }

        if (isTriggerManaged()) {
            // PostgreSQL: el trigger (V5) es la única fuente del stock; el servicio solo valida
            if (tipo == TipoMovimiento.SALIDA || tipo == TipoMovimiento.AJUSTE_NEGATIVO) {
                BigDecimal disponible = stockRepository.obtenerDisponible(articulo.getId(), almacen.getId());
                if (disponible == null || disponible.compareTo(cantidad) < 0) {
                    throw stockInsuficiente(tipo, articulo, almacen, disponible == null ? BigDecimal.ZERO : disponible);
                }
            }

            MovimientoInventario mov = nuevoMovimiento(articulo, almacen, usuario, ubicacion, tipo, cantidad, motivo,
                    origen, referencia);
            mov.setLote(lote);
            mov.setFechaVencimiento(vencimiento);
            MovimientoInventario savedMov = movimientoInventarioRepository.saveAndFlush(mov);
            moverLote(articulo, almacen, tipo, cantidad, lote, vencimiento);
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
                            : bo.edu.uagrm.nexomrp.config.tenant.TenantContext.requireTenantId());
            int actualizados = stockRepository.descontarStockDisponible(empresaId, articulo.getId(), almacen.getId(), cantidad);
            if (actualizados == 0) {
                throw stockInsuficiente(tipo, articulo, almacen, stock.getCantidadDisponible());
            }
            stock.setCantidadDisponible(stock.getCantidadDisponible().subtract(cantidad));
            stock = stockRepository.save(stock);
        }

        MovimientoInventario mov = nuevoMovimiento(articulo, almacen, usuario, ubicacion, tipo, cantidad, motivo,
                origen, referencia);
        mov.setLote(lote);
        mov.setFechaVencimiento(vencimiento);
        MovimientoInventario savedMov = movimientoInventarioRepository.save(mov);
        moverLote(articulo, almacen, tipo, cantidad, lote, vencimiento);
        notificacionService.evaluarStockBajo(savedMov.getId(), articulo);
        return InventoryDtos.MovimientoResponse.from(savedMov, stock.getCantidadDisponible());
    }

    private static MovimientoInventario nuevoMovimiento(Articulo articulo, Almacen almacen, Usuario usuario,
            Ubicacion ubicacion, TipoMovimiento tipo, BigDecimal cantidad, String motivo,
            OrigenMovimiento origen, String referencia) {
        MovimientoInventario mov = new MovimientoInventario(articulo, almacen, usuario, ubicacion, tipo, cantidad,
                motivo.trim());
        mov.setOrigen(origen == null ? OrigenMovimiento.MANUAL : origen);
        mov.setReferencia(referencia);
        return mov;
    }

    private static ConflictException stockInsuficiente(TipoMovimiento tipo, Articulo articulo, Almacen almacen,
            BigDecimal disponible) {
        return new ConflictException("Stock insuficiente para movimiento " + tipo + " (artículo " + articulo.getCodigo()
                + ", almacén " + almacen.getNombre() + "). Disponible actual: "
                + disponible.stripTrailingZeros().toPlainString());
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
