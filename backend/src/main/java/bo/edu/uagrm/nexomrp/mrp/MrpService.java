package bo.edu.uagrm.nexomrp.mrp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
import bo.edu.uagrm.nexomrp.common.BadRequestException;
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
import bo.edu.uagrm.nexomrp.settings.ParametroSistema;
import bo.edu.uagrm.nexomrp.settings.ParametroSistemaRepository;

@Service
@Transactional(readOnly = true)
public class MrpService {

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
            PedidoClienteService pedidoClienteService) {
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
        return TenantContext.DEFAULT_TENANT_ID;
    }

    public List<MrpCorridaResponse> listarCorridas() {
        Long empresaId = resolveTenantId();
        List<MrpCorrida> corridas = corridaRepository.findByEmpresaIdOrderByFechaEjecucionDesc(empresaId);
        List<MrpCorridaResponse> result = new ArrayList<>();
        for (MrpCorrida c : corridas) {
            long totalOrdenes = ordenRepository.countByCorridaId(c.getId());
            result.add(MrpCorridaResponse.from(c, 0, (int) totalOrdenes));
        }
        return result;
    }

    public MrpCorridaResponse obtenerCorrida(Long id) {
        Long empresaId = resolveTenantId();
        MrpCorrida corrida = corridaRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + id));
        long totalOrdenes = ordenRepository.countByCorridaId(corrida.getId());
        return MrpCorridaResponse.from(corrida, 0, (int) totalOrdenes);
    }

    public List<MrpMatrizFilaResponse> obtenerMatriz(Long corridaId, Long articuloId) {
        Long empresaId = resolveTenantId();
        corridaRepository.findByIdAndEmpresaId(corridaId, empresaId)
                .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + corridaId));

        List<MrpMatrizPeriodo> lista;
        if (articuloId != null) {
            lista = matrizRepository.findByCorridaIdAndArticuloIdWithArticulo(corridaId, articuloId);
        } else {
            lista = matrizRepository.findByCorridaIdWithArticulo(corridaId);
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

        return ordenRepository.findByCorridaIdAndFilters(corridaId, tipoEnum, estadoEnum)
                .stream().map(OrdenPlanificadaResponse::from).toList();
    }

    public List<MensajeExcepcionResponse> obtenerExcepciones(Long corridaId, String tipo, String severidad) {
        Long empresaId = resolveTenantId();
        corridaRepository.findByIdAndEmpresaId(corridaId, empresaId)
                .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + corridaId));
        String tipoFiltro = tipo != null && !tipo.isBlank() ? tipo.trim().toUpperCase() : null;
        SeveridadExcepcionMrp severidadFiltro = null;
        if (severidad != null && !severidad.isBlank()) {
            try {
                severidadFiltro = SeveridadExcepcionMrp.valueOf(severidad.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("Severidad de excepción MRP no válida: " + severidad);
            }
        }
        return excepcionRepository.findByCorridaIdAndFilters(corridaId, tipoFiltro, severidadFiltro)
                .stream().map(MensajeExcepcionResponse::from).toList();
    }

    /** Rastreo de origen (pegging) de una corrida, opcionalmente filtrado por artículo (HU-23). */
    public List<PeggingFilaResponse> obtenerPegging(Long corridaId, Long articuloId) {
        Long empresaId = resolveTenantId();
        corridaRepository.findByIdAndEmpresaId(corridaId, empresaId)
                .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + corridaId));
        return peggingRepository.listarPorCorrida(corridaId, articuloId != null ? articuloId : -1L)
                .stream().map(PeggingFilaResponse::from).toList();
    }

    @Transactional
    public MrpCorridaResponse ejecutarMrp(EjecutarMrpRequest request) {
        Long empresaId = resolveTenantId();

        String codigo = (request != null && request.codigo() != null && !request.codigo().isBlank())
                ? request.codigo().trim()
                : "MRP-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(Instant.now());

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
                                SeveridadExcepcionMrp.CRITICA,
                                "El requerimiento para el artículo " + articulo.getCodigo()
                                        + " en la semana " + p.semana() + " requiere liberación el " + fechaLiberacion
                                        + ", fecha vencida respecto a hoy (" + hoy + ")."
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
            Bom bomActivo = bomRepository.findByArticuloIdAndEstado(artId, EstadoBom.ACTIVO).orElse(null);
            if (bomActivo != null) {
                List<BomDetalle> componentes = bomDetalleRepository.findWithComponenteByBomId(bomActivo.getId());
                for (BomDetalle det : componentes) {
                    Long compId = det.getComponente().getId();
                    BigDecimal cantBom = det.getCantidad();
                    BigDecimal factorMerma = BigDecimal.ONE.add(
                            det.getMerma().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));

                    BigDecimal[] nbComp = necesidadesBrutasExplosion.get(compId);
                    if (nbComp != null) {
                        for (int t = 0; t < horizonteSemanas; t++) {
                            BigDecimal releasePadre = lop[t];
                            if (releasePadre.compareTo(BigDecimal.ZERO) > 0) {
                                BigDecimal reqHijo = releasePadre.multiply(cantBom).multiply(factorMerma);
                                nbComp[t] = nbComp[t].add(reqHijo);
                            }
                        }
                    }
                }
            }
        }

        // Persistir matrices, órdenes y excepciones
        matrizRepository.saveAll(matricesAGuardar);
        List<OrdenPlanificadaMrp> ordenesPersistidas = ordenRepository.saveAll(ordenesAGuardar);
        generarExcepcionesComparativas(corrida, ordenesPersistidas, excepcionesAGuardar);
        if (!excepcionesAGuardar.isEmpty()) {
            excepcionRepository.saveAll(excepcionesAGuardar);
        }

        // HU-23: pegging como pasada posterior sobre las órdenes ya persistidas.
        generarPegging(periodos, lunesBase, horizonteSemanas, articulos, mpsMap, ordenesPersistidas);

        corrida.setEstado(EstadoCorrida.COMPLETADA);
        corrida = corridaRepository.save(corrida);

        return MrpCorridaResponse.from(corrida, articulos.size(), ordenesAGuardar.size());
    }

    private void generarExcepcionesComparativas(
            MrpCorrida corrida,
            List<OrdenPlanificadaMrp> ordenesActuales,
            List<MensajeExcepcionMrp> excepciones) {
        if (corrida.getTipo() != TipoCorrida.OFICIAL) {
            return;
        }

        MrpCorrida corridaAnterior = corridaRepository
                .findFirstByEmpresaIdAndTipoAndEstadoAndFechaEjecucionLessThanOrderByFechaEjecucionDescIdDesc(
                        corrida.getEmpresaId(), TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA,
                        corrida.getFechaEjecucion())
                .orElse(null);
        if (corridaAnterior == null) {
            return;
        }

        // Las corridas no están vinculadas a una versión del MPS; la comparación se limita a la
        // secuencia de corridas oficiales completadas de una misma empresa.
        Map<OrdenComparacionKey, List<OrdenPlanificadaMrp>> actualesPorClave = new HashMap<>();
        for (OrdenPlanificadaMrp orden : ordenesActuales) {
            actualesPorClave.computeIfAbsent(claveComparacion(orden), key -> new ArrayList<>()).add(orden);
        }

        List<OrdenPlanificadaMrp> anteriores =
                ordenRepository.findByCorridaIdWithArticulo(corridaAnterior.getId());
        Map<OrdenComparacionKey, List<OrdenPlanificadaMrp>> anterioresPorClave = new HashMap<>();
        for (OrdenPlanificadaMrp anterior : anteriores) {
            if (anterior.getEstado() == EstadoOrdenMrp.CANCELADA) {
                continue;
            }
            anterioresPorClave.computeIfAbsent(claveComparacion(anterior), key -> new ArrayList<>()).add(anterior);
        }

        for (Map.Entry<OrdenComparacionKey, List<OrdenPlanificadaMrp>> anteriorEntry : anterioresPorClave.entrySet()) {
            List<OrdenPlanificadaMrp> anterioresConClave = anteriorEntry.getValue();
            List<OrdenPlanificadaMrp> actualesConClave = actualesPorClave.getOrDefault(anteriorEntry.getKey(), List.of());
            // Without a persistent order identity, ambiguous keys are skipped rather than guessed.
            if (anterioresConClave.size() != 1 || actualesConClave.size() > 1) {
                continue;
            }

            OrdenPlanificadaMrp anterior = anterioresConClave.get(0);
            OrdenPlanificadaMrp actual = actualesConClave.isEmpty() ? null : actualesConClave.get(0);
            if (actual == null) {
                excepciones.add(new MensajeExcepcionMrp(
                        corrida.getEmpresaId(),
                        corrida,
                        anterior.getArticulo(),
                        "ORDEN_CANCELADA",
                        SeveridadExcepcionMrp.CRITICA,
                        "La orden de " + anterior.getTipoOrden() + " del artículo "
                                + anterior.getArticulo().getCodigo() + " para "
                                + anterior.getFechaRequerida() + " ya no aparece en la corrida actual. "
                                + "Cantidad anterior: " + anterior.getCantidad() + "."));
                continue;
            }

            int cambioFechaRequerida = actual.getFechaRequerida().compareTo(anterior.getFechaRequerida());
            int cambioFechaLiberacion = actual.getFechaLiberacion().compareTo(anterior.getFechaLiberacion());
            boolean adelantada = cambioFechaRequerida < 0
                    || (cambioFechaRequerida == 0 && cambioFechaLiberacion < 0);
            boolean retrasada = cambioFechaRequerida > 0
                    || (cambioFechaRequerida == 0 && cambioFechaLiberacion > 0);
            if (adelantada) {
                excepciones.add(new MensajeExcepcionMrp(
                        corrida.getEmpresaId(),
                        corrida,
                        actual.getArticulo(),
                        "ORDEN_ADELANTADA",
                        SeveridadExcepcionMrp.INFORMATIVA,
                        "La orden de " + actual.getTipoOrden() + " del artículo "
                                + actual.getArticulo().getCodigo() + " se adelantó: fecha requerida de "
                                + anterior.getFechaRequerida() + " a " + actual.getFechaRequerida()
                                + ", liberación de " + anterior.getFechaLiberacion() + " a "
                                + actual.getFechaLiberacion() + "."));
            }
            if (retrasada) {
                excepciones.add(new MensajeExcepcionMrp(
                        corrida.getEmpresaId(),
                        corrida,
                        actual.getArticulo(),
                        "ORDEN_RETRASADA",
                        SeveridadExcepcionMrp.ADVERTENCIA,
                        "La orden de " + actual.getTipoOrden() + " del artículo "
                                + actual.getArticulo().getCodigo() + " se retrasó: fecha requerida de "
                                + anterior.getFechaRequerida() + " a " + actual.getFechaRequerida()
                                + ", liberación de " + anterior.getFechaLiberacion() + " a "
                                + actual.getFechaLiberacion() + "."));
            }

            int comparacionCantidad = actual.getCantidad().compareTo(anterior.getCantidad());
            if (comparacionCantidad != 0) {
                boolean aumento = comparacionCantidad > 0;
                excepciones.add(new MensajeExcepcionMrp(
                        corrida.getEmpresaId(),
                        corrida,
                        actual.getArticulo(),
                        aumento ? "AUMENTO_CANTIDAD" : "DISMINUCION_CANTIDAD",
                        SeveridadExcepcionMrp.ADVERTENCIA,
                        "La cantidad de la orden del artículo " + actual.getArticulo().getCodigo()
                                + " cambió de " + anterior.getCantidad() + " a " + actual.getCantidad() + "."));
            }
        }
    }

    private OrdenComparacionKey claveComparacion(OrdenPlanificadaMrp orden) {
        WeekFields iso = WeekFields.ISO;
        return new OrdenComparacionKey(
                orden.getArticulo().getId(),
                orden.getTipoOrden(),
                orden.getFechaRequerida().get(iso.weekBasedYear()),
                orden.getFechaRequerida().get(iso.weekOfWeekBasedYear()));
    }

    private record OrdenComparacionKey(Long articuloId, TipoOrdenMrp tipo, int anioIso, int semanaIso) {
    }

    /**
     * HU-23: rastreo de origen (pegging). Pasada posterior sobre las órdenes ya persistidas.
     *
     * <p>Registra, para cada orden planificada, qué artículo padre y qué pedido de cliente originan
     * el requerimiento. En el nivel 0 el origen son los pedidos firmes del período (el remanente es
     * pronóstico y queda sin pedido); en los niveles inferiores se hereda el origen de las órdenes
     * del padre y se registra el artículo padre. Es una aproximación <em>agregada</em>: conserva la
     * cadena pedido → producto terminado → componentes, sin desagregar por número de orden padre.</p>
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
                            .multiply(BigDecimal.ONE.add(detalle.getMerma()
                                    .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP)));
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
