package bo.edu.uagrm.nexomrp.compras.orden;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.Formato;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.compras.ArticuloProveedor;
import bo.edu.uagrm.nexomrp.compras.ArticuloProveedorRepository;
import bo.edu.uagrm.nexomrp.compras.Proveedor;
import bo.edu.uagrm.nexomrp.compras.ProveedorRepository;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.ArticuloCompra;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.CandidataCompra;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.ConversionResponse;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.DetalleResponse;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.EvaluacionProveedor;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.LineaRequest;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.Opcion;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.OpcionesResponse;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.OrdenCompraResponse;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.OrdenRequest;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.PrecioProveedor;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.RecepcionLineaRequest;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.RecepcionRequest;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.RecepcionResponse;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.InventoryService;
import bo.edu.uagrm.nexomrp.inventory.InventoryService.MovimientoInterno;
import bo.edu.uagrm.nexomrp.inventory.OrigenMovimiento;
import bo.edu.uagrm.nexomrp.inventory.TipoMovimiento;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.OrdenPlanificadaResponse;
import bo.edu.uagrm.nexomrp.mrp.MrpService;
import bo.edu.uagrm.nexomrp.mrp.TipoOrdenMrp;
import bo.edu.uagrm.nexomrp.notification.NotificacionService;
import bo.edu.uagrm.nexomrp.notification.SeveridadNotificacion;
import bo.edu.uagrm.nexomrp.notification.TipoNotificacion;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.SettingsService;

/**
 * Órdenes de compra (HU-26), aprobación (HU-28), recepción (HU-27) y evaluación de proveedores (HU-29).
 */
@Service
@Transactional
public class OrdenCompraService {

    static final ZoneId ZONA_NEGOCIO = ZoneId.of("America/La_Paz");
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private final OrdenCompraRepository ordenes;
    private final RecepcionCompraRepository recepciones;
    private final ProveedorRepository proveedores;
    private final ArticuloProveedorRepository articulosProveedor;
    private final ArticuloRepository articulos;
    private final AlmacenRepository almacenes;
    private final UsuarioRepository usuarios;
    private final InventoryService inventoryService;
    private final MrpService mrpService;
    private final NotificacionService notificacionService;
    private final SettingsService settingsService;

    public OrdenCompraService(OrdenCompraRepository ordenes, RecepcionCompraRepository recepciones,
            ProveedorRepository proveedores, ArticuloProveedorRepository articulosProveedor,
            ArticuloRepository articulos, AlmacenRepository almacenes, UsuarioRepository usuarios,
            InventoryService inventoryService, MrpService mrpService, NotificacionService notificacionService,
            SettingsService settingsService) {
        this.ordenes = ordenes;
        this.recepciones = recepciones;
        this.proveedores = proveedores;
        this.articulosProveedor = articulosProveedor;
        this.articulos = articulos;
        this.almacenes = almacenes;
        this.usuarios = usuarios;
        this.inventoryService = inventoryService;
        this.mrpService = mrpService;
        this.notificacionService = notificacionService;
        this.settingsService = settingsService;
    }

    static LocalDate hoy() {
        return LocalDate.now(ZONA_NEGOCIO);
    }

    String moneda() {
        String moneda = settingsService.getConfiguracion().moneda();
        return moneda == null || moneda.isBlank() ? "BOB" : moneda;
    }

    private OrdenCompraResponse respuesta(OrdenCompra o) {
        return OrdenCompraResponse.from(o, moneda(), hoy());
    }

    // --- Consultas ---

    @Transactional(readOnly = true)
    public List<OrdenCompraResponse> listar(EstadoOrdenCompra estado) {
        String moneda = moneda();
        LocalDate hoy = hoy();
        return ordenes.listarTodas().stream()
                .filter(o -> estado == null || o.getEstado() == estado)
                .map(o -> OrdenCompraResponse.from(o, moneda, hoy))
                .toList();
    }

    @Transactional(readOnly = true)
    public DetalleResponse detalle(Long id) {
        OrdenCompra orden = buscar(id);
        return new DetalleResponse(respuesta(orden),
                recepciones.deOrden(id).stream().map(RecepcionResponse::from).toList());
    }

