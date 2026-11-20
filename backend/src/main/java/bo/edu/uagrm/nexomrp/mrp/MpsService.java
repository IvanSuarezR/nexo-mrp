package bo.edu.uagrm.nexomrp.mrp;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.demand.DemandaFirmeSemanal;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteService;
import bo.edu.uagrm.nexomrp.inventory.InventoryService;
import bo.edu.uagrm.nexomrp.mrp.MpsDtos.AtpPeriodo;
import bo.edu.uagrm.nexomrp.mrp.MpsDtos.AtpResponse;
import bo.edu.uagrm.nexomrp.mrp.MpsDtos.ConsolidacionResponse;
import bo.edu.uagrm.nexomrp.mrp.MpsDtos.ConsolidarRequest;
import bo.edu.uagrm.nexomrp.mrp.MpsDtos.MpsRequest;
import bo.edu.uagrm.nexomrp.mrp.MpsDtos.MpsResponse;
import bo.edu.uagrm.nexomrp.settings.ParametroSistema;
import bo.edu.uagrm.nexomrp.settings.ParametroSistemaRepository;

/**
 * Plan Maestro de Producción (HU-17): CRUD de la grilla {@code (artículo × período)} y consolidación
 * de los pedidos firmes de clientes como demanda del MPS.
 *
 * <p>La tabla {@code plan_maestro_produccion} la crea {@code V14__sprint2_5_saas.sql} (esquema
 * autoritativo de {@code db2.5.txt}). El motor MRP consume {@code cantidad_mps_final} para los
 * artículos de nivel 0.</p>
 */
@Service
@Transactional
public class MpsService {

    /** Centinelas para filtros opcionales (evitan parámetros nulos sin tipo en PostgreSQL). */
    private static final long SENTINELA_ARTICULO = -1L;
    private static final int SENTINELA_ANIO = -1;
    private static final int SEMANA_MIN = 1;
    private static final int SEMANA_MAX = 53;
    private static final int HORIZONTE_POR_DEFECTO = 12;

    private final PlanMaestroProduccionRepository mpsRepository;
    private final ArticuloRepository articuloRepository;
    private final ParametroSistemaRepository parametroSistemaRepository;
    private final PedidoClienteService pedidoClienteService;
    private final InventoryService inventoryService;

    public MpsService(
            PlanMaestroProduccionRepository mpsRepository,
            ArticuloRepository articuloRepository,
            ParametroSistemaRepository parametroSistemaRepository,
            PedidoClienteService pedidoClienteService,
            InventoryService inventoryService) {
        this.mpsRepository = mpsRepository;
        this.articuloRepository = articuloRepository;
        this.parametroSistemaRepository = parametroSistemaRepository;
        this.pedidoClienteService = pedidoClienteService;
        this.inventoryService = inventoryService;
    }

