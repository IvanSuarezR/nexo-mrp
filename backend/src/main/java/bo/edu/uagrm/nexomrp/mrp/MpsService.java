package bo.edu.uagrm.nexomrp.mrp;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.List;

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
 * <p>La tabla {@code plan_maestro_produccion} la crea {@code V11__sprint2_5_saas.sql} (esquema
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

    public MpsService(
            PlanMaestroProduccionRepository mpsRepository,
            ArticuloRepository articuloRepository,
            ParametroSistemaRepository parametroSistemaRepository,
            PedidoClienteService pedidoClienteService) {
        this.mpsRepository = mpsRepository;
        this.articuloRepository = articuloRepository;
        this.parametroSistemaRepository = parametroSistemaRepository;
        this.pedidoClienteService = pedidoClienteService;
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
        List<MpsResponse> afectadas = new ArrayList<>();
        for (DemandaFirmeSemanal d : demanda) {
            PlanMaestroProduccion mps = mpsRepository
                .findByClave(idEmpresa, d.idArticulo(), d.semana(), d.anio())
                .orElseGet(() -> nuevaFila(idEmpresa, d));
            mps.setCantidadPedidosFirmes(d.cantidad());
            mps.setCantidadMpsFinal(mps.getCantidadPronosticada().max(d.cantidad()));
            afectadas.add(MpsResponse.from(mpsRepository.save(mps)));
        }
        return new ConsolidacionResponse(afectadas.size(), afectadas);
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
        return tenantId != null ? tenantId : TenantContext.DEFAULT_TENANT_ID;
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
