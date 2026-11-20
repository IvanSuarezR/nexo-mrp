package bo.edu.uagrm.nexomrp.mrp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.bom.Bom;
import bo.edu.uagrm.nexomrp.bom.BomDetalle;
import bo.edu.uagrm.nexomrp.bom.BomDetalleRepository;
import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.bom.EstadoBom;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacion;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.PoliticaLote;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.demand.DemandaFirmePedido;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteService;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.EjecutarMrpRequest;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.MensajeExcepcionResponse;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.MrpCorridaResponse;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.MrpMatrizFilaResponse;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.OrdenPlanificadaResponse;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.PeggingFilaResponse;
import bo.edu.uagrm.nexomrp.notification.NotificacionService;
import bo.edu.uagrm.nexomrp.notification.SeveridadNotificacion;
import bo.edu.uagrm.nexomrp.settings.ParametroSistema;
import bo.edu.uagrm.nexomrp.settings.ParametroSistemaRepository;

@Service
@Transactional(readOnly = true)
public class MrpService {

    private static final DateTimeFormatter FECHA_MENSAJE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final MrpCorridaRepository corridaRepository;
    private final MrpMatrizPeriodoRepository matrizRepository;
    private final OrdenPlanificadaMrpRepository ordenRepository;
    private final MensajeExcepcionMrpRepository excepcionRepository;
    private final MrpPeggingRepository peggingRepository;
    private final PlanMaestroProduccionRepository mpsRepository;
    private final ArticuloRepository articuloRepository;
    private final ParametroPlanificacionRepository parametroPlanificacionRepository;
    private final StockRepository stockRepository;
    private final BomRepository bomRepository;
    private final BomDetalleRepository bomDetalleRepository;
    private final ParametroSistemaRepository parametroSistemaRepository;
    private final PedidoClienteService pedidoClienteService;
    private final NotificacionService notificacionService;
    private final bo.edu.uagrm.nexomrp.bom.BomService bomService;
    private bo.edu.uagrm.nexomrp.costos.CostoUnitarioService costoUnitarioService;

    @org.springframework.beans.factory.annotation.Autowired
    void setCostoUnitarioService(bo.edu.uagrm.nexomrp.costos.CostoUnitarioService costoUnitarioService) {
        this.costoUnitarioService = costoUnitarioService;
    }

    public MrpService(
            MrpCorridaRepository corridaRepository,
            MrpMatrizPeriodoRepository matrizRepository,
            OrdenPlanificadaMrpRepository ordenRepository,
            MensajeExcepcionMrpRepository excepcionRepository,
            MrpPeggingRepository peggingRepository,
            PlanMaestroProduccionRepository mpsRepository,
            ArticuloRepository articuloRepository,
            ParametroPlanificacionRepository parametroPlanificacionRepository,
            StockRepository stockRepository,
            BomRepository bomRepository,
            BomDetalleRepository bomDetalleRepository,
            ParametroSistemaRepository parametroSistemaRepository,
            PedidoClienteService pedidoClienteService,
            NotificacionService notificacionService,
            bo.edu.uagrm.nexomrp.bom.BomService bomService) {
        this.corridaRepository = corridaRepository;
        this.matrizRepository = matrizRepository;
        this.ordenRepository = ordenRepository;
        this.excepcionRepository = excepcionRepository;
        this.peggingRepository = peggingRepository;
        this.mpsRepository = mpsRepository;
        this.articuloRepository = articuloRepository;
        this.parametroPlanificacionRepository = parametroPlanificacionRepository;
        this.stockRepository = stockRepository;
        this.bomRepository = bomRepository;
        this.bomDetalleRepository = bomDetalleRepository;
        this.parametroSistemaRepository = parametroSistemaRepository;
        this.pedidoClienteService = pedidoClienteService;
        this.notificacionService = notificacionService;
        this.bomService = bomService;
    }