    @Transactional(readOnly = true)
    public List<MpsResponse> listar(Long idArticulo, Integer anio, Integer semanaDesde, Integer semanaHasta) {
        if (semanaDesde != null && semanaHasta != null && semanaDesde > semanaHasta) {
            throw new BadRequestException("La semana 'desde' no puede ser mayor que la semana 'hasta'");
        }
        int desde = semanaDesde != null ? semanaDesde : SEMANA_MIN;
        int hasta = semanaHasta != null ? semanaHasta : SEMANA_MAX;
        return mpsRepository.buscar(
                idEmpresaActual(),
                idArticulo != null ? idArticulo : SENTINELA_ARTICULO,
                anio != null ? anio : SENTINELA_ANIO,
                desde,
                hasta)
            .stream()
            .map(MpsResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public MpsResponse obtener(Long id) {
        return MpsResponse.from(buscarPorId(id));
    }

    public MpsResponse crear(MpsRequest request) {
        Long idEmpresa = idEmpresaActual();
        Articulo articulo = validarArticulo(request.idArticulo());
        if (mpsRepository.existsByEmpresaIdAndArticuloIdAndSemanaPeriodoAndAnio(
                idEmpresa, request.idArticulo(), request.semanaPeriodo(), request.anio())) {
            throw new ConflictException("Ya existe una fila de MPS para el artículo " + articulo.getCodigo()
                + " en la semana " + request.semanaPeriodo() + "/" + request.anio());
        }
        PlanMaestroProduccion mps = new PlanMaestroProduccion();
        mps.setEmpresaId(idEmpresa);
        mps.setArticulo(articulo);
        mps.setAnio(request.anio());
        mps.setSemanaPeriodo(request.semanaPeriodo());
        aplicarCantidades(mps, request);
        return MpsResponse.from(mpsRepository.save(mps));
    }

    public MpsResponse actualizar(Long id, MpsRequest request) {
        Long idEmpresa = idEmpresaActual();
        PlanMaestroProduccion mps = buscarPorId(id);
        Articulo articulo = validarArticulo(request.idArticulo());

        boolean cambiaClave = !mps.getArticulo().getId().equals(request.idArticulo())
            || !mps.getSemanaPeriodo().equals(request.semanaPeriodo())
            || !mps.getAnio().equals(request.anio());
        if (cambiaClave && mpsRepository.existsByEmpresaIdAndArticuloIdAndSemanaPeriodoAndAnioAndIdNot(
                idEmpresa, request.idArticulo(), request.semanaPeriodo(), request.anio(), id)) {
            throw new ConflictException("Ya existe una fila de MPS para el artículo " + articulo.getCodigo()
                + " en la semana " + request.semanaPeriodo() + "/" + request.anio());
        }

        mps.setArticulo(articulo);
        mps.setAnio(request.anio());
        mps.setSemanaPeriodo(request.semanaPeriodo());
        aplicarCantidades(mps, request);
        return MpsResponse.from(mpsRepository.saveAndFlush(mps));
    }

    /**
     * HU-34 (Sp3-38): lleva un pronóstico al plan maestro como propuesta: solo cambia la cantidad pronosticada. El MPS
     * final se recalcula (máximo entre pronóstico y pedidos firmes) salvo que el planificador lo haya fijado a mano.
     * @return filas creadas o actualizadas.
     */
    @Transactional
    public int aplicarPronostico(Long idArticulo, java.util.List<SemanaPronostico> semanas) {
        Long idEmpresa = idEmpresaActual();
        Articulo articulo = validarArticulo(idArticulo);
        int cambios = 0;
        for (SemanaPronostico s : semanas) {
            PlanMaestroProduccion mps = mpsRepository
                    .findByClave(idEmpresa, idArticulo, s.semana(), s.anio())
                    .orElseGet(() -> {
                        PlanMaestroProduccion nueva = new PlanMaestroProduccion();
                        nueva.setEmpresaId(idEmpresa);
                        nueva.setArticulo(articulo);
                        nueva.setAnio(s.anio());
                        nueva.setSemanaPeriodo(s.semana());
                        return nueva;
                    });
            BigDecimal firmes = ceroSiNulo(mps.getCantidadPedidosFirmes());
            boolean finalAutomatico = mps.getId() == null || ceroSiNulo(mps.getCantidadMpsFinal())
                    .compareTo(ceroSiNulo(mps.getCantidadPronosticada()).max(firmes)) == 0;
            BigDecimal cantidad = s.cantidad().setScale(4, java.math.RoundingMode.HALF_UP);
            mps.setCantidadPronosticada(cantidad);
            if (finalAutomatico) {
                mps.setCantidadMpsFinal(cantidad.max(firmes));
            }
            mpsRepository.save(mps);
            cambios++;
        }
        return cambios;
    }

    public record SemanaPronostico(int anio, int semana, BigDecimal cantidad) {
    }

    public void eliminar(Long id) {
        mpsRepository.delete(buscarPorId(id));
    }

    /**
     * Consolida los pedidos firmes (CONFIRMADO) como demanda del MPS en el rango de fechas indicado.
     *
     * <p>Para cada {@code (artículo, semana ISO)} con demanda firme: crea la fila del MPS si no existe,
     * fija {@code cantidad_pedidos_firmes} y recalcula {@code cantidad_mps_final} como
     * {@code max(pronosticada, pedidos firmes)} — la regla APICS de fusión de pronóstico y pedidos.</p>
     */
    public ConsolidacionResponse consolidarPedidosFirmes(ConsolidarRequest request) {
        LocalDate desde = request != null ? request.desde() : null;
        LocalDate hasta = request != null ? request.hasta() : null;
        if (desde == null || hasta == null) {
            LocalDate[] horizonte = horizontePorDefecto();
            desde = horizonte[0];
            hasta = horizonte[1];
        }
        if (desde.isAfter(hasta)) {
            throw new BadRequestException("La fecha 'desde' no puede ser posterior a la fecha 'hasta'");
        }

        Long idEmpresa = idEmpresaActual();
        List<DemandaFirmeSemanal> demanda = pedidoClienteService.demandaFirmeSemanal(desde, hasta);
        List<PlanMaestroProduccion> afectadas = new ArrayList<>();
        for (DemandaFirmeSemanal d : demanda) {
            PlanMaestroProduccion mps = mpsRepository
                .findByClave(idEmpresa, d.idArticulo(), d.semana(), d.anio())
                .orElseGet(() -> nuevaFila(idEmpresa, d));
            mps.setCantidadPedidosFirmes(d.cantidad());
            mps.setCantidadMpsFinal(mps.getCantidadPronosticada().max(d.cantidad()));
            afectadas.add(mpsRepository.save(mps));
        }
        persistirAtp(idEmpresa, demanda);
        mpsRepository.flush();
        return new ConsolidacionResponse(afectadas.size(),
            afectadas.stream().map(MpsResponse::from).toList());
    }

    // ------------------------------------------------- ATP (HU-18)

    /**
     * Disponible para prometer (ATP) de un producto terminado, calculado al vuelo con la regla
     * discreta APICS: en cada período con recepción del MPS,
     * {@code ATP = MPS + stock inicial (solo la primera recepción) − pedidos firmes acumulados
     * hasta la recepción siguiente}.
     */
    @Transactional(readOnly = true)
    public AtpResponse calcularAtp(Long idArticulo, Integer anio, Integer semanaDesde, Integer semanaHasta) {
        if (idArticulo == null) {
            throw new BadRequestException("El artículo es obligatorio para calcular el ATP");
        }
        if (semanaDesde != null && semanaHasta != null && semanaDesde > semanaHasta) {
            throw new BadRequestException("La semana 'desde' no puede ser mayor que la semana 'hasta'");
        }
        Articulo articulo = articuloRepository.findWithUnidadById(idArticulo)
            .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + idArticulo));
        List<PlanMaestroProduccion> filas = mpsRepository.buscar(
            idEmpresaActual(),
            idArticulo,
            anio != null ? anio : SENTINELA_ANIO,
            semanaDesde != null ? semanaDesde : SEMANA_MIN,
            semanaHasta != null ? semanaHasta : SEMANA_MAX);
        return construirAtp(articulo, filas);
    }