    /** HU-45: órdenes aprobadas o recibidas a medias, las que el almacén puede recibir. */
    @Transactional(readOnly = true)
    public List<OrdenCompraResponse> porRecibir() {
        return listar(null).stream()
                .filter(o -> o.estado() == EstadoOrdenCompra.APROBADA || o.estado() == EstadoOrdenCompra.PARCIAL)
                .sorted(Comparator.comparing(OrdenCompraResponse::fechaEntrega))
                .toList();
    }

    @Transactional(readOnly = true)
    public OpcionesResponse opciones() {
        List<Opcion> activos = proveedores.findAll().stream().filter(Proveedor::isActivo)
                .sorted(Comparator.comparing(Proveedor::getRazonSocial, String.CASE_INSENSITIVE_ORDER))
                .map(p -> new Opcion(p.getId(), p.getRazonSocial())).toList();
        List<Opcion> almacenesActivos = inventoryService.listAlmacenes().stream().filter(a -> a.activo())
                .map(a -> new Opcion(a.id(), a.nombre())).toList();
        List<ArticuloCompra> comprables = articulos.findAll().stream()
                .filter(a -> a.isActivo() && a.getOrigen() != OrigenArticulo.FANTASMA)
                .sorted(Comparator.comparing(Articulo::getCodigo))
                .map(a -> new ArticuloCompra(a.getId(), a.getCodigo(), a.getDescripcion(),
                        a.getUnidadMedida() != null ? a.getUnidadMedida().getSimbolo() : null))
                .toList();
        return new OpcionesResponse(activos, almacenesActivos, comprables, moneda());
    }

    /** Precios que el proveedor tiene cargados en su ficha, para proponerlos al armar la orden. */
    @Transactional(readOnly = true)
    public List<PrecioProveedor> precios(Long proveedorId) {
        Long empresa = TenantContext.requireTenantId();
        return articulosProveedor.listarPorProveedor(empresa, proveedorId).stream()
                .map(ap -> new PrecioProveedor(ap.getArticulo().getId(), ap.getPrecioUnitario(),
                        ap.getTiempoEntregaDias(), ap.isEsPredeterminado()))
                .toList();
    }

    // --- HU-26: generación ---

    public OrdenCompraResponse crear(OrdenRequest request, String email) {
        Proveedor proveedor = proveedorActivo(request.proveedorId());
        validarEntrega(request.fechaEntrega());
        OrdenCompra orden = new OrdenCompra(siguienteCodigo(), proveedor, hoy(), request.fechaEntrega());
        orden.setObservaciones(limpio(request.observaciones()));
        orden.setCreadoPor(nombre(email));
        agregarLineas(orden, request.lineas());
        return respuesta(ordenes.save(orden));
    }

    /** Solo un borrador o una orden rechazada se corrige; después se vuelve a enviar a aprobar. */
    public OrdenCompraResponse actualizar(Long id, OrdenRequest request) {
        OrdenCompra orden = buscar(id);
        if (orden.getEstado() != EstadoOrdenCompra.BORRADOR && orden.getEstado() != EstadoOrdenCompra.RECHAZADA) {
            throw new ConflictException("Solo se corrige un borrador o una orden rechazada; " + orden.getCodigo()
                    + " está " + etiqueta(orden.getEstado()) + ".");
        }
        validarEntrega(request.fechaEntrega());
        orden.setProveedor(proveedorActivo(request.proveedorId()));
        orden.setFechaEntrega(request.fechaEntrega());
        orden.setObservaciones(limpio(request.observaciones()));
        // Las líneas que vinieron del MRP conservan su enlace si el artículo sigue en la orden.
        Map<Long, Long> planificadas = new HashMap<>();
        orden.getLineas().forEach(l -> {
            if (l.getOrdenPlanificadaId() != null) planificadas.put(l.getArticulo().getId(), l.getOrdenPlanificadaId());
        });
        orden.getLineas().clear();
        ordenes.saveAndFlush(orden);
        agregarLineas(orden, request.lineas());
        orden.getLineas().forEach(l -> l.setOrdenPlanificadaId(planificadas.get(l.getArticulo().getId())));
        return respuesta(ordenes.save(orden));
    }

