package bo.edu.uagrm.nexomrp.demand;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDtos.LineaRequest;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDtos.PedidoRequest;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDtos.PedidoResponse;

@Service
@Transactional
public class PedidoClienteService {

    /** El "hoy" de negocio es el de Bolivia; el servidor (Cloud Run) corre en UTC. */
    private static final ZoneId ZONA_NEGOCIO = ZoneId.of("America/La_Paz");
    private static final LocalDate FECHA_MINIMA = LocalDate.of(1900, 1, 1);
    private static final LocalDate FECHA_MAXIMA = LocalDate.of(9999, 12, 31);

    private final PedidoClienteRepository pedidoRepository;
    private final ArticuloRepository articuloRepository;

    /**
     * HU-34: demanda pedida por artículo y semana (lunes de la fecha comprometida), sin cancelados ni borradores.
     * Las semanas sin pedidos no aparecen: quien la usa completa con cero.
     */
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public java.util.Map<Long, java.util.Map<LocalDate, java.math.BigDecimal>> demandaSemanal(LocalDate desde,
            LocalDate hasta) {
        java.util.Map<Long, java.util.Map<LocalDate, java.math.BigDecimal>> resultado = new java.util.HashMap<>();
        for (var fila : pedidoRepository.demandaPorFecha(desde, hasta)) {
            LocalDate lunes = fila.getFecha().with(java.time.DayOfWeek.MONDAY);
            resultado.computeIfAbsent(fila.getArticuloId(), k -> new java.util.TreeMap<>())
                    .merge(lunes, fila.getCantidad(), java.math.BigDecimal::add);
        }
        return resultado;
    }

    public PedidoClienteService(PedidoClienteRepository pedidoRepository, ArticuloRepository articuloRepository) {
        this.pedidoRepository = pedidoRepository;
        this.articuloRepository = articuloRepository;
    }