    /**
     * Persiste el ATP calculado en {@code disponible_para_prometer} para los artículos afectados por
     * la consolidación. La columna tiene {@code CHECK (disponible_para_prometer >= 0)}, así que un
     * ATP negativo (sobreventa) se guarda como 0; el valor negativo sí se informa al vuelo.
     */
    private void persistirAtp(Long idEmpresa, List<DemandaFirmeSemanal> demanda) {
        Map<Long, List<DemandaFirmeSemanal>> porArticulo = demanda.stream()
            .collect(Collectors.groupingBy(DemandaFirmeSemanal::idArticulo, LinkedHashMap::new, Collectors.toList()));
        for (Long idArticulo : porArticulo.keySet()) {
            Articulo articulo = articuloRepository.findWithUnidadById(idArticulo).orElse(null);
            if (articulo == null) {
                continue;
            }
            List<PlanMaestroProduccion> filas = mpsRepository.buscar(
                idEmpresa, idArticulo, SENTINELA_ANIO, SEMANA_MIN, SEMANA_MAX);
            Map<String, BigDecimal> atpPorPeriodo = construirAtp(articulo, filas).periodos().stream()
                .collect(Collectors.toMap(
                    p -> p.anio() + "_" + p.semanaPeriodo(),
                    p -> p.atp().max(BigDecimal.ZERO)));
            for (PlanMaestroProduccion fila : filas) {
                BigDecimal valor = atpPorPeriodo.getOrDefault(
                    fila.getAnio() + "_" + fila.getSemanaPeriodo(), BigDecimal.ZERO);
                fila.setDisponibleParaPrometer(valor);
                mpsRepository.save(fila);
            }
        }
    }