    private void agregarLineas(OrdenCompra orden, List<LineaRequest> lineas) {
        Set<Long> vistos = new HashSet<>();
        for (LineaRequest linea : lineas) {
            if (!vistos.add(linea.articuloId())) {
                throw new BadRequestException("Un artículo aparece dos veces: junta sus cantidades en una sola línea.");
            }
            Articulo articulo = articulos.findWithUnidadById(linea.articuloId())
                    .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + linea.articuloId()));
            if (!articulo.isActivo()) {
                throw new ConflictException("El artículo " + articulo.getCodigo() + " está desactivado.");
            }
            BigDecimal precio = linea.precioUnitario() != null ? linea.precioUnitario()
                    : precioDe(orden.getProveedor().getId(), articulo.getId());
            orden.agregarLinea(new OrdenCompraLinea(articulo, escala(linea.cantidad()), escala(precio)));
        }
    }

    /** Órdenes planificadas de compra de la última corrida oficial sin orden de compra, con su proveedor. */
    @Transactional(readOnly = true)
    public List<CandidataCompra> candidatasMrp() {
        List<OrdenPlanificadaResponse> planificadas = mrpService.ordenesOficialesVigentes(TipoOrdenMrp.COMPRA);
        Set<Long> convertidas = convertidas(planificadas.stream().map(OrdenPlanificadaResponse::id).toList());
        Map<Long, ArticuloProveedor> proveedorDe = new HashMap<>();
        Map<Long, String> unidades = new HashMap<>();
        return planificadas.stream()
                .filter(o -> !convertidas.contains(o.id()))
                .map(o -> {
                    ArticuloProveedor ap = proveedorDe.computeIfAbsent(o.articuloId(), this::proveedorElegido);
                    String unidad = unidades.computeIfAbsent(o.articuloId(), id -> articulos.findWithUnidadById(id)
                            .map(a -> a.getUnidadMedida() != null ? a.getUnidadMedida().getSimbolo() : "").orElse(""));
                    return new CandidataCompra(o.id(), o.articuloId(), o.articuloCodigo(), o.articuloDescripcion(),
                            unidad, o.cantidad(), o.fechaLiberacion(), o.fechaRequerida(), o.semanaPeriodo(),
                            ap != null ? ap.getProveedor().getId() : null,
                            ap != null ? ap.getProveedor().getRazonSocial() : null,
                            ap != null ? ap.getPrecioUnitario() : null);
                })
                .toList();
    }

    /**
     * Sp3-10: agrupa las órdenes planificadas por proveedor (el predeterminado del artículo o, si tiene uno solo, ese)
     * y deja un borrador por proveedor con su precio. Las que no tienen proveedor se informan aparte.
     */
    public ConversionResponse desdeMrp(List<Long> ids, String email) {
        Set<Long> pedidas = new HashSet<>(ids);
        Set<Long> yaConvertidas = convertidas(pedidas);
        Set<Long> vigentes = new HashSet<>(mrpService.ordenesOficialesVigentes(TipoOrdenMrp.COMPRA).stream()
                .map(OrdenPlanificadaResponse::id).toList());
        Map<Long, List<OrdenPlanificadaResponse>> porProveedor = new LinkedHashMap<>();
        Map<Long, ArticuloProveedor> elegido = new HashMap<>();
        List<String> omitidas = new ArrayList<>();
        List<OrdenPlanificadaResponse> encontradas = mrpService.ordenesPorIds(pedidas);
        for (OrdenPlanificadaResponse o : encontradas) {
            String etiqueta = o.articuloCodigo() + " (semana " + o.semanaPeriodo() + ")";
            if (!"COMPRA".equals(o.tipoOrden())) {
                omitidas.add(etiqueta + ": es una orden de producción.");
            } else if (!vigentes.contains(o.id())) {
                omitidas.add(etiqueta + ": no es de la última corrida oficial.");
            } else if (yaConvertidas.contains(o.id())) {
                omitidas.add(etiqueta + ": ya tiene orden de compra.");
            } else {
                ArticuloProveedor ap = elegido.computeIfAbsent(o.articuloId(), this::proveedorElegido);
                if (ap == null || !ap.getProveedor().isActivo()) {
                    omitidas.add(etiqueta + ": no tiene un proveedor predeterminado activo.");
                } else {
                    porProveedor.computeIfAbsent(ap.getProveedor().getId(), k -> new ArrayList<>()).add(o);
                }
            }
        }
        if (pedidas.size() > encontradas.size()) {
            omitidas.add((pedidas.size() - encontradas.size()) + " órdenes no se encontraron.");
        }
        String quien = nombre(email);
        List<OrdenCompraResponse> creadas = new ArrayList<>();
        List<Long> liberadas = new ArrayList<>();
        porProveedor.forEach((proveedorId, lista) -> {
            Proveedor proveedor = lista.isEmpty() ? null : elegido.get(lista.getFirst().articuloId()).getProveedor();
            LocalDate entrega = lista.stream().map(OrdenPlanificadaResponse::fechaRequerida)
                    .min(Comparator.naturalOrder()).orElse(hoy());
            OrdenCompra orden = new OrdenCompra(siguienteCodigo(), proveedor, hoy(), entrega.isBefore(hoy()) ? hoy() : entrega);
            orden.setCreadoPor(quien);
            orden.setObservaciones("Generada desde la corrida MRP.");
            // Un artículo que aparece en varias semanas va en líneas separadas: cada una con su fecha requerida.
            for (OrdenPlanificadaResponse o : lista) {
                ArticuloProveedor ap = elegido.get(o.articuloId());
                OrdenCompraLinea linea = new OrdenCompraLinea(articulos.getReferenceById(o.articuloId()),
                        escala(o.cantidad()), escala(ap.getPrecioUnitario()));
                linea.setFechaRequerida(o.fechaRequerida());
                linea.setOrdenPlanificadaId(o.id());
                orden.agregarLinea(linea);
                liberadas.add(o.id());
            }
            ordenes.saveAndFlush(orden);
            creadas.add(respuesta(buscar(orden.getId())));
        });
        mrpService.marcarLiberadas(liberadas);
        return new ConversionResponse(creadas, omitidas);
    }

    // --- HU-28: aprobación ---

    public OrdenCompraResponse enviar(Long id, String email) {
        OrdenCompra orden = buscar(id);
        if (orden.getEstado() != EstadoOrdenCompra.BORRADOR && orden.getEstado() != EstadoOrdenCompra.RECHAZADA) {
            throw new ConflictException("Solo se envía a aprobar un borrador o una orden rechazada; " + orden.getCodigo()
                    + " está " + etiqueta(orden.getEstado()) + ".");
        }
        if (orden.getLineas().isEmpty()) {
            throw new BadRequestException("La orden " + orden.getCodigo() + " no tiene artículos.");
        }
        orden.enviar(nombre(email));
        ordenes.save(orden);
        notificacionService.notificar(TipoNotificacion.COMPRA_POR_APROBAR, SeveridadNotificacion.INFORMATIVA,
                "Compra por aprobar: " + orden.getCodigo(),
                orden.getProveedor().getRazonSocial() + " por " + Formato.importe(orden.total()) + " " + moneda()
                        + ", entrega el " + Formato.fecha(orden.getFechaEntrega()) + ". La envió " + orden.getEnviadoPor()
                        + ".",
                "COMPRAS", "OC:" + orden.getId() + ":" + orden.getFechaEnvio().toEpochMilli(),
                "/compras/ordenes?orden=" + orden.getId(), "COMPRAS_APROBAR", true);
        return respuesta(orden);
    }

    public OrdenCompraResponse aprobar(Long id, String email) {
        OrdenCompra orden = porAprobar(id);
        orden.aprobar(nombre(email));
        return respuesta(ordenes.save(orden));
    }

    public OrdenCompraResponse rechazar(Long id, String motivo, String email) {
        OrdenCompra orden = porAprobar(id);
        orden.rechazar(nombre(email), motivo.trim());
        return respuesta(ordenes.save(orden));
    }

    public OrdenCompraResponse cancelar(Long id, String motivo) {
        OrdenCompra orden = buscar(id);
        if (orden.tieneRecepciones() || orden.getEstado() == EstadoOrdenCompra.RECIBIDA
                || orden.getEstado() == EstadoOrdenCompra.CANCELADA) {
            throw new ConflictException("La orden " + orden.getCodigo() + " ya no se puede cancelar: está "
                    + etiqueta(orden.getEstado()) + ".");
        }
        orden.cancelar(motivo.trim());
        return respuesta(ordenes.save(orden));
    }

    private OrdenCompra porAprobar(Long id) {
        OrdenCompra orden = buscar(id);
        if (orden.getEstado() != EstadoOrdenCompra.POR_APROBAR) {
            throw new ConflictException("La orden " + orden.getCodigo() + " no está por aprobar: está "
                    + etiqueta(orden.getEstado()) + ".");
        }
        return orden;
    }

    // --- HU-27: recepción ---

    /** Recibe total o parcialmente: cada línea entra al almacén con el origen de la compra y su lote. */
    public DetalleResponse recibir(Long id, RecepcionRequest request, String email) {
        OrdenCompra orden = buscar(id);
        if (orden.getEstado() != EstadoOrdenCompra.APROBADA && orden.getEstado() != EstadoOrdenCompra.PARCIAL) {
            throw new ConflictException("Solo se recibe una orden aprobada; " + orden.getCodigo() + " está "
                    + etiqueta(orden.getEstado()) + ".");
        }
        inventoryService.almacenActivo(request.almacenId());
        LocalDate fecha = request.fecha() != null ? request.fecha() : hoy();
        if (fecha.isAfter(hoy())) {
            throw new BadRequestException("La fecha de recepción no puede ser futura.");
        }
        Map<Long, OrdenCompraLinea> lineas = new HashMap<>();
        orden.getLineas().forEach(l -> lineas.put(l.getId(), l));
        RecepcionCompra recepcion = new RecepcionCompra(orden, siguienteCodigoRecepcion(),
                almacenes.getReferenceById(request.almacenId()), fecha, nombre(email), limpio(request.observaciones()));
        Set<Long> vistas = new HashSet<>();
        for (RecepcionLineaRequest r : request.lineas()) {
            OrdenCompraLinea linea = lineas.get(r.lineaId());
            if (linea == null) {
                throw new BadRequestException("La línea " + r.lineaId() + " no es de la orden " + orden.getCodigo() + ".");
            }
            if (!vistas.add(r.lineaId())) {
                throw new BadRequestException(linea.getArticulo().getCodigo() + " aparece dos veces en la recepción.");
            }
            BigDecimal cantidad = escala(r.cantidad());
            if (cantidad.compareTo(linea.pendiente()) > 0) {
                throw new BadRequestException("De " + linea.getArticulo().getCodigo() + " faltan "
                        + Formato.numero(linea.pendiente()) + "; no puedes recibir " + Formato.numero(cantidad) + ".");
            }
            linea.recibir(cantidad);
            String lote = limpio(r.lote());
            recepcion.agregar(linea, cantidad, lote, r.fechaVencimiento());
            inventoryService.registrarMovimientoInterno(new MovimientoInterno(linea.getArticulo().getId(),
                    request.almacenId(), TipoMovimiento.ENTRADA, cantidad,
                    "Recepción " + recepcion.getCodigo() + " de la orden " + orden.getCodigo(), email,
                    OrigenMovimiento.RECEPCION_COMPRA, orden.getCodigo(), lote, r.fechaVencimiento()));
        }
        recepciones.save(recepcion);
        orden.actualizarRecepcion();
        ordenes.save(orden);
        return detalle(orden.getId());
    }

    // --- HU-29: evaluación de proveedores ---

    /**
     * Puntaje de 0 a 100 por proveedor: la mitad por la cantidad recibida a tiempo y la mitad por recibir lo pedido.
     * Cuenta las órdenes con recepciones y las aprobadas cuya fecha de entrega ya pasó (lo no entregado es atraso).
     */
    @Transactional(readOnly = true)
    public List<EvaluacionProveedor> evaluacion(Long proveedorId) {
        LocalDate hoy = hoy();
        Map<Long, List<OrdenCompra>> porProveedor = new LinkedHashMap<>();
        for (OrdenCompra o : ordenes.listarTodas()) {
            boolean vencida = (o.getEstado() == EstadoOrdenCompra.APROBADA || o.getEstado() == EstadoOrdenCompra.PARCIAL)
                    && o.getFechaEntrega().isBefore(hoy);
            if ((o.tieneRecepciones() || vencida) && (proveedorId == null || o.getProveedor().getId().equals(proveedorId))) {
                porProveedor.computeIfAbsent(o.getProveedor().getId(), k -> new ArrayList<>()).add(o);
            }
        }
        Map<Long, List<RecepcionCompra>> recepcionesPorOrden = new HashMap<>();
        recepciones.todasConOrden().forEach(r ->
                recepcionesPorOrden.computeIfAbsent(r.getOrden().getId(), k -> new ArrayList<>()).add(r));

        List<EvaluacionProveedor> resultado = new ArrayList<>();
        porProveedor.forEach((id, lista) -> {
            BigDecimal pedido = BigDecimal.ZERO;
            BigDecimal recibido = BigDecimal.ZERO;
            BigDecimal aTiempo = BigDecimal.ZERO;
            BigDecimal esperadoHastaHoy = BigDecimal.ZERO;
            long diasAtraso = 0;
            int entregas = 0;
            for (OrdenCompra o : lista) {
                BigDecimal pedidoOrden = o.getLineas().stream().map(OrdenCompraLinea::getCantidad)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                pedido = pedido.add(pedidoOrden);
                recibido = recibido.add(o.getLineas().stream()
                        .map(l -> l.getCantidadRecibida().min(l.getCantidad()))
                        .reduce(BigDecimal.ZERO, BigDecimal::add));
                if (!o.getFechaEntrega().isAfter(hoy) || o.getEstado() == EstadoOrdenCompra.RECIBIDA) {
                    esperadoHastaHoy = esperadoHastaHoy.add(pedidoOrden);
                }
                for (RecepcionCompra r : recepcionesPorOrden.getOrDefault(o.getId(), List.of())) {
                    entregas++;
                    BigDecimal cantidad = r.getLineas().stream().map(RecepcionCompra.Linea::getCantidad)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    if (!r.getFecha().isAfter(o.getFechaEntrega())) {
                        aTiempo = aTiempo.add(cantidad);
                    } else {
                        diasAtraso += ChronoUnit.DAYS.between(o.getFechaEntrega(), r.getFecha());
                    }
                }
            }
            BigDecimal fecha = porcentaje(aTiempo, esperadoHastaHoy.max(aTiempo));
            BigDecimal cantidad = porcentaje(recibido, pedido);
            BigDecimal puntaje = fecha.add(cantidad).divide(BigDecimal.valueOf(2), 1, RoundingMode.HALF_UP);
            String calificacion = puntaje.compareTo(BigDecimal.valueOf(90)) >= 0 ? "A"
                    : puntaje.compareTo(BigDecimal.valueOf(75)) >= 0 ? "B" : "C";
            BigDecimal atrasoPromedio = entregas == 0 ? BigDecimal.ZERO
                    : BigDecimal.valueOf(diasAtraso).divide(BigDecimal.valueOf(entregas), 1, RoundingMode.HALF_UP);
            resultado.add(new EvaluacionProveedor(id, lista.getFirst().getProveedor().getRazonSocial(), lista.size(),
                    entregas, fecha, cantidad, puntaje, calificacion, atrasoPromedio));
        });
        resultado.sort(Comparator.comparing(EvaluacionProveedor::puntaje).reversed());
        return resultado;
    }

    /** HU-36: días de entrega reales de cada recepción contra los pactados, por proveedor. */
    public record PlazoReal(Long proveedorId, String proveedor, String orden, LocalDate recepcion, long diasReales,
            long diasPactados) {
    }

    @Transactional(readOnly = true)
    public List<PlazoReal> plazosReales() {
        List<PlazoReal> plazos = new ArrayList<>();
        for (RecepcionCompra r : recepciones.todasConOrden()) {
            OrdenCompra o = r.getOrden();
            long pactados = Math.max(1, ChronoUnit.DAYS.between(o.getFechaEmision(), o.getFechaEntrega()));
            long reales = Math.max(0, ChronoUnit.DAYS.between(o.getFechaEmision(), r.getFecha()));
            plazos.add(new PlazoReal(o.getProveedor().getId(), o.getProveedor().getRazonSocial(), o.getCodigo(),
                    r.getFecha(), reales, pactados));
        }
        plazos.sort(Comparator.comparing(PlazoReal::recepcion));
        return plazos;
    }

    // --- Apoyo ---

    OrdenCompra buscar(Long id) {
        return ordenes.buscar(id).orElseThrow(() -> new NotFoundException("Orden de compra no encontrada: " + id));
    }

    private Proveedor proveedorActivo(Long id) {
        Proveedor proveedor = proveedores.findById(id)
                .orElseThrow(() -> new NotFoundException("Proveedor no encontrado con ID: " + id));
        if (!proveedor.isActivo()) {
            throw new ConflictException("El proveedor " + proveedor.getRazonSocial() + " está desactivado.");
        }
        return proveedor;
    }

    private void validarEntrega(LocalDate entrega) {
        if (entrega.isBefore(hoy())) {
            throw new BadRequestException("La fecha de entrega no puede ser anterior a hoy.");
        }
    }

    /** El predeterminado del artículo; si no tiene, su único proveedor; si hay varios sin predeterminado, ninguno. */
    private ArticuloProveedor proveedorElegido(Long articuloId) {
        Long empresa = TenantContext.requireTenantId();
        List<ArticuloProveedor> predeterminados = articulosProveedor.predeterminadosDeArticulo(empresa, articuloId);
        if (!predeterminados.isEmpty()) {
            return predeterminados.getFirst();
        }
        List<ArticuloProveedor> todos = articulosProveedor.findAll().stream()
                .filter(ap -> ap.getArticulo().getId().equals(articuloId) && ap.getProveedor().isActivo())
                .toList();
        return todos.size() == 1 ? todos.getFirst() : null;
    }

    private BigDecimal precioDe(Long proveedorId, Long articuloId) {
        return articulosProveedor.findByProveedorIdAndArticuloId(TenantContext.requireTenantId(), proveedorId, articuloId)
                .map(ArticuloProveedor::getPrecioUnitario).orElse(BigDecimal.ZERO);
    }

    private Set<Long> convertidas(java.util.Collection<Long> ids) {
        return ids.isEmpty() ? Set.of() : new HashSet<>(ordenes.planificadasConvertidas(ids));
    }

    private String siguienteCodigo() {
        return siguiente("OC-", ordenes::countByCodigoStartingWith, ordenes::existsByCodigo);
    }

    private String siguienteCodigoRecepcion() {
        return siguiente("RC-", recepciones::countByCodigoStartingWith, recepciones::existsByCodigo);
    }

    /** OC-2026-0001 o RC-2026-0001: consecutivo por empresa y año. */
    private static String siguiente(String tipo, java.util.function.Function<String, Long> contar,
            java.util.function.Predicate<String> existe) {
        String prefijo = tipo + hoy().getYear() + "-";
        long numero = contar.apply(prefijo);
        String codigo;
        do {
            numero++;
            codigo = prefijo + String.format("%04d", numero);
        } while (existe.test(codigo));
        return codigo;
    }

    private String nombre(String email) {
        return usuarios.findByEmailIgnoreCase(email)
                .map(u -> (u.getNombre() + " " + u.getApellido()).trim())
                .orElse(email);
    }

    private static BigDecimal porcentaje(BigDecimal parte, BigDecimal total) {
        if (total.signum() == 0) {
            return BigDecimal.ZERO.setScale(1);
        }
        return parte.multiply(CIEN).divide(total, 1, RoundingMode.HALF_UP).min(BigDecimal.valueOf(100).setScale(1));
    }

    private static BigDecimal escala(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor.setScale(4, RoundingMode.HALF_UP);
    }

    private static String limpio(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    static String etiqueta(EstadoOrdenCompra estado) {
        return switch (estado) {
            case BORRADOR -> "en borrador";
            case POR_APROBAR -> "por aprobar";
            case APROBADA -> "aprobada";
            case RECHAZADA -> "rechazada";
            case PARCIAL -> "recibida en parte";
            case RECIBIDA -> "recibida";
            case CANCELADA -> "cancelada";
        };
    }
}