    /**
     * Demanda firme del tenant (pedidos {@link EstadoPedido#CONFIRMADO}) con el identificador del
     * pedido de origen, sin agregar. La consume el pegging del MRP (HU-23).
     */
    @Transactional(readOnly = true)
    public List<DemandaFirmePedido> demandaFirmeDetallada(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            throw new BadRequestException("El rango de fechas de la demanda firme es obligatorio");
        }
        if (desde.isAfter(hasta)) {
            throw new BadRequestException("La fecha 'desde' no puede ser posterior a la fecha 'hasta'");
        }
        WeekFields semana = WeekFields.ISO;
        List<DemandaFirmePedido> resultado = new ArrayList<>();
        for (PedidoCliente pedido : pedidoRepository.buscar(
                idEmpresaActual(), List.of(EstadoPedido.CONFIRMADO), "%", desde, hasta)) {
            LocalDate fecha = pedido.getFechaComprometida();
            int anio = fecha.get(semana.weekBasedYear());
            int numeroSemana = fecha.get(semana.weekOfWeekBasedYear());
            for (PedidoClienteDetalle detalle : pedido.getDetalles()) {
                resultado.add(new DemandaFirmePedido(
                    pedido.getId(), detalle.getArticulo().getId(), anio, numeroSemana, detalle.getCantidad()));
            }
        }
        return resultado;
    }

    /** Código y cliente de cada pedido del tenant, para nombrarlos en otros módulos (pegging del MRP). */
    @Transactional(readOnly = true)
    public Map<Long, String> nombresDePedidos(Collection<Long> ids) {
        Long idEmpresa = idEmpresaActual();
        Map<Long, String> nombres = new LinkedHashMap<>();
        for (PedidoCliente pedido : pedidoRepository.findAllById(ids)) {
            if (idEmpresa.equals(pedido.getIdEmpresa())) {
                nombres.put(pedido.getId(), pedido.getCodigoPedido() + " · " + pedido.getCliente());
            }
        }
        return nombres;
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> listar(EstadoPedido estado, String cliente, LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new BadRequestException("La fecha 'desde' no puede ser posterior a la fecha 'hasta'");
        }
        Collection<EstadoPedido> estados = estado != null ? List.of(estado) : List.of(EstadoPedido.values());
        String patron = "%" + (cliente == null ? "" : cliente.trim().toLowerCase(Locale.ROOT)) + "%";
        return pedidoRepository
            .buscar(idEmpresaActual(), estados, patron,
                desde != null ? desde : FECHA_MINIMA, hasta != null ? hasta : FECHA_MAXIMA)
            .stream()
            .map(PedidoResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public PedidoResponse obtener(Long id) {
        return PedidoResponse.from(buscarConDetalle(id));
    }

    /**
     * Demanda firme del tenant (pedidos {@link EstadoPedido#CONFIRMADO}) agregada por artículo y
     * período semanal ISO, para el rango de fechas comprometidas indicado. La consume el Plan
     * Maestro de Producción (HU-17).
     */
    @Transactional(readOnly = true)
    public List<DemandaFirmeSemanal> demandaFirmeSemanal(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            throw new BadRequestException("El rango de fechas para consolidar la demanda firme es obligatorio");
        }
        if (desde.isAfter(hasta)) {
            throw new BadRequestException("La fecha 'desde' no puede ser posterior a la fecha 'hasta'");
        }
        WeekFields semana = WeekFields.ISO;
        Map<String, DemandaFirmeSemanal> agregado = new LinkedHashMap<>();
        for (PedidoCliente pedido : pedidoRepository.buscar(
                idEmpresaActual(), List.of(EstadoPedido.CONFIRMADO), "%", desde, hasta)) {
            LocalDate fecha = pedido.getFechaComprometida();
            int anio = fecha.get(semana.weekBasedYear());
            int numeroSemana = fecha.get(semana.weekOfWeekBasedYear());
            for (PedidoClienteDetalle detalle : pedido.getDetalles()) {
                Long idArticulo = detalle.getArticulo().getId();
                String clave = idArticulo + "_" + anio + "_" + numeroSemana;
                BigDecimal cantidad = detalle.getCantidad();
                DemandaFirmeSemanal previo = agregado.get(clave);
                BigDecimal acumulado = previo != null ? previo.cantidad().add(cantidad) : cantidad;
                agregado.put(clave, new DemandaFirmeSemanal(idArticulo, anio, numeroSemana, acumulado));
            }
        }
        return new ArrayList<>(agregado.values());
    }

    public PedidoResponse crear(PedidoRequest request) {
        Long idEmpresa = idEmpresaActual();
        LocalDate hoy = LocalDate.now(ZONA_NEGOCIO);
        validarFechaComprometida(request.fechaComprometida(), hoy);

        String codigo = request.codigoPedido() == null || request.codigoPedido().isBlank()
            ? generarCodigo(idEmpresa)
            : request.codigoPedido().trim();
        if (pedidoRepository.existsByIdEmpresaAndCodigoPedidoIgnoreCase(idEmpresa, codigo)) {
            throw new ConflictException("Ya existe un pedido con el código " + codigo + " en esta empresa");
        }

        PedidoCliente pedido = new PedidoCliente(codigo, request.cliente().trim(), request.fechaComprometida());
        pedido.setIdEmpresa(idEmpresa);
        pedido.setFechaEmision(hoy);
        cargarLineas(pedido, request.lineas());
        return PedidoResponse.from(pedidoRepository.save(pedido));
    }

    public PedidoResponse actualizar(Long id, PedidoRequest request) {
        PedidoCliente pedido = buscarConDetalle(id);
        if (pedido.getEstado() == EstadoPedido.CANCELADO) {
            throw new ConflictException("No se puede editar un pedido cancelado");
        }
        validarFechaComprometida(request.fechaComprometida(), pedido.getFechaEmision());

        pedido.setCliente(request.cliente().trim());
        pedido.setFechaComprometida(request.fechaComprometida());
        pedido.getDetalles().clear();
        cargarLineas(pedido, request.lineas());
        return PedidoResponse.from(pedidoRepository.saveAndFlush(pedido));
    }

    /** Cancelación lógica: el pedido se conserva con estado CANCELADO. */
    public void cancelar(Long id) {
        PedidoCliente pedido = pedidoRepository.findByIdAndIdEmpresa(id, idEmpresaActual())
            .orElseThrow(() -> new NotFoundException("Pedido no encontrado con ID: " + id));
        if (pedido.getEstado() == EstadoPedido.CANCELADO) {
            throw new ConflictException("El pedido ya está cancelado");
        }
        pedido.setEstado(EstadoPedido.CANCELADO);
    }

    private Long idEmpresaActual() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
            throw new IllegalStateException("No se puede operar pedidos sin un contexto de tenant activo");
        }
        return TenantContext.requireTenantId();
    }

    private PedidoCliente buscarConDetalle(Long id) {
        return pedidoRepository.findConDetalleById(id, idEmpresaActual())
            .orElseThrow(() -> new NotFoundException("Pedido no encontrado con ID: " + id));
    }

    /** Código autogenerado cuando el cliente no lo envía: PED-2026-0082, único por empresa. */
    private String generarCodigo(Long idEmpresa) {
        String prefijo = "PED-" + LocalDate.now(ZONA_NEGOCIO).getYear() + "-";
        long numero = pedidoRepository.countByIdEmpresaAndCodigoPedidoStartingWith(idEmpresa, prefijo);
        String codigo;
        do {
            numero++;
            codigo = prefijo + String.format("%04d", numero);
        } while (pedidoRepository.existsByIdEmpresaAndCodigoPedidoIgnoreCase(idEmpresa, codigo));
        return codigo;
    }

    private void validarFechaComprometida(LocalDate fechaComprometida, LocalDate fechaEmision) {
        if (fechaComprometida.isBefore(fechaEmision)) {
            throw new BadRequestException("La fecha comprometida no puede ser anterior a la fecha de emisión del pedido ("
                + fechaEmision.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ")");
        }
    }

    private void cargarLineas(PedidoCliente pedido, List<LineaRequest> lineas) {
        for (LineaRequest linea : lineas) {
            Articulo articulo = articuloRepository.findWithUnidadById(linea.idArticulo())
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + linea.idArticulo()));
            if (!articulo.isActivo()) {
                throw new BadRequestException("El artículo " + articulo.getCodigo() + " está inactivo");
            }
            if (articulo.getTipo() != TipoArticulo.PRODUCTO_TERMINADO) {
                throw new BadRequestException("El artículo " + articulo.getCodigo() + " no es un producto terminado");
            }
            pedido.addDetalle(new PedidoClienteDetalle(articulo, linea.cantidad()));
        }
    }
}