    private AtpResponse construirAtp(Articulo articulo, List<PlanMaestroProduccion> filas) {
        BigDecimal stockInicial = inventoryService.disponibleTotal(articulo.getId());
        if (filas.isEmpty()) {
            return new AtpResponse(articulo.getId(), articulo.getCodigo(), articulo.getDescripcion(),
                simboloUnidad(articulo), stockInicial, List.of());
        }

        LocalDate lunesInicial = lunesDe(filas.get(0).getAnio(), filas.get(0).getSemanaPeriodo());
        LocalDate lunesUltimaRecepcion = lunesDe(filas.get(filas.size() - 1).getAnio(),
            filas.get(filas.size() - 1).getSemanaPeriodo());
        if (lunesInicial.isAfter(lunesUltimaRecepcion)) {
            return new AtpResponse(articulo.getId(), articulo.getCodigo(), articulo.getDescripcion(),
                simboloUnidad(articulo), stockInicial, List.of());
        }
        // El horizonte llega hasta el fin del año de la última recepción: así las órdenes firmes
        // posteriores a la última recepción también consumen el ATP de la última banda.
        LocalDate finHorizonte = LocalDate.of(filas.get(filas.size() - 1).getAnio(), 12, 31);

        Map<String, BigDecimal> firmesPorSemana = new LinkedHashMap<>();
        LocalDate lunesFinal = lunesUltimaRecepcion;
        for (DemandaFirmeSemanal demanda : pedidoClienteService.demandaFirmeSemanal(lunesInicial, finHorizonte)) {
            if (!articulo.getId().equals(demanda.idArticulo())) {
                continue;
            }
            firmesPorSemana.merge(claveSemana(demanda.anio(), demanda.semana()),
                demanda.cantidad(), BigDecimal::add);
            LocalDate lunes = lunesDe(demanda.anio(), demanda.semana());
            if (lunes.isAfter(lunesFinal)) {
                lunesFinal = lunes;
            }
        }

        // Semanas ISO del horizonte, en orden.
        List<SemanaIso> semanas = new ArrayList<>();
        for (LocalDate lunes = lunesInicial; !lunes.isAfter(lunesFinal); lunes = lunes.plusWeeks(1)) {
            int anioSemana = lunes.get(WeekFields.ISO.weekBasedYear());
            int numeroSemana = lunes.get(WeekFields.ISO.weekOfWeekBasedYear());
            semanas.add(new SemanaIso(anioSemana, numeroSemana));
        }

        Map<String, BigDecimal> mpsPorSemana = new LinkedHashMap<>();
        for (PlanMaestroProduccion fila : filas) {
            mpsPorSemana.put(claveSemana(fila.getAnio(), fila.getSemanaPeriodo()),
                fila.getCantidadMpsFinal());
        }

        List<Integer> recepciones = new ArrayList<>();
        for (int i = 0; i < semanas.size(); i++) {
            if (cantidad(mpsPorSemana, semanas.get(i)).signum() > 0) {
                recepciones.add(i);
            }
        }

        List<AtpPeriodo> periodos = new ArrayList<>();
        for (int k = 0; k < recepciones.size(); k++) {
            int inicio = recepciones.get(k);
            int fin = k + 1 < recepciones.size() ? recepciones.get(k + 1) - 1 : semanas.size() - 1;
            BigDecimal mps = cantidad(mpsPorSemana, semanas.get(inicio));
            BigDecimal firmes = BigDecimal.ZERO;
            for (int i = inicio; i <= fin; i++) {
                firmes = firmes.add(cantidad(firmesPorSemana, semanas.get(i)));
            }
            BigDecimal atp = mps.subtract(firmes);
            if (k == 0) {
                atp = atp.add(stockInicial);
            }
            SemanaIso semana = semanas.get(inicio);
            periodos.add(new AtpPeriodo(semana.anio(), semana.semana(), mps, firmes, atp));
        }
        return new AtpResponse(articulo.getId(), articulo.getCodigo(), articulo.getDescripcion(),
            simboloUnidad(articulo), stockInicial, periodos);
    }

