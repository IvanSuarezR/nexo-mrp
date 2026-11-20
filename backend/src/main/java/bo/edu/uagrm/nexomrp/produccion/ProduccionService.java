package bo.edu.uagrm.nexomrp.produccion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.bom.BomDtos.ComponenteVigente;
import bo.edu.uagrm.nexomrp.bom.BomDtos.EstructuraVigente;
import bo.edu.uagrm.nexomrp.bom.BomService;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.InventoryService;
import bo.edu.uagrm.nexomrp.inventory.InventoryService.MovimientoInterno;
import bo.edu.uagrm.nexomrp.inventory.OrigenMovimiento;
import bo.edu.uagrm.nexomrp.inventory.TipoMovimiento;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.OrdenPlanificadaResponse;
import bo.edu.uagrm.nexomrp.mrp.MrpService;
import bo.edu.uagrm.nexomrp.mrp.TipoOrdenMrp;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.AnularRequest;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.CandidataMrp;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.CierreRequest;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.ComponenteDisponibilidad;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.ConsumoRealRequest;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.ConsumoResponse;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.ConversionResponse;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.CrearOrdenRequest;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.DesdeMrpRequest;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.DetalleResponse;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.DisponibilidadResponse;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.MermaComponenteResponse;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.OrdenProduccionResponse;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.ReporteMermasResponse;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

/**
 * Órdenes de producción (HU-30 a HU-33). Toman los componentes de la lista de materiales vigente, verifican que haya
 * existencias antes de liberar y, al cerrar, sacan los componentes y entran el terminado en una sola transacción.
 */
@Service
@Transactional
public class ProduccionService {

    static final ZoneId ZONA_NEGOCIO = ZoneId.of("America/La_Paz");
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private final OrdenProduccionRepository ordenes;
    private final ConsumoProduccionRepository consumos;
    private final ArticuloRepository articulos;
    private final AlmacenRepository almacenes;
    private final UsuarioRepository usuarios;
    private final BomService bomService;
    private final InventoryService inventoryService;
    private final MrpService mrpService;

    public ProduccionService(OrdenProduccionRepository ordenes, ConsumoProduccionRepository consumos,
            ArticuloRepository articulos, AlmacenRepository almacenes, UsuarioRepository usuarios,
            BomService bomService, InventoryService inventoryService, MrpService mrpService) {
        this.ordenes = ordenes;
        this.consumos = consumos;
        this.articulos = articulos;
        this.almacenes = almacenes;
        this.usuarios = usuarios;
        this.bomService = bomService;
        this.inventoryService = inventoryService;
        this.mrpService = mrpService;
    }

    private static LocalDate hoy() {
        return LocalDate.now(ZONA_NEGOCIO);
    }

    // --- Consultas ---

    @Transactional(readOnly = true)
    public List<OrdenProduccionResponse> listar(EstadoOrdenProduccion estado) {
        LocalDate hoy = hoy();
        return ordenes.listarTodas().stream()
                .filter(o -> estado == null || o.getEstado() == estado)
                .map(o -> OrdenProduccionResponse.from(o, hoy))
                .toList();
    }

    @Transactional(readOnly = true)
    public DetalleResponse detalle(Long id) {
        OrdenProduccion orden = buscar(id);
        List<ConsumoResponse> lista = consumos.deOrden(id).stream().map(ProduccionService::aRespuesta).toList();
        return new DetalleResponse(OrdenProduccionResponse.from(orden, hoy()), lista);
    }

    /** Almacenes activos y artículos fabricados con lista de materiales activa, para los formularios. */
    @Transactional(readOnly = true)
    public ProduccionDtos.OpcionesResponse opciones() {
        Set<Long> conEstructura = bomService.articulosConEstructuraActiva();
        List<ProduccionDtos.ArticuloFabricable> fabricables = articulos.findAll().stream()
                .filter(a -> a.isActivo() && a.getOrigen() == OrigenArticulo.FABRICADO && conEstructura.contains(a.getId()))
                .sorted(java.util.Comparator.comparing(Articulo::getCodigo))
                .map(a -> new ProduccionDtos.ArticuloFabricable(a.getId(), a.getCodigo(), a.getDescripcion(),
                        a.getUnidadMedida() != null ? a.getUnidadMedida().getSimbolo() : null))
                .toList();
        List<ProduccionDtos.Opcion> activos = inventoryService.listAlmacenes().stream()
                .filter(a -> a.activo())
                .map(a -> new ProduccionDtos.Opcion(a.id(), a.nombre()))
                .toList();
        return new ProduccionDtos.OpcionesResponse(activos, fabricables);
    }