    private Long resolveTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
            throw new IllegalStateException("No se puede ejecutar MRP sin un contexto de tenant activo");
        }
        return TenantContext.requireTenantId();
    }

    public List<MrpCorridaResponse> listarCorridas() {
        Long empresaId = resolveTenantId();
        List<MrpCorrida> corridas = corridaRepository.findByEmpresaIdOrderByFechaEjecucionDesc(empresaId);
        List<MrpCorridaResponse> result = new ArrayList<>();
        for (MrpCorrida c : corridas) {
            long totalArticulos = matrizRepository.countArticulosByCorridaIdAndEmpresaId(c.getId(), empresaId);
            long totalOrdenes = ordenRepository.countByCorridaIdAndEmpresaId(c.getId(), empresaId);
            result.add(MrpCorridaResponse.from(c, (int) totalArticulos, (int) totalOrdenes));
        }
        return result;
    }

    public MrpCorridaResponse obtenerCorrida(Long id) {
        Long empresaId = resolveTenantId();
        MrpCorrida corrida = corridaRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + id));
        long totalArticulos = matrizRepository.countArticulosByCorridaIdAndEmpresaId(corrida.getId(), empresaId);
        long totalOrdenes = ordenRepository.countByCorridaIdAndEmpresaId(corrida.getId(), empresaId);
        return MrpCorridaResponse.from(corrida, (int) totalArticulos, (int) totalOrdenes);
    }

    public List<MrpMatrizFilaResponse> obtenerMatriz(Long corridaId, Long articuloId) {
        Long empresaId = resolveTenantId();
        corridaRepository.findByIdAndEmpresaId(corridaId, empresaId)
                .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + corridaId));

        List<MrpMatrizPeriodo> lista;
        if (articuloId != null) {
            lista = matrizRepository.findByCorridaIdAndArticuloIdWithArticulo(corridaId, articuloId, empresaId);
        } else {
            lista = matrizRepository.findByCorridaIdWithArticulo(corridaId, empresaId);
        }
        return lista.stream().map(MrpMatrizFilaResponse::from).toList();
    }

    public List<OrdenPlanificadaResponse> obtenerOrdenes(Long corridaId, String tipo, String estado) {
        Long empresaId = resolveTenantId();
        corridaRepository.findByIdAndEmpresaId(corridaId, empresaId)
                .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + corridaId));

        TipoOrdenMrp tipoEnum = null;
        if (tipo != null && !tipo.isBlank()) {
            try {
                tipoEnum = TipoOrdenMrp.valueOf(tipo.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
            }
        }

        EstadoOrdenMrp estadoEnum = null;
        if (estado != null && !estado.isBlank()) {
            try {
                estadoEnum = EstadoOrdenMrp.valueOf(estado.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
            }
        }

        return ordenRepository.findByCorridaIdAndFilters(corridaId, empresaId, tipoEnum, estadoEnum)
                .stream().map(OrdenPlanificadaResponse::from).toList();
    }

    /**
     * Sprint 3: órdenes de la última corrida OFICIAL completada, para convertirlas en órdenes de compra o de
     * producción. Una simulación nunca se convierte en una orden real.
     */
    @Transactional(readOnly = true)
    public List<OrdenPlanificadaResponse> ordenesOficialesVigentes(TipoOrdenMrp tipo) {
        Long empresaId = resolveTenantId();
        return corridaRepository.findFirstByEmpresaIdAndEstadoAndTipoOrderByFechaEjecucionDesc(
                        empresaId, EstadoCorrida.COMPLETADA, TipoCorrida.OFICIAL)
                .map(corrida -> ordenRepository.findByCorridaIdAndFilters(corrida.getId(), empresaId, tipo, null)
                        .stream()
                        .filter(o -> o.getEstado() != EstadoOrdenMrp.CANCELADA)
                        .map(OrdenPlanificadaResponse::from)
                        .toList())
                .orElse(List.of());
    }

    /** Las órdenes pedidas, de esta empresa; las que no existen se omiten. */
    @Transactional(readOnly = true)
    public List<OrdenPlanificadaResponse> ordenesPorIds(java.util.Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return ordenRepository.findAllById(ids).stream().map(OrdenPlanificadaResponse::from).toList();
    }

    /** Las órdenes convertidas en órdenes reales quedan liberadas (ya se ejecutan). */
    @Transactional
    public void marcarLiberadas(java.util.Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        ordenRepository.findAllById(ids).forEach(o -> o.setEstado(EstadoOrdenMrp.LIBERADA));
    }

    /**
     * HU-24: compara una corrida (normalmente una simulación) con otra (por defecto, la oficial vigente): órdenes,
     * cantidades, alertas y costo estimado de las órdenes de compra a precio de proveedor o costo de la BOM.
     */
    @Transactional(readOnly = true)
    public MrpDtos.ComparacionResponse compararCorridas(Long corridaId, Long contraId) {
        Long empresaId = resolveTenantId();
        MrpCorrida base = corridaRepository.findByIdAndEmpresaId(corridaId, empresaId)
                .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + corridaId));
        MrpCorrida contra = contraId != null
                ? corridaRepository.findByIdAndEmpresaId(contraId, empresaId)
                        .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + contraId))
                : corridaRepository.findFirstByEmpresaIdAndEstadoAndTipoOrderByFechaEjecucionDesc(empresaId,
                        EstadoCorrida.COMPLETADA, TipoCorrida.OFICIAL)
                        .orElseThrow(() -> new NotFoundException("No hay una corrida oficial para comparar."));
        if (base.getId().equals(contra.getId())) {
            throw new bo.edu.uagrm.nexomrp.common.BadRequestException("Elige dos corridas distintas para comparar.");
        }
        Map<Long, BigDecimal> costos = costoUnitarioService.costosUnitarios(empresaId);
        MrpDtos.ResumenCorrida resumenBase = resumir(base, empresaId, costos);
        MrpDtos.ResumenCorrida resumenContra = resumir(contra, empresaId, costos);
        Map<Long, BigDecimal[]> porArticulo = new HashMap<>();
        Map<Long, String[]> nombres = new HashMap<>();
        for (OrdenPlanificadaMrp o : ordenRepository.findByCorridaIdAndFilters(base.getId(), empresaId, null, null)) {
            porArticulo.computeIfAbsent(o.getArticulo().getId(), k -> new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO})[0] =
                    porArticulo.get(o.getArticulo().getId())[0].add(o.getCantidad());
            nombres.putIfAbsent(o.getArticulo().getId(), new String[] {o.getArticulo().getCodigo(),
                    o.getArticulo().getDescripcion(), o.getTipoOrden().name()});
        }
        for (OrdenPlanificadaMrp o : ordenRepository.findByCorridaIdAndFilters(contra.getId(), empresaId, null, null)) {
            porArticulo.computeIfAbsent(o.getArticulo().getId(), k -> new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO})[1] =
                    porArticulo.get(o.getArticulo().getId())[1].add(o.getCantidad());
            nombres.putIfAbsent(o.getArticulo().getId(), new String[] {o.getArticulo().getCodigo(),
                    o.getArticulo().getDescripcion(), o.getTipoOrden().name()});
        }
        List<MrpDtos.DiferenciaArticulo> diferencias = porArticulo.entrySet().stream()
                .filter(e -> e.getValue()[0].compareTo(e.getValue()[1]) != 0)
                .map(e -> {
                    String[] n = nombres.get(e.getKey());
                    BigDecimal diferencia = e.getValue()[0].subtract(e.getValue()[1]);
                    BigDecimal costo = costos.getOrDefault(e.getKey(), BigDecimal.ZERO);
                    return new MrpDtos.DiferenciaArticulo(e.getKey(), n[0], n[1], n[2], e.getValue()[0], e.getValue()[1],
                            diferencia, diferencia.multiply(costo).setScale(2, java.math.RoundingMode.HALF_UP));
                })
                .sorted(Comparator.comparing((MrpDtos.DiferenciaArticulo d) -> d.diferenciaCosto().abs()).reversed()
                        .thenComparing(d -> d.diferencia().abs(), Comparator.reverseOrder()))
                .limit(50)
                .toList();
        return new MrpDtos.ComparacionResponse(resumenBase, resumenContra, diferencias);
    }

    private MrpDtos.ResumenCorrida resumir(MrpCorrida corrida, Long empresaId, Map<Long, BigDecimal> costos) {
        List<OrdenPlanificadaMrp> ordenes = ordenRepository.findByCorridaIdAndFilters(corrida.getId(), empresaId, null, null);
        long compras = ordenes.stream().filter(o -> o.getTipoOrden() == TipoOrdenMrp.COMPRA).count();
        BigDecimal cantidad = ordenes.stream().map(OrdenPlanificadaMrp::getCantidad).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal costoCompras = ordenes.stream().filter(o -> o.getTipoOrden() == TipoOrdenMrp.COMPRA)
                .map(o -> o.getCantidad().multiply(costos.getOrDefault(o.getArticulo().getId(), BigDecimal.ZERO)))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, java.math.RoundingMode.HALF_UP);
        BigDecimal costoTotal = ordenes.stream()
                .map(o -> o.getCantidad().multiply(costos.getOrDefault(o.getArticulo().getId(), BigDecimal.ZERO)))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, java.math.RoundingMode.HALF_UP);
        List<MensajeExcepcionMrp> excepciones = excepcionRepository.findByCorridaIdOrderByFechaGeneracionAsc(corrida.getId(), empresaId);
        long vencidas = excepciones.stream().filter(e -> "LEAD_TIME_VENCIDO".equals(e.getTipoExcepcion())).count();
        return new MrpDtos.ResumenCorrida(corrida.getId(), corrida.getCodigo(), corrida.getTipo().name(),
                corrida.getFechaEjecucion(), ordenes.size(), compras, ordenes.size() - compras, cantidad,
                excepciones.size(), vencidas, costoCompras, costoTotal);
    }

    /** El Hibernate multi-tenant ya limita la orden a la empresa de la sesión: la de otra da 404. */
    @Transactional
    public OrdenPlanificadaResponse cambiarEstadoOrden(Long ordenId, EstadoOrdenMrp estado) {
        OrdenPlanificadaMrp orden = ordenRepository.findById(ordenId)
                .orElseThrow(() -> new NotFoundException("Orden planificada no encontrada: " + ordenId));
        orden.setEstado(estado);
        return OrdenPlanificadaResponse.from(ordenRepository.save(orden));
    }

    public List<MensajeExcepcionResponse> obtenerExcepciones(Long corridaId) {
        Long empresaId = resolveTenantId();
        corridaRepository.findByIdAndEmpresaId(corridaId, empresaId)
                .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + corridaId));
        return excepcionRepository.findByCorridaIdOrderByFechaGeneracionAsc(corridaId, empresaId)
                .stream().map(MensajeExcepcionResponse::from).toList();
    }

    /** Rastreo de origen (pegging) de una corrida, opcionalmente filtrado por artículo (HU-23). */
    public List<PeggingFilaResponse> obtenerPegging(Long corridaId, Long articuloId) {
        Long empresaId = resolveTenantId();
        corridaRepository.findByIdAndEmpresaId(corridaId, empresaId)
                .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + corridaId));
        List<MrpPegging> filas = peggingRepository.listarPorCorrida(
                corridaId, empresaId, articuloId != null ? articuloId : -1L);
        Map<Long, String> pedidos = pedidoClienteService.nombresDePedidos(filas.stream()
                .map(MrpPegging::getPedidoOrigenId).filter(Objects::nonNull).distinct().toList());
        return filas.stream()
                .map(fila -> PeggingFilaResponse.from(fila, pedidos.get(fila.getPedidoOrigenId())))
                .toList();
    }

    @Transactional
    public MrpCorridaResponse ejecutarMrp(EjecutarMrpRequest request) {
        Long empresaId = resolveTenantId();
        // HU-09: una versión programada cuya fecha ya llegó pasa a ser la activa antes de calcular.
        bomService.promoverProgramadas();

        String codigo = (request != null && request.codigo() != null && !request.codigo().isBlank())
                ? request.codigo().trim()
                : "MRP-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(java.time.ZoneId.of("America/La_Paz")).format(Instant.now());

        TipoCorrida tipo = (request != null && "SIMULACION".equalsIgnoreCase(request.tipo()))
                ? TipoCorrida.SIMULACION
                : TipoCorrida.OFICIAL;

        String observaciones = request != null ? request.observaciones() : null;

        MrpCorrida corrida = new MrpCorrida(empresaId, codigo, tipo, EstadoCorrida.EN_PROCESO, observaciones);
        corrida = corridaRepository.save(corrida);

        // 1. Obtener Horizonte Temporal (parametro_sistema)
        int horizonteSemanas = 12;
        ParametroSistema param = parametroSistemaRepository.findAll().stream().findFirst().orElse(null);
        if (param != null && param.getHorizonteSemanas() != null && param.getHorizonteSemanas() > 0) {
            horizonteSemanas = param.getHorizonteSemanas();
        }

        // 2. Construir periodos semanales del horizonte (ISO)
        LocalDate hoy = LocalDate.now();
        WeekFields weekFields = WeekFields.ISO;
        LocalDate lunesBase = hoy.with(weekFields.dayOfWeek(), 1);

        List<PeriodoSemanal> periodos = new ArrayList<>();
        for (int i = 0; i < horizonteSemanas; i++) {
            LocalDate inicioSemana = lunesBase.plusWeeks(i);
            int sem = inicioSemana.get(weekFields.weekOfWeekBasedYear());
            int anio = inicioSemana.get(weekFields.weekBasedYear());
            periodos.add(new PeriodoSemanal(i, sem, anio, inicioSemana));
        }

        // 3. Obtener artículos ordenados por low_level_code ASC, id ASC
        List<Articulo> articulos = articuloRepository.findAllWithUnidad();
        articulos.sort(Comparator.comparing(Articulo::getLowLevelCode).thenComparing(Articulo::getId));

        // 4. Cargar MPS para artículos Nivel 0 dentro del horizonte.
        //    El horizonte puede cruzar el fin de año (p. ej. semanas 43/2026 … 02/2027), así que un
        //    único BETWEEN minSemana..maxSemana se invertiría y no devolvería nada. Se consulta por
        //    año, usando el rango real de semanas de cada año presente en el horizonte.
        Map<Integer, List<PeriodoSemanal>> periodosPorAnio = new LinkedHashMap<>();
        for (PeriodoSemanal periodo : periodos) {
            periodosPorAnio.computeIfAbsent(periodo.anio(), k -> new ArrayList<>()).add(periodo);
        }
        List<PlanMaestroProduccion> mpsList = new ArrayList<>();
        for (Map.Entry<Integer, List<PeriodoSemanal>> entry : periodosPorAnio.entrySet()) {
            int minSemana = entry.getValue().stream().mapToInt(PeriodoSemanal::semana).min().orElse(0);
            int maxSemana = entry.getValue().stream().mapToInt(PeriodoSemanal::semana).max().orElse(0);
            mpsList.addAll(mpsRepository.findByEmpresaIdAndAnioAndSemanaBetween(
                    empresaId, entry.getKey(), minSemana, maxSemana));
        }

        // Mapa MPS: articuloId -> (semana_anio -> cantidad)
        Map<Long, Map<String, BigDecimal>> mpsMap = new HashMap<>();
        for (PlanMaestroProduccion mps : mpsList) {
            String key = mps.getSemanaPeriodo() + "_" + mps.getAnio();
            mpsMap.computeIfAbsent(mps.getArticulo().getId(), k -> new HashMap<>())
                    .put(key, mps.getCantidadMpsFinal());
        }

        // 5. Cargar stocks disponibles actuales por artículo
        Map<Long, BigDecimal> stockInicialMap = new HashMap<>();
        for (Articulo a : articulos) {
            List<Stock> stocks = stockRepository.findByArticuloId(a.getId());
            BigDecimal disp = stocks.stream()
                    .map(Stock::getCantidadDisponible)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            stockInicialMap.put(a.getId(), disp);
        }

        // 6. Mapa para acumular Necesidades Brutas derivadas de explosión:
        // articuloId -> [semanaIndex -> cantidad]
        Map<Long, BigDecimal[]> necesidadesBrutasExplosion = new HashMap<>();
        for (Articulo a : articulos) {
            BigDecimal[] arr = new BigDecimal[horizonteSemanas];
            for (int i = 0; i < horizonteSemanas; i++) {
                arr[i] = BigDecimal.ZERO;
            }
            necesidadesBrutasExplosion.put(a.getId(), arr);
        }

        List<MrpMatrizPeriodo> matricesAGuardar = new ArrayList<>();
        List<OrdenPlanificadaMrp> ordenesAGuardar = new ArrayList<>();
        List<MensajeExcepcionMrp> excepcionesAGuardar = new ArrayList<>();

        // 7. Bucle principal de cálculo por artículo (low_level_code ASC)
        for (Articulo articulo : articulos) {
            Long artId = articulo.getId();
            ParametroPlanificacion planParams = parametroPlanificacionRepository
                    .findWithArticuloByArticuloId(artId).orElse(null);

            BigDecimal ss = (planParams != null && planParams.getStockSeguridad() != null)
                    ? planParams.getStockSeguridad()
                    : BigDecimal.ZERO;

            PoliticaLote politica = (planParams != null && planParams.getPoliticaLote() != null)
                    ? planParams.getPoliticaLote()
                    : PoliticaLote.LOTE_A_LOTE;

            BigDecimal loteMin = (planParams != null && planParams.getLoteMinimo() != null)
                    ? planParams.getLoteMinimo()
                    : BigDecimal.ONE;

            BigDecimal loteMult = (planParams != null && planParams.getLoteMultiplo() != null)
                    ? planParams.getLoteMultiplo()
                    : BigDecimal.ONE;

            int periodosPoq = (planParams != null && planParams.getPeriodosPoq() != null && planParams.getPeriodosPoq() > 0)
                    ? planParams.getPeriodosPoq()
                    : 2;

            int leadTimeDias = (articulo.getLeadTime() != null) ? articulo.getLeadTime() : 0;

            // Arrays para las 6 filas
            BigDecimal[] nb = new BigDecimal[horizonteSemanas];
            BigDecimal[] rp = new BigDecimal[horizonteSemanas];
            BigDecimal[] ip = new BigDecimal[horizonteSemanas];
            BigDecimal[] nn = new BigDecimal[horizonteSemanas];
            BigDecimal[] rop = new BigDecimal[horizonteSemanas];
            BigDecimal[] lop = new BigDecimal[horizonteSemanas];

            for (int t = 0; t < horizonteSemanas; t++) {
                rp[t] = BigDecimal.ZERO; // Recepciones programadas iniciales
                lop[t] = BigDecimal.ZERO;

                PeriodoSemanal p = periodos.get(t);
                String semKey = p.semana() + "_" + p.anio();
                BigDecimal bruta = BigDecimal.ZERO;
                if (articulo.getLowLevelCode() == 0) {
                    Map<String, BigDecimal> artMps = mpsMap.get(artId);
                    if (artMps != null && artMps.containsKey(semKey)) {
                        bruta = artMps.get(semKey);
                    }
                }
                BigDecimal brutaExplosion = necesidadesBrutasExplosion.get(artId)[t];
                if (brutaExplosion != null) {
                    bruta = bruta.add(brutaExplosion);
                }
                nb[t] = bruta;
            }

            // Un fantasma no se planifica: sin stock, lote, stock de seguridad ni plazo propios, su
            // necesidad bruta pasa en el mismo período a sus componentes. No deja órdenes ni matriz.
            if (articulo.getOrigen() == OrigenArticulo.FANTASMA) {
                Bom bomFantasma = bomRepository.findByArticuloIdAndEstado(artId, EstadoBom.ACTIVO).orElse(null);
                if (bomFantasma != null) {
                    explotarHaciaComponentes(bomFantasma, nb, necesidadesBrutasExplosion);
                } else {
                    registrarFantasmaSinEstructura(empresaId, corrida, articulo, nb, excepcionesAGuardar);
                }
                continue;
            }

            BigDecimal ipPrevio = stockInicialMap.getOrDefault(artId, BigDecimal.ZERO);

            for (int t = 0; t < horizonteSemanas; t++) {
                PeriodoSemanal p = periodos.get(t);
                BigDecimal bruta = nb[t];
                BigDecimal recepciones = rp[t];
                BigDecimal disp = ipPrevio.add(recepciones);

                // Paso 4: Necesidad Neta (NN_t)
                // Déficit = NB_t + SS - Disp_t
                BigDecimal deficit = bruta.add(ss).subtract(disp);
                BigDecimal neta = deficit.compareTo(BigDecimal.ZERO) > 0 ? deficit : BigDecimal.ZERO;
                nn[t] = neta;

                // Paso 5: Dimensionamiento de Lote (ROP_t / Q_t)
                BigDecimal ordenQ = BigDecimal.ZERO;
                if (neta.compareTo(BigDecimal.ZERO) > 0) {
                    ordenQ = dimensionarLote(t, neta, politica, loteMin, loteMult, periodosPoq, nb, rp, horizonteSemanas);
                }
                rop[t] = ordenQ;

                // Paso 6: Inventario Proyectado Final (IP_t = Disp_t + Q_t - NB_t)
                BigDecimal ipFinal = disp.add(ordenQ).subtract(bruta);
                ip[t] = ipFinal;
                ipPrevio = ipFinal; // Para la siguiente semana

                // Paso 7: Desfase por Lead Time y Liberación de Órdenes (LOP)
                if (ordenQ.compareTo(BigDecimal.ZERO) > 0) {
                    LocalDate fechaRequerida = p.fechaInicio();
                    LocalDate fechaLiberacion = fechaRequerida.minusDays(leadTimeDias);

                    // Determinar semana donde cae la liberación
                    long diffDias = ChronoUnit.DAYS.between(lunesBase, fechaLiberacion);
                    int tLib = (int) Math.floor((double) diffDias / 7.0);

                    if (tLib >= 0 && tLib < horizonteSemanas) {
                        lop[tLib] = lop[tLib].add(ordenQ);
                    } else if (tLib < 0) {
                        // Fecha en el pasado o antes del horizonte: ubicar en la primera semana
                        lop[0] = lop[0].add(ordenQ);
                    }

                    // Excepción si fecha de liberación es anterior a hoy
                    if (fechaLiberacion.isBefore(hoy)) {
                        excepcionesAGuardar.add(new MensajeExcepcionMrp(
                                empresaId,
                                corrida,
                                articulo,
                                "LEAD_TIME_VENCIDO",
                                "El requerimiento para el artículo " + articulo.getCodigo()
                                        + " en la semana " + p.semana() + " requiere liberación el " + FECHA_MENSAJE.format(fechaLiberacion)
                                        + ", fecha vencida respecto a hoy (" + FECHA_MENSAJE.format(hoy) + ")."
                        ));
                    }

                    // Generar orden planificada
                    TipoOrdenMrp tipoOrden = (articulo.getOrigen() == OrigenArticulo.FABRICADO)
                            ? TipoOrdenMrp.PRODUCCION
                            : TipoOrdenMrp.COMPRA;

                    ordenesAGuardar.add(new OrdenPlanificadaMrp(
                            corrida,
                            empresaId,
                            articulo,
                            tipoOrden,
                            ordenQ,
                            fechaRequerida,
                            fechaLiberacion,
                            p.semana()
                    ));
                }
            }

            // Guardar registros de la matriz para este artículo
            for (int t = 0; t < horizonteSemanas; t++) {
                PeriodoSemanal p = periodos.get(t);
                MrpMatrizPeriodo matriz = new MrpMatrizPeriodo(corrida, articulo, p.semana(), p.anio());
                matriz.setNecesidadesBrutas(nb[t]);
                matriz.setRecepcionesProgramadas(rp[t]);
                matriz.setInventarioProyectado(ip[t]);
                matriz.setNecesidadesNetas(nn[t]);
                matriz.setRecepcionOrdenesPlanificadas(rop[t]);
                matriz.setLiberacionOrdenes(lop[t]);
                matricesAGuardar.add(matriz);
            }

            // Paso 8: Explosión hacia abajo si el artículo tiene BOM activo
            // Las liberaciones LOP del artículo generan Necesidades Brutas en sus componentes
            // HU-09 (Sp3-25): cada semana explota con la versión de la BOM que rige ese lunes; una versión programada
            // entra desde su fecha y las semanas anteriores siguen con la activa.
            List<Bom> versiones = bomService.versionesQueRigen(artId);
            if (versiones.size() == 1) {
                explotarHaciaComponentes(versiones.getFirst(), lop, necesidadesBrutasExplosion);
            } else if (versiones.size() > 1) {
                explotarPorVersiones(versiones, lop, lunesBase, necesidadesBrutasExplosion);
            }
        }

        // Persistir matrices, órdenes y excepciones
        matrizRepository.saveAll(matricesAGuardar);
        List<OrdenPlanificadaMrp> ordenesPersistidas = ordenRepository.saveAll(ordenesAGuardar);
        if (!excepcionesAGuardar.isEmpty()) {
            // HU-42: cada mensaje de excepción se notifica a administradores y planificadores.
            for (MensajeExcepcionMrp excepcion : excepcionRepository.saveAll(excepcionesAGuardar)) {
                notificacionService.registrarExcepcionMrp(
                        String.valueOf(corrida.getId()),
                        String.valueOf(excepcion.getId()),
                        SeveridadNotificacion.ADVERTENCIA,
                        "Excepción MRP: " + excepcion.getArticulo().getCodigo(),
                        excepcion.getDescripcion(),
                        excepcion.getArticulo(),
                        "/mrp/ejecucion");
            }
        }

        // HU-46: un solo aviso por corrida oficial (en la lista y en el teléfono); una simulación no avisa a nadie.
        if (corrida.getTipo() == TipoCorrida.OFICIAL && !excepcionesAGuardar.isEmpty()) {
            int vencidas = (int) excepcionesAGuardar.stream()
                    .filter(e -> "LEAD_TIME_VENCIDO".equals(e.getTipoExcepcion())).count();
            notificacionService.notificarCorridaMrp(corrida.getId(), corrida.getCodigo(),
                    excepcionesAGuardar.size(), vencidas);
        }

        // HU-23: pegging como pasada posterior sobre las órdenes ya persistidas.
        generarPegging(periodos, lunesBase, horizonteSemanas, articulos, mpsMap, ordenesPersistidas);

        corrida.setEstado(EstadoCorrida.COMPLETADA);
        corrida = corridaRepository.save(corrida);

        // Igual que al consultar la corrida: se cuentan los artículos con filas en la matriz.
        int articulosPlanificados = (int) articulos.stream()
                .filter(articulo -> articulo.getOrigen() != OrigenArticulo.FANTASMA)
                .count();
        return MrpCorridaResponse.from(corrida, articulosPlanificados, ordenesAGuardar.size());
    }

    /** Reparte las liberaciones de cada semana entre las versiones de la BOM según cuál rige ese lunes. */
    private void explotarPorVersiones(List<Bom> versiones, BigDecimal[] demanda, LocalDate lunesBase,
            Map<Long, BigDecimal[]> necesidadesBrutasExplosion) {
        Map<Long, BigDecimal[]> porVersion = new HashMap<>();
        Bom activa = versiones.stream().filter(b -> b.getEstado() == EstadoBom.ACTIVO).findFirst()
                .orElse(versiones.getFirst());
        for (int t = 0; t < demanda.length; t++) {
            LocalDate lunes = lunesBase.plusWeeks(t);
            Bom rige = versiones.stream().filter(b -> b.rigeEl(lunes))
                    .max(java.util.Comparator.comparing(b -> b.getVigenteDesde() != null ? b.getVigenteDesde() : b.getFecha()))
                    .orElse(activa);
            BigDecimal[] parte = porVersion.computeIfAbsent(rige.getId(), k -> {
                BigDecimal[] ceros = new BigDecimal[demanda.length];
                java.util.Arrays.fill(ceros, BigDecimal.ZERO);
                return ceros;
            });
            parte[t] = demanda[t];
        }
        for (Bom version : versiones) {
            BigDecimal[] parte = porVersion.get(version.getId());
            if (parte != null) {
                explotarHaciaComponentes(version, parte, necesidadesBrutasExplosion);
            }
        }
    }

    /** Suma la demanda por período de un artículo a las necesidades brutas de los componentes de su BOM. */
    private void explotarHaciaComponentes(
            Bom bom,
            BigDecimal[] demanda,
            Map<Long, BigDecimal[]> necesidadesBrutasExplosion) {
        List<BomDetalle> componentes = bomDetalleRepository.findWithComponenteByBomId(bom.getId());
        for (BomDetalle det : componentes) {
            BigDecimal[] nbComp = necesidadesBrutasExplosion.get(det.getComponente().getId());
            if (nbComp != null) {
                BigDecimal porUnidad = det.getCantidad().multiply(factorMerma(det));
                for (int t = 0; t < demanda.length; t++) {
                    if (demanda[t].compareTo(BigDecimal.ZERO) > 0) {
                        nbComp[t] = nbComp[t].add(demanda[t].multiply(porUnidad));
                    }
                }
            }
        }
    }

    private BigDecimal factorMerma(BomDetalle detalle) {
        return BigDecimal.ONE.add(detalle.getMerma().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
    }

    /** Sin BOM activo, la necesidad de un fantasma no llega a nadie: se avisa en vez de perderla en silencio. */
    private void registrarFantasmaSinEstructura(
            Long empresaId,
            MrpCorrida corrida,
            Articulo fantasma,
            BigDecimal[] nb,
            List<MensajeExcepcionMrp> excepciones) {
        BigDecimal necesidad = BigDecimal.ZERO;
        for (BigDecimal bruta : nb) {
            necesidad = necesidad.add(bruta);
        }
        if (necesidad.signum() > 0) {
            excepciones.add(new MensajeExcepcionMrp(
                    empresaId,
                    corrida,
                    fantasma,
                    "FANTASMA_SIN_ESTRUCTURA",
                    "El artículo fantasma " + fantasma.getCodigo() + " tiene una necesidad de "
                            + necesidad.setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
                            + " en el horizonte, pero no tiene una estructura (BOM) activa: esa necesidad no"
                            + " llega a ningún componente."
            ));
        }
    }

    /**
     * HU-23: rastreo de origen (pegging). Pasada posterior sobre las órdenes ya persistidas.
     *
     * <p>Registra, para cada orden planificada, qué artículo padre y qué pedido de cliente originan
     * el requerimiento. En el nivel 0 el origen son los pedidos firmes del período (el remanente es
     * pronóstico y queda sin pedido); en los niveles inferiores se hereda el origen de las órdenes
     * del padre y se registra el artículo padre. Es una aproximación <em>agregada</em>: conserva la
     * cadena pedido → producto terminado → componentes, sin desagregar por número de orden padre.
     * Un fantasma no tiene órdenes ni filas de pegging: sus orígenes pasan a sus componentes.</p>
     */
    private void generarPegging(
            List<PeriodoSemanal> periodos,
            LocalDate lunesBase,
            int horizonteSemanas,
            List<Articulo> articulos,
            Map<Long, Map<String, BigDecimal>> mpsMap,
            List<OrdenPlanificadaMrp> ordenes) {
        if (ordenes.isEmpty()) {
            return;
        }
        LocalDate finHorizonte = lunesBase.plusWeeks(horizonteSemanas).minusDays(1);
        List<DemandaFirmePedido> demandaFirme =
                pedidoClienteService.demandaFirmeDetallada(lunesBase, finHorizonte);

        Map<Long, List<OrdenPlanificadaMrp>> ordenesPorArticulo = new HashMap<>();
        for (OrdenPlanificadaMrp orden : ordenes) {
            ordenesPorArticulo.computeIfAbsent(orden.getArticulo().getId(), k -> new ArrayList<>())
                    .add(orden);
        }

        // Orígenes por artículo y semana: quién demanda ese requerimiento.
        Map<Long, Map<Integer, List<Origen>>> origenes = new HashMap<>();

        // Nivel 0: pedidos firmes del período + remanente de pronóstico (sin pedido).
        for (Articulo articulo : articulos) {
            if (articulo.getLowLevelCode() == null || articulo.getLowLevelCode() != 0) {
                continue;
            }
            Map<String, BigDecimal> mpsArticulo = mpsMap.getOrDefault(articulo.getId(), Map.of());
            for (PeriodoSemanal periodo : periodos) {
                BigDecimal cantidadMps = mpsArticulo.getOrDefault(
                        periodo.semana() + "_" + periodo.anio(), BigDecimal.ZERO);
                if (cantidadMps.signum() <= 0) {
                    continue;
                }
                List<Origen> lista = new ArrayList<>();
                BigDecimal cubierto = BigDecimal.ZERO;
                for (DemandaFirmePedido demanda : demandaFirme) {
                    if (demanda.idArticulo().equals(articulo.getId())
                            && demanda.anio() == periodo.anio()
                            && demanda.semana() == periodo.semana()) {
                        lista.add(new Origen(demanda.idPedido(), null, demanda.cantidad()));
                        cubierto = cubierto.add(demanda.cantidad());
                    }
                }
                if (cubierto.compareTo(cantidadMps) > 0) {
                    lista = recortarOrigenes(lista, cantidadMps);
                } else if (cantidadMps.compareTo(cubierto) > 0) {
                    lista.add(new Origen(null, null, cantidadMps.subtract(cubierto)));
                }
                if (!lista.isEmpty()) {
                    origenes.computeIfAbsent(articulo.getId(), k -> new HashMap<>())
                            .put(periodo.semana(), lista);
                }
            }
        }

        List<MrpPegging> peggingAGuardar = new ArrayList<>();

        // 'articulos' viene ordenado por low_level_code ASC: los padres se procesan antes que los hijos.
        for (Articulo articulo : articulos) {
            if (articulo.getOrigen() == OrigenArticulo.FANTASMA) {
                pasarOrigenesDeFantasma(articulo, origenes);
                continue;
            }
            List<OrdenPlanificadaMrp> ordenesArticulo = ordenesPorArticulo.get(articulo.getId());
            if (ordenesArticulo == null || ordenesArticulo.isEmpty()) {
                continue;
            }
            Map<Integer, List<Origen>> origenesArticulo =
                    origenes.getOrDefault(articulo.getId(), Map.of());

            Map<Long, List<Origen>> origenesPorOrden = new HashMap<>();
            for (OrdenPlanificadaMrp orden : ordenesArticulo) {
                List<Origen> candidatos = origenesArticulo.getOrDefault(
                        orden.getSemanaPeriodo(), List.of());
                List<Origen> asignados = new ArrayList<>();
                BigDecimal restante = orden.getCantidad();
                for (Origen origen : candidatos) {
                    if (restante.signum() <= 0) {
                        break;
                    }
                    BigDecimal asignado = origen.cantidad().min(restante);
                    if (asignado.signum() > 0) {
                        asignados.add(new Origen(origen.pedidoId(), origen.articuloPadre(), asignado));
                        restante = restante.subtract(asignado);
                    }
                }
                if (restante.signum() > 0) {
                    asignados.add(new Origen(null, padreDe(candidatos), restante));
                }
                origenesPorOrden.put(orden.getId(), asignados);
                for (Origen origen : asignados) {
                    if (origen.pedidoId() != null || origen.articuloPadre() != null) {
                        peggingAGuardar.add(new MrpPegging(
                                orden, origen.pedidoId(), origen.articuloPadre(), origen.cantidad()));
                    }
                }
            }

            // Explosión: las liberaciones de estas órdenes originan los requerimientos de los hijos.
            Bom bomActivo = bomRepository.findByArticuloIdAndEstado(articulo.getId(), EstadoBom.ACTIVO)
                    .orElse(null);
            if (bomActivo == null) {
                continue;
            }
            List<BomDetalle> componentes =
                    bomDetalleRepository.findWithComponenteByBomId(bomActivo.getId());
            for (OrdenPlanificadaMrp orden : ordenesArticulo) {
                BigDecimal totalOrden = orden.getCantidad();
                if (totalOrden == null || totalOrden.signum() <= 0) {
                    continue;
                }
                int tLib = indexLiberacion(lunesBase, orden.getFechaLiberacion(), horizonteSemanas);
                Integer semanaRequerida = periodos.get(tLib).semana();
                List<Origen> origenesOrden = origenesPorOrden.getOrDefault(orden.getId(), List.of());
                for (BomDetalle detalle : componentes) {
                    BigDecimal requerimiento = totalOrden
                            .multiply(detalle.getCantidad())
                            .multiply(factorMerma(detalle));
                    if (requerimiento.signum() <= 0) {
                        continue;
                    }
                    List<Origen> destino = origenes
                            .computeIfAbsent(detalle.getComponente().getId(), k -> new HashMap<>())
                            .computeIfAbsent(semanaRequerida, k -> new ArrayList<>());
                    if (origenesOrden.isEmpty()) {
                        destino.add(new Origen(null, articulo, requerimiento));
                        continue;
                    }
                    BigDecimal cubierto = BigDecimal.ZERO;
                    for (int i = 0; i < origenesOrden.size(); i++) {
                        Origen origen = origenesOrden.get(i);
                        BigDecimal asignado = (i == origenesOrden.size() - 1)
                                ? requerimiento.subtract(cubierto)
                                : origen.cantidad().multiply(requerimiento)
                                        .divide(totalOrden, 4, RoundingMode.HALF_UP);
                        cubierto = cubierto.add(asignado);
                        if (asignado.signum() > 0) {
                            destino.add(new Origen(origen.pedidoId(), articulo, asignado));
                        }
                    }
                }
            }
        }

        if (!peggingAGuardar.isEmpty()) {
            peggingRepository.saveAll(peggingAGuardar);
        }
    }

    /**
     * Pasa en la misma semana los orígenes de un fantasma a sus componentes. El padre registrado sigue
     * siendo el artículo que lo usa (el fantasma solo si está en el nivel superior), porque un fantasma
     * no tiene filas de pegging y la cadena pedido → producto → componente se cortaría en él.
     */
    private void pasarOrigenesDeFantasma(Articulo fantasma, Map<Long, Map<Integer, List<Origen>>> origenes) {
        Map<Integer, List<Origen>> origenesFantasma = origenes.get(fantasma.getId());
        if (origenesFantasma == null) {
            return;
        }
        Bom bomActivo = bomRepository.findByArticuloIdAndEstado(fantasma.getId(), EstadoBom.ACTIVO).orElse(null);
        if (bomActivo == null) {
            return;
        }
        for (BomDetalle detalle : bomDetalleRepository.findWithComponenteByBomId(bomActivo.getId())) {
            BigDecimal porUnidad = detalle.getCantidad().multiply(factorMerma(detalle));
            Map<Integer, List<Origen>> origenesComponente =
                    origenes.computeIfAbsent(detalle.getComponente().getId(), k -> new HashMap<>());
            for (Map.Entry<Integer, List<Origen>> semana : origenesFantasma.entrySet()) {
                List<Origen> destino = origenesComponente.computeIfAbsent(semana.getKey(), k -> new ArrayList<>());
                for (Origen origen : semana.getValue()) {
                    BigDecimal requerimiento = origen.cantidad().multiply(porUnidad);
                    if (requerimiento.signum() > 0) {
                        Articulo padre = origen.articuloPadre() != null ? origen.articuloPadre() : fantasma;
                        destino.add(new Origen(origen.pedidoId(), padre, requerimiento));
                    }
                }
            }
        }
    }

    /** Índice de período (0..horizonte-1) donde cae la liberación de una orden. */
    private int indexLiberacion(LocalDate lunesBase, LocalDate fechaLiberacion, int horizonteSemanas) {
        long diffDias = ChronoUnit.DAYS.between(lunesBase, fechaLiberacion);
        int indice = (int) Math.floor((double) diffDias / 7.0);
        if (indice < 0) {
            return 0;
        }
        return Math.min(indice, horizonteSemanas - 1);
    }

    /** Recorta proporcionalmente una lista de orígenes a la cantidad realmente demandada. */
    private List<Origen> recortarOrigenes(List<Origen> origenes, BigDecimal limite) {
        BigDecimal total = origenes.stream().map(Origen::cantidad)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() <= 0) {
            return new ArrayList<>();
        }
        List<Origen> resultado = new ArrayList<>();
        for (Origen origen : origenes) {
            BigDecimal asignado = origen.cantidad().multiply(limite)
                    .divide(total, 4, RoundingMode.HALF_UP);
            if (asignado.signum() > 0) {
                resultado.add(new Origen(origen.pedidoId(), origen.articuloPadre(), asignado));
            }
        }
        return resultado;
    }

    private Articulo padreDe(List<Origen> origenes) {
        for (Origen origen : origenes) {
            if (origen.articuloPadre() != null) {
                return origen.articuloPadre();
            }
        }
        return null;
    }

    private boolean iValidIndex(int t, int size) {
        return t < size;
    }

    private BigDecimal dimensionarLote(
            int t,
            BigDecimal neta,
            PoliticaLote politica,
            BigDecimal loteMin,
            BigDecimal loteMult,
            int periodosPoq,
            BigDecimal[] nb,
            BigDecimal[] rp,
            int horizonteSemanas) {

        if (politica == PoliticaLote.CANTIDAD_FIJA) {
            BigDecimal base = neta.max(loteMin != null && loteMin.compareTo(BigDecimal.ZERO) > 0 ? loteMin : BigDecimal.ONE);
            if (loteMult != null && loteMult.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal division = base.divide(loteMult, 0, RoundingMode.CEILING);
                return division.multiply(loteMult);
            }
            return base;
        }

        if (politica == PoliticaLote.POQ) {
            BigDecimal sumaPoq = neta;
            int finVentana = Math.min(t + periodosPoq - 1, horizonteSemanas - 1);
            for (int k = t + 1; k <= finVentana; k++) {
                BigDecimal recepcion = (rp != null && k < rp.length && rp[k] != null) ? rp[k] : BigDecimal.ZERO;
                BigDecimal demandaFutura = nb[k].subtract(recepcion);
                if (demandaFutura.compareTo(BigDecimal.ZERO) > 0) {
                    sumaPoq = sumaPoq.add(demandaFutura);
                }
            }
            return sumaPoq;
        }

        // Por defecto: LOTE_A_LOTE
        return neta;
    }

    private record PeriodoSemanal(int index, int semana, int anio, LocalDate fechaInicio) {
    }

    /** Origen agregado de un requerimiento: pedido de cliente y artículo padre que lo generan. */
    private record Origen(Long pedidoId, Articulo articuloPadre, BigDecimal cantidad) {
    }
}