    /** Lunes de una semana ISO (el 4 de enero siempre pertenece a la semana 1). */
    private LocalDate lunesDe(int anio, int semana) {
        return LocalDate.of(anio, 1, 4)
            .with(WeekFields.ISO.weekOfWeekBasedYear(), semana)
            .with(WeekFields.ISO.dayOfWeek(), DayOfWeek.MONDAY.getValue());
    }

    private BigDecimal cantidad(Map<String, BigDecimal> cantidades, SemanaIso semana) {
        return cantidades.getOrDefault(claveSemana(semana.anio(), semana.semana()), BigDecimal.ZERO);
    }

    private String claveSemana(int anio, int semana) {
        return anio + "_" + semana;
    }

    private String simboloUnidad(Articulo articulo) {
        return articulo.getUnidadMedida() != null ? articulo.getUnidadMedida().getSimbolo() : null;
    }

    private record SemanaIso(int anio, int semana) {
    }

    private PlanMaestroProduccion nuevaFila(Long idEmpresa, DemandaFirmeSemanal d) {
        Articulo articulo = articuloRepository.findWithUnidadById(d.idArticulo())
            .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + d.idArticulo()));
        PlanMaestroProduccion mps = new PlanMaestroProduccion();
        mps.setEmpresaId(idEmpresa);
        mps.setArticulo(articulo);
        mps.setAnio(d.anio());
        mps.setSemanaPeriodo(d.semana());
        return mps;
    }

    private void aplicarCantidades(PlanMaestroProduccion mps, MpsRequest request) {
        BigDecimal pronosticada = ceroSiNulo(request.cantidadPronosticada());
        BigDecimal firmes = ceroSiNulo(request.cantidadPedidosFirmes());
        BigDecimal mpsFinal = request.cantidadMpsFinal() != null
            ? request.cantidadMpsFinal()
            : pronosticada.max(firmes);
        mps.setCantidadPronosticada(pronosticada);
        mps.setCantidadPedidosFirmes(firmes);
        mps.setCantidadMpsFinal(mpsFinal);
        mps.setDisponibleParaPrometer(ceroSiNulo(request.disponibleParaPrometer()));
    }

    private BigDecimal ceroSiNulo(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private Articulo validarArticulo(Long idArticulo) {
        Articulo articulo = articuloRepository.findWithUnidadById(idArticulo)
            .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + idArticulo));
        if (!articulo.isActivo()) {
            throw new BadRequestException("El artículo " + articulo.getCodigo() + " está inactivo");
        }
        if (articulo.getTipo() != TipoArticulo.PRODUCTO_TERMINADO) {
            throw new BadRequestException("El artículo " + articulo.getCodigo()
                + " no es un producto terminado: el MPS solo planifica productos terminados");
        }
        return articulo;
    }

    private PlanMaestroProduccion buscarPorId(Long id) {
        return mpsRepository.findByIdAndEmpresaId(id, idEmpresaActual())
            .orElseThrow(() -> new NotFoundException("Fila de MPS no encontrada con ID: " + id));
    }

    private Long idEmpresaActual() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
            throw new IllegalStateException("No se puede operar MPS sin un contexto de tenant activo");
        }
        return TenantContext.requireTenantId();
    }

    /** Lunes de la semana actual y domingo de la última semana del horizonte configurado. */
    private LocalDate[] horizontePorDefecto() {
        int semanas = HORIZONTE_POR_DEFECTO;
        ParametroSistema param = parametroSistemaRepository.findAll().stream().findFirst().orElse(null);
        if (param != null && param.getHorizonteSemanas() != null && param.getHorizonteSemanas() > 0) {
            semanas = param.getHorizonteSemanas();
        }
        LocalDate lunesBase = LocalDate.now().with(WeekFields.ISO.dayOfWeek(), DayOfWeek.MONDAY.getValue());
        return new LocalDate[] { lunesBase, lunesBase.plusWeeks(semanas).minusDays(1) };
    }
}