    // --- HU-30: generación ---

    public OrdenProduccionResponse crear(CrearOrdenRequest request, String email) {
        Articulo articulo = articulos.findWithUnidadById(request.articuloId())
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + request.articuloId()));
        validarFabricable(articulo, request.fechaInicio());
        validarFechas(request.fechaInicio(), request.fechaEntrega());
        OrdenProduccion orden = new OrdenProduccion(siguienteCodigo(), articulo, escala(request.cantidad()),
                request.fechaInicio(), request.fechaEntrega(), almacenOpcional(request.almacenComponentesId()),
                almacen(request.almacenDestinoId()));
        orden.setObservaciones(limpio(request.observaciones()));
        orden.setCreadoPor(nombre(email));
        orden.setBomId(bomService.estructuraVigente(articulo.getId(), request.fechaInicio())
                .map(EstructuraVigente::bomId).orElse(null));
        return OrdenProduccionResponse.from(ordenes.save(orden), hoy());
    }

    /** Órdenes planificadas de producción de la última corrida oficial que todavía no tienen orden real. */
    @Transactional(readOnly = true)
    public List<CandidataMrp> candidatasMrp() {
        List<OrdenPlanificadaResponse> planificadas = mrpService.ordenesOficialesVigentes(TipoOrdenMrp.PRODUCCION);
        Set<Long> convertidas = convertidas(planificadas.stream().map(OrdenPlanificadaResponse::id).toList());
        Map<Long, Boolean> conEstructura = new HashMap<>();
        return planificadas.stream()
                .filter(o -> !convertidas.contains(o.id()))
                .map(o -> new CandidataMrp(o.id(), o.corridaId(), o.articuloId(), o.articuloCodigo(),
                        o.articuloDescripcion(), o.cantidad(), o.fechaLiberacion(), o.fechaRequerida(),
                        o.semanaPeriodo(), o.estado(), conEstructura.computeIfAbsent(o.articuloId(),
                                id -> bomService.estructuraVigente(id, o.fechaLiberacion()).isPresent())))
                .toList();
    }

    /** Sp3-02: convierte órdenes planificadas en órdenes reales; las ya convertidas o sin BOM se informan aparte. */
    public ConversionResponse desdeMrp(DesdeMrpRequest request, String email) {
        Almacen componentes = almacenOpcional(request.almacenComponentesId());
        Almacen destino = almacen(request.almacenDestinoId());
        Set<Long> pedidas = new HashSet<>(request.ordenesPlanificadas());
        Set<Long> yaConvertidas = convertidas(pedidas);
        String quien = nombre(email);
        List<OrdenProduccionResponse> creadas = new ArrayList<>();
        List<String> omitidas = new ArrayList<>();
        List<Long> liberadas = new ArrayList<>();
        Set<Long> vigentes = new HashSet<>(mrpService.ordenesOficialesVigentes(TipoOrdenMrp.PRODUCCION).stream()
                .map(OrdenPlanificadaResponse::id).toList());
        for (OrdenPlanificadaResponse planificada : mrpService.ordenesPorIds(pedidas)) {
            String etiqueta = planificada.articuloCodigo() + " (semana " + planificada.semanaPeriodo() + ")";
            if (!"PRODUCCION".equals(planificada.tipoOrden())) {
                omitidas.add(etiqueta + ": es una orden de compra.");
                continue;
            }
            if (!vigentes.contains(planificada.id())) {
                omitidas.add(etiqueta + ": no es de la última corrida oficial.");
                continue;
            }
            if (yaConvertidas.contains(planificada.id())) {
                omitidas.add(etiqueta + ": ya tiene orden de producción.");
                continue;
            }
            Articulo articulo = articulos.findWithUnidadById(planificada.articuloId()).orElse(null);
            LocalDate inicio = planificada.fechaLiberacion();
            if (articulo == null || bomService.estructuraVigente(articulo.getId(), inicio).isEmpty()) {
                omitidas.add(etiqueta + ": no tiene una lista de materiales activa.");
                continue;
            }
            OrdenProduccion orden = new OrdenProduccion(siguienteCodigo(), articulo, escala(planificada.cantidad()),
                    inicio, planificada.fechaRequerida().isBefore(inicio) ? inicio : planificada.fechaRequerida(),
                    componentes, destino);
            orden.setOrdenPlanificadaId(planificada.id());
            orden.setCreadoPor(quien);
            orden.setObservaciones("Generada desde la corrida MRP, semana " + planificada.semanaPeriodo() + ".");
            orden.setBomId(bomService.estructuraVigente(articulo.getId(), inicio).map(EstructuraVigente::bomId)
                    .orElse(null));
            creadas.add(OrdenProduccionResponse.from(ordenes.saveAndFlush(orden), hoy()));
            liberadas.add(planificada.id());
        }
        if (pedidas.size() > creadas.size() + omitidas.size()) {
            omitidas.add((pedidas.size() - creadas.size() - omitidas.size()) + " órdenes no se encontraron.");
        }
        mrpService.marcarLiberadas(liberadas);
        return new ConversionResponse(creadas, omitidas);
    }

    // --- HU-31: liberación con disponibilidad ---

    @Transactional(readOnly = true)
    public DisponibilidadResponse disponibilidad(Long id) {
        return calcularDisponibilidad(buscar(id));
    }

    public OrdenProduccionResponse liberar(Long id, String email) {
        OrdenProduccion orden = buscar(id);
        if (orden.getEstado() != EstadoOrdenProduccion.PLANIFICADA) {
            throw new ConflictException("Solo se libera una orden planificada; " + orden.getCodigo() + " está "
                    + etiqueta(orden.getEstado()) + ".");
        }
        DisponibilidadResponse disponibilidad = calcularDisponibilidad(orden);
        if (!disponibilidad.completa()) {
            throw new ConflictException(disponibilidad.mensaje());
        }
        orden.liberar(nombre(email));
        return OrdenProduccionResponse.from(ordenes.save(orden), hoy());
    }

    private DisponibilidadResponse calcularDisponibilidad(OrdenProduccion orden) {
        EstructuraVigente estructura = estructura(orden);
        BigDecimal cantidad = orden.pendiente();
        List<ComponenteDisponibilidad> lista = new ArrayList<>();
        List<String> faltan = new ArrayList<>();
        for (ComponenteVigente c : estructura.componentes()) {
            BigDecimal requerido = teorica(c, cantidad);
            BigDecimal disponible = disponible(orden, c.articuloId());
            BigDecimal faltante = requerido.subtract(disponible).max(BigDecimal.ZERO);
            if (faltante.signum() > 0) {
                faltan.add(c.codigo() + " (faltan " + texto(faltante) + (c.unidad() != null ? " " + c.unidad() : "")
                        + ")");
            }
            lista.add(new ComponenteDisponibilidad(c.articuloId(), c.codigo(), c.descripcion(), c.unidad(),
                    requerido, disponible, faltante));
        }
        String donde = orden.getAlmacenComponentes() != null
                ? "en " + orden.getAlmacenComponentes().getNombre() : "en los almacenes";
        String mensaje = faltan.isEmpty()
                ? "Hay componentes para producir " + texto(cantidad) + " " + donde + "."
                : "No se puede liberar " + orden.getCodigo() + ": " + donde + " falta " + String.join(", ", faltan) + ".";
        return new DisponibilidadResponse(orden.getId(), orden.getCodigo(), cantidad,
                orden.getAlmacenComponentes() != null ? orden.getAlmacenComponentes().getNombre()
                        : ProduccionDtos.CUALQUIER_ALMACEN, faltan.isEmpty(), lista, mensaje);
    }

    // --- HU-32 y HU-33: cierre con consumo real ---

    public DetalleResponse cerrar(Long id, CierreRequest request, String email) {
        OrdenProduccion orden = buscar(id);
        if (orden.getEstado() != EstadoOrdenProduccion.LIBERADA && orden.getEstado() != EstadoOrdenProduccion.EN_PROCESO) {
            throw new ConflictException("Solo se registra producción de una orden liberada o en proceso; "
                    + orden.getCodigo() + " está " + etiqueta(orden.getEstado()) + ".");
        }
        BigDecimal producida = escala(request.cantidadProducida());
        if (producida.compareTo(orden.pendiente()) > 0) {
            throw new BadRequestException("Falta producir " + texto(orden.pendiente()) + "; no puedes registrar "
                    + texto(producida) + ".");
        }
        EstructuraVigente estructura = estructura(orden);
        Map<Long, BigDecimal> reales = new HashMap<>();
        Set<Long> componentes = new HashSet<>(estructura.componentes().stream().map(ComponenteVigente::articuloId).toList());
        for (ConsumoRealRequest consumo : request.consumos() == null ? List.<ConsumoRealRequest>of() : request.consumos()) {
            if (!componentes.contains(consumo.articuloId())) {
                throw new BadRequestException("El artículo " + consumo.articuloId()
                        + " no es componente de la lista de materiales de " + orden.getArticulo().getCodigo() + ".");
            }
            reales.put(consumo.articuloId(), escala(consumo.cantidadReal()));
        }
        String quien = nombre(email);
        String motivoSalida = "Consumo de la orden " + orden.getCodigo();
        for (ComponenteVigente c : estructura.componentes()) {
            BigDecimal estandar = escala(c.cantidadPorUnidad().multiply(producida));
            BigDecimal teorica = teorica(c, producida);
            BigDecimal real = reales.getOrDefault(c.articuloId(), teorica);
            if (real.signum() > 0) {
                sacarComponente(orden, c, real, motivoSalida, email);
            }
            consumos.save(new ConsumoProduccion(orden, articulos.getReferenceById(c.articuloId()), producida,
                    estandar, teorica, real, c.mermaPorcentaje(), quien));
        }
        inventoryService.registrarMovimientoInterno(new MovimientoInterno(orden.getArticulo().getId(),
                orden.getAlmacenDestino().getId(), TipoMovimiento.ENTRADA, producida,
                "Producción terminada de la orden " + orden.getCodigo(), email, OrigenMovimiento.PRODUCCION,
                orden.getCodigo()));
        orden.registrarProduccion(producida, request.definitivo(), quien);
        if (request.observaciones() != null && !request.observaciones().isBlank()) {
            orden.setObservaciones(limpio(request.observaciones()));
        }
        ordenes.save(orden);
        return detalle(orden.getId());
    }

    /**
     * Sp3-07: anular una orden sin producción. Si ya se produjo una parte, se cierra con lo producido: anularla
     * escondería lo que ya entró al almacén.
     */
    public OrdenProduccionResponse anular(Long id, AnularRequest request, String email) {
        OrdenProduccion orden = buscar(id);
        switch (orden.getEstado()) {
            case PLANIFICADA, LIBERADA -> orden.anular(limpio(request.motivo()), nombre(email));
            case EN_PROCESO -> {
                orden.cerrarSinCompletar(nombre(email));
                orden.setObservaciones(limpio("Cerrada sin completar: " + request.motivo().trim()));
            }
            default -> throw new ConflictException("La orden " + orden.getCodigo() + " ya está "
                    + etiqueta(orden.getEstado()) + ".");
        }
        return OrdenProduccionResponse.from(ordenes.save(orden), hoy());
    }

    /** HU-33: merma real contra la teórica, por componente, de los cierres del período. */
    @Transactional(readOnly = true)
    public ReporteMermasResponse mermas(LocalDate desde, LocalDate hasta) {
        LocalDate fin = hasta != null ? hasta : hoy();
        LocalDate inicio = desde != null ? desde : fin.minusDays(90);
        if (inicio.isAfter(fin)) {
            throw new BadRequestException("La fecha desde no puede ser posterior a la fecha hasta.");
        }
        Map<Long, List<ConsumoProduccion>> porArticulo = new LinkedHashMap<>();
        consumos.delPeriodo(inicio.atStartOfDay(ZONA_NEGOCIO).toInstant(),
                        fin.plusDays(1).atStartOfDay(ZONA_NEGOCIO).toInstant())
                .forEach(c -> porArticulo.computeIfAbsent(c.getArticulo().getId(), k -> new ArrayList<>()).add(c));
        List<MermaComponenteResponse> filas = new ArrayList<>();
        porArticulo.forEach((articuloId, lista) -> {
            Articulo a = lista.getFirst().getArticulo();
            BigDecimal estandar = suma(lista, ConsumoProduccion::getCantidadEstandar);
            BigDecimal teorica = suma(lista, ConsumoProduccion::getCantidadTeorica);
            BigDecimal real = suma(lista, ConsumoProduccion::getCantidadReal);
            BigDecimal mermaTeorica = porcentaje(teorica, estandar);
            BigDecimal mermaReal = porcentaje(real, estandar);
            int ordenesDistintas = (int) lista.stream().map(c -> c.getOrden().getId()).distinct().count();
            filas.add(new MermaComponenteResponse(articuloId, a.getCodigo(), a.getDescripcion(),
                    a.getUnidadMedida() != null ? a.getUnidadMedida().getSimbolo() : null, ordenesDistintas,
                    estandar, teorica, real, mermaTeorica, mermaReal, mermaReal.subtract(mermaTeorica)));
        });
        filas.sort((a, b) -> b.desvio().compareTo(a.desvio()));
        return new ReporteMermasResponse(inicio, fin, filas);
    }

    // --- Apoyo ---

    private OrdenProduccion buscar(Long id) {
        return ordenes.buscar(id).orElseThrow(() -> new NotFoundException("Orden de producción no encontrada: " + id));
    }

    /** HU-09: la versión con la que se creó la orden; si ya no existe, la que rige en su fecha de inicio. */
    private EstructuraVigente estructura(OrdenProduccion orden) {
        if (orden.getBomId() != null) {
            var guardada = bomService.estructuraDeVersion(orden.getBomId());
            if (guardada.isPresent()) {
                return guardada.get();
            }
        }
        return bomService.estructuraVigente(orden.getArticulo().getId(), orden.getFechaInicio())
                .orElseThrow(() -> new ConflictException(orden.getArticulo().getCodigo()
                        + " no tiene una lista de materiales activa: actívala en Estructuras (BOM)."));
    }

    private void validarFabricable(Articulo articulo, LocalDate fecha) {
        if (!articulo.isActivo()) {
            throw new ConflictException("El artículo " + articulo.getCodigo() + " está desactivado.");
        }
        if (articulo.getOrigen() != OrigenArticulo.FABRICADO) {
            throw new BadRequestException("Solo se fabrican artículos de origen Fabricado; " + articulo.getCodigo()
                    + " no lo es.");
        }
        if (bomService.estructuraVigente(articulo.getId(), fecha).isEmpty()) {
            throw new ConflictException(articulo.getCodigo()
                    + " no tiene una lista de materiales activa: actívala en Estructuras (BOM).");
        }
    }

    private static void validarFechas(LocalDate inicio, LocalDate entrega) {
        if (entrega.isBefore(inicio)) {
            throw new BadRequestException("La fecha de entrega no puede ser anterior a la de inicio.");
        }
    }

    private Almacen almacen(Long id) {
        inventoryService.almacenActivo(id);
        return almacenes.getReferenceById(id);
    }

    /** Sin almacén elegido, los componentes salen de cualquier almacén activo. */
    private Almacen almacenOpcional(Long id) {
        return id == null ? null : almacen(id);
    }

    private BigDecimal disponible(OrdenProduccion orden, Long articuloId) {
        return orden.getAlmacenComponentes() != null
                ? inventoryService.disponibleEnAlmacen(articuloId, orden.getAlmacenComponentes().getId())
                : inventoryService.disponibleTotal(articuloId);
    }

    /**
     * Saca un componente: del almacén de la orden o, si no tiene, de los almacenes activos empezando por el que más
     * tiene. Sin stock suficiente, el inventario rechaza el movimiento y la transacción entera se deshace.
     */
    private void sacarComponente(OrdenProduccion orden, ComponenteVigente c, BigDecimal cantidad, String motivo,
            String email) {
        if (orden.getAlmacenComponentes() != null) {
            inventoryService.registrarMovimientoInterno(new MovimientoInterno(c.articuloId(),
                    orden.getAlmacenComponentes().getId(), TipoMovimiento.SALIDA, cantidad, motivo, email,
                    OrigenMovimiento.PRODUCCION, orden.getCodigo()));
            return;
        }
        BigDecimal falta = cantidad;
        List<bo.edu.uagrm.nexomrp.inventory.InventoryDtos.StockResponse> saldos = new ArrayList<>(
                inventoryService.listSaldos(c.articuloId(), null));
        saldos.sort((a, b) -> b.cantidadDisponible().compareTo(a.cantidadDisponible()));
        for (var saldo : saldos) {
            if (falta.signum() <= 0) {
                break;
            }
            BigDecimal tomar = falta.min(saldo.cantidadDisponible());
            if (tomar.signum() <= 0) {
                continue;
            }
            inventoryService.registrarMovimientoInterno(new MovimientoInterno(c.articuloId(), saldo.idAlmacen(),
                    TipoMovimiento.SALIDA, tomar, motivo, email, OrigenMovimiento.PRODUCCION, orden.getCodigo()));
            falta = falta.subtract(tomar);
        }
        if (falta.signum() > 0) {
            throw new ConflictException("Stock insuficiente de " + c.codigo() + " para la orden " + orden.getCodigo()
                    + ": faltan " + texto(falta) + (c.unidad() != null ? " " + c.unidad() : "") + " en los almacenes.");
        }
    }

    private Set<Long> convertidas(java.util.Collection<Long> ids) {
        return ids.isEmpty() ? Set.of() : new HashSet<>(ordenes.planificadasConvertidas(ids));
    }

    /** OP-2026-0001, consecutivo por empresa y año. */
    private String siguienteCodigo() {
        String prefijo = "OP-" + hoy().getYear() + "-";
        long numero = ordenes.countByCodigoStartingWith(prefijo);
        String codigo;
        do {
            numero++;
            codigo = prefijo + String.format("%04d", numero);
        } while (ordenes.existsByCodigo(codigo));
        return codigo;
    }

    private String nombre(String email) {
        return usuarios.findByEmailIgnoreCase(email)
                .map(u -> (u.getNombre() + " " + u.getApellido()).trim())
                .orElse(email);
    }

    private static BigDecimal teorica(ComponenteVigente c, BigDecimal cantidad) {
        BigDecimal factor = BigDecimal.ONE.add(c.mermaPorcentaje().divide(CIEN, 6, RoundingMode.HALF_UP));
        return escala(c.cantidadPorUnidad().multiply(cantidad).multiply(factor));
    }

    private static BigDecimal escala(BigDecimal valor) {
        return valor.setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal suma(List<ConsumoProduccion> lista,
            java.util.function.Function<ConsumoProduccion, BigDecimal> campo) {
        return lista.stream().map(campo).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** (valor − estándar) / estándar, en porcentaje con dos decimales. */
    private static BigDecimal porcentaje(BigDecimal valor, BigDecimal estandar) {
        if (estandar.signum() == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return valor.subtract(estandar).multiply(CIEN).divide(estandar, 2, RoundingMode.HALF_UP);
    }

    private static ConsumoResponse aRespuesta(ConsumoProduccion c) {
        Articulo a = c.getArticulo();
        return new ConsumoResponse(a.getId(), a.getCodigo(), a.getDescripcion(),
                a.getUnidadMedida() != null ? a.getUnidadMedida().getSimbolo() : null, c.getCantidadProducida(),
                c.getCantidadEstandar(), c.getCantidadTeorica(), c.getCantidadReal(), c.getMermaTeorica(),
                porcentaje(c.getCantidadReal(), c.getCantidadEstandar()), c.getFecha(), c.getRegistradoPor());
    }

    private static String texto(BigDecimal valor) {
        return bo.edu.uagrm.nexomrp.common.Formato.numero(valor);
    }

    private static String limpio(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    static String etiqueta(EstadoOrdenProduccion estado) {
        return switch (estado) {
            case PLANIFICADA -> "planificada";
            case LIBERADA -> "liberada";
            case EN_PROCESO -> "en proceso";
            case CERRADA -> "cerrada";
            case ANULADA -> "anulada";
        };
    }
}
