package bo.edu.uagrm.nexomrp.ia;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.CatalogDtos;
import bo.edu.uagrm.nexomrp.catalog.CatalogService;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.Formato;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.compras.orden.OrdenCompraService;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteService;
import bo.edu.uagrm.nexomrp.inventory.InventoryService;
import bo.edu.uagrm.nexomrp.mrp.MpsService;
import bo.edu.uagrm.nexomrp.notification.NotificacionService;
import bo.edu.uagrm.nexomrp.notification.SeveridadNotificacion;
import bo.edu.uagrm.nexomrp.notification.TipoNotificacion;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.service.SaasService;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

/**
 * Inteligencia artificial de planificación (Sprint 3): pronóstico de demanda (HU-34), parámetros recomendados (HU-35) y
 * anomalías (HU-36). Las series salen de los pedidos y del Kárdex; el cálculo lo hace el servicio de Python o, si no
 * está, el servidor con las mismas fórmulas ({@link ServicioIaCliente}).
 */
@Service
@Transactional
public class IaService {

    private static final Logger LOGGER = LoggerFactory.getLogger(IaService.class);
    static final ZoneId ZONA = ZoneId.of("America/La_Paz");
    static final int SEMANAS_HISTORIA = 26;

    private final ServicioIaCliente cliente;
    private final PedidoClienteService pedidos;
    private final InventoryService inventario;
    private final OrdenCompraService compras;
    private final MpsService mps;
    private final CatalogService catalogo;
    private final ArticuloRepository articulos;
    private final SugerenciaParametroRepository sugerencias;
    private final AnomaliaDetectadaRepository anomalias;
    private final NotificacionService notificaciones;
    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;
    private final SaasService saas;
    private final TransactionTemplate transaccion;

    public IaService(ServicioIaCliente cliente, PedidoClienteService pedidos, InventoryService inventario,
            OrdenCompraService compras, MpsService mps, CatalogService catalogo, ArticuloRepository articulos,
            SugerenciaParametroRepository sugerencias, AnomaliaDetectadaRepository anomalias,
            NotificacionService notificaciones, UsuarioRepository usuarios, EmpresaRepository empresas,
            SaasService saas, PlatformTransactionManager transactionManager) {
        this.cliente = cliente;
        this.pedidos = pedidos;
        this.inventario = inventario;
        this.compras = compras;
        this.mps = mps;
        this.catalogo = catalogo;
        this.articulos = articulos;
        this.sugerencias = sugerencias;
        this.anomalias = anomalias;
        this.notificaciones = notificaciones;
        this.usuarios = usuarios;
        this.empresas = empresas;
        this.saas = saas;
        this.transaccion = new TransactionTemplate(transactionManager);
    }

    static LocalDate lunesActual() {
        return LocalDate.now(ZONA).with(java.time.DayOfWeek.MONDAY);
    }

    // --- HU-34: pronóstico de demanda ---

    public record Punto(int anio, int semana, LocalDate lunes, BigDecimal cantidad, BigDecimal inferior,
            BigDecimal superior) {
    }

    public record PronosticoArticulo(Long articuloId, String codigo, String descripcion, String unidad,
            List<Punto> historial, List<Punto> pronostico, String metodo, BigDecimal errorMedio) {
    }

    public record PronosticoResponse(String motor, int semanasHistoria, List<PronosticoArticulo> articulos) {
    }

    /** Pronóstico de los productos terminados con pedidos en las últimas 26 semanas (o de uno). */
    @Transactional(readOnly = true)
    public PronosticoResponse pronosticar(Long articuloId, int semanas) {
        LocalDate inicio = lunesActual().minusWeeks(SEMANAS_HISTORIA);
        LocalDate fin = lunesActual().minusDays(1);
        Map<Long, Map<LocalDate, BigDecimal>> demanda = pedidos.demandaSemanal(inicio, fin);
        List<Articulo> productos = articulos.findAll().stream()
                .filter(a -> a.isActivo() && a.getTipo() == TipoArticulo.PRODUCTO_TERMINADO)
                .filter(a -> articuloId == null ? demanda.containsKey(a.getId()) : a.getId().equals(articuloId))
                .sorted(Comparator.comparing(Articulo::getCodigo))
                .toList();
        Map<String, double[]> series = new LinkedHashMap<>();
        for (Articulo a : productos) {
            series.put(a.getId().toString(), serie(demanda.getOrDefault(a.getId(), Map.of()), inicio, SEMANAS_HISTORIA));
        }
        var resultado = cliente.pronosticar(series, semanas);
        List<PronosticoArticulo> lista = new ArrayList<>();
        for (Articulo a : productos) {
            double[] historia = series.get(a.getId().toString());
            AlgoritmosLocales.Pronostico p = resultado.datos().get(a.getId().toString());
            if (p == null) {
                continue;
            }
            List<Punto> pasado = new ArrayList<>();
            for (int i = 0; i < historia.length; i++) {
                LocalDate lunes = inicio.plusWeeks(i);
                pasado.add(punto(lunes, historia[i], null, null));
            }
            List<Punto> futuro = new ArrayList<>();
            for (int i = 0; i < p.valores().length; i++) {
                futuro.add(punto(lunesActual().plusWeeks(i), p.valores()[i], p.inferior()[i], p.superior()[i]));
            }
            lista.add(new PronosticoArticulo(a.getId(), a.getCodigo(), a.getDescripcion(),
                    a.getUnidadMedida() != null ? a.getUnidadMedida().getSimbolo() : null, pasado, futuro, p.metodo(),
                    p.errorMedio() == null ? null : BigDecimal.valueOf(p.errorMedio())));
        }
        return new PronosticoResponse(resultado.motor(), SEMANAS_HISTORIA, lista);
    }

    public record AplicarRequest(Long articuloId, List<MpsService.SemanaPronostico> semanas) {
    }

    /** Sp3-38: el pronóstico pasa al plan maestro como propuesta (solo la cantidad pronosticada). */
    public int aplicar(AplicarRequest request) {
        if (request.semanas() == null || request.semanas().isEmpty()) {
            throw new ConflictException("No hay semanas para llevar al plan maestro.");
        }
        return mps.aplicarPronostico(request.articuloId(), request.semanas());
    }

    // --- HU-35: parámetros recomendados ---

    public record SugerenciaResponse(Long id, Long articuloId, String codigo, String descripcion, String unidad,
            String claseAbc, BigDecimal stockSeguridadActual, BigDecimal stockSeguridadSugerido,
            BigDecimal puntoReordenActual, BigDecimal puntoReordenSugerido, BigDecimal loteMinimoActual,
            BigDecimal loteMinimoSugerido, BigDecimal demandaSemanal, Integer nivelServicio, String motivo,
            String motor, Instant creadaEn) {

        static SugerenciaResponse from(SugerenciaParametro s) {
            Articulo a = s.getArticulo();
            return new SugerenciaResponse(s.getId(), a.getId(), a.getCodigo(), a.getDescripcion(),
                    a.getUnidadMedida() != null ? a.getUnidadMedida().getSimbolo() : null,
                    a.getClasificacionAbc() != null ? a.getClasificacionAbc().name() : null, s.getStockSeguridadActual(),
                    s.getStockSeguridadSugerido(), s.getPuntoReordenActual(), s.getPuntoReordenSugerido(),
                    s.getLoteMinimoActual(), s.getLoteMinimoSugerido(), s.getDemandaSemanal(), s.getNivelServicio(),
                    s.getMotivo(), s.getMotor(), s.getCreadaEn());
        }
    }

    @Transactional(readOnly = true)
    public List<SugerenciaResponse> sugerenciasPendientes() {
        return sugerencias.pendientes().stream().map(SugerenciaResponse::from).toList();
    }

    /** Recalcula con el consumo de las últimas 26 semanas; reemplaza las pendientes y omite lo que no cambia. */
    public List<SugerenciaResponse> calcularSugerencias() {
        LocalDate inicio = lunesActual().minusWeeks(SEMANAS_HISTORIA);
        Map<Long, Map<LocalDate, BigDecimal>> consumo = inventario.salidasSemanales(inicio);
        Map<Long, Articulo> porId = new HashMap<>();
        List<ServicioIaCliente.EntradaParametros> entradas = new ArrayList<>();
        for (Articulo a : articulos.findAll()) {
            if (!a.isActivo() || !consumo.containsKey(a.getId())) {
                continue;
            }
            porId.put(a.getId(), a);
            entradas.add(new ServicioIaCliente.EntradaParametros(a.getId().toString(),
                    serie(consumo.get(a.getId()), inicio, SEMANAS_HISTORIA),
                    a.getLeadTime() == null ? 0 : a.getLeadTime(),
                    a.getClasificacionAbc() != null ? a.getClasificacionAbc().name() : "C"));
        }
        var resultado = cliente.sugerirParametros(entradas);
        resultado.datos().forEach((clave, sugerido) -> {
            Articulo a = porId.get(Long.valueOf(clave));
            CatalogDtos.ParametroPlanificacionResponse actual = catalogo.getParametrosPlanificacion(a.getId());
            boolean igual = BigDecimal.valueOf(sugerido.stockSeguridad()).compareTo(actual.stockSeguridad()) == 0
                    && BigDecimal.valueOf(sugerido.puntoReorden()).compareTo(actual.puntoReorden()) == 0
                    && BigDecimal.valueOf(sugerido.loteMinimo()).compareTo(actual.loteMinimo()) == 0;
            sugerencias.pendienteDe(a.getId()).ifPresent(sugerencias::delete);
            sugerencias.flush();
            if (!igual) {
                sugerencias.save(new SugerenciaParametro(a, actual.stockSeguridad(), actual.puntoReorden(),
                        actual.loteMinimo(), sugerido, resultado.motor()));
            }
        });
        return sugerenciasPendientes();
    }

    /** Sp3-34: aceptar aplica los tres valores al artículo; la política de lote y el múltiplo no cambian. */
    public SugerenciaResponse aceptar(Long id, String email) {
        SugerenciaParametro s = pendiente(id);
        CatalogDtos.ParametroPlanificacionResponse actual = catalogo.getParametrosPlanificacion(s.getArticulo().getId());
        catalogo.updateParametrosPlanificacion(s.getArticulo().getId(), new CatalogDtos.UpdateParametroPlanificacionRequest(
                s.getStockSeguridadSugerido(), s.getPuntoReordenSugerido().max(s.getStockSeguridadSugerido()),
                s.getLoteMinimoSugerido(), actual.loteMultiplo(), actual.politicaLote(), actual.periodosPoq()));
        s.resolver(SugerenciaParametro.Estado.ACEPTADA, nombre(email));
        return SugerenciaResponse.from(sugerencias.save(s));
    }

    public SugerenciaResponse descartar(Long id, String email) {
        SugerenciaParametro s = pendiente(id);
        s.resolver(SugerenciaParametro.Estado.DESCARTADA, nombre(email));
        return SugerenciaResponse.from(sugerencias.save(s));
    }

    private SugerenciaParametro pendiente(Long id) {
        SugerenciaParametro s = sugerencias.findById(id)
                .orElseThrow(() -> new NotFoundException("Sugerencia no encontrada: " + id));
        if (s.getEstado() != SugerenciaParametro.Estado.PENDIENTE) {
            throw new ConflictException("Esa sugerencia ya se resolvió.");
        }
        return s;
    }

    // --- HU-36: anomalías ---

    public record AnomaliaResponse(Long id, String tipo, Long articuloId, Long proveedorId, LocalDate periodo,
            BigDecimal valor, BigDecimal esperado, BigDecimal puntaje, String descripcion, String motor,
            boolean revisada, Instant detectadaEn) {

        static AnomaliaResponse from(AnomaliaDetectada a) {
            return new AnomaliaResponse(a.getId(), a.getTipo(), a.getArticuloId(), a.getProveedorId(), a.getPeriodo(),
                    a.getValor(), a.getEsperado(), a.getPuntaje(), a.getDescripcion(), a.getMotor(), a.isRevisada(),
                    a.getDetectadaEn());
        }
    }

    public record DeteccionResponse(int nuevas, String motor, List<AnomaliaResponse> anomalias) {
    }

    @Transactional(readOnly = true)
    public List<AnomaliaResponse> anomalias() {
        return anomalias.recientes().stream().map(AnomaliaResponse::from).toList();
    }

    public AnomaliaResponse marcarRevisada(Long id) {
        AnomaliaDetectada a = anomalias.findById(id)
                .orElseThrow(() -> new NotFoundException("Anomalía no encontrada: " + id));
        a.marcarRevisada();
        return AnomaliaResponse.from(anomalias.save(a));
    }

    /**
     * Consumos de las últimas 4 semanas cerradas fuera de lo normal (z robusto) y recepciones que tardaron más del doble
     * de lo pactado (y al menos 3 días más). Cada hallazgo se guarda y se avisa una sola vez.
     */
    public DeteccionResponse detectar() {
        LocalDate inicio = lunesActual().minusWeeks(SEMANAS_HISTORIA);
        Map<Long, Map<LocalDate, BigDecimal>> consumo = inventario.salidasSemanales(inicio);
        Map<String, double[]> series = new LinkedHashMap<>();
        consumo.forEach((articulo, semanas) -> series.put(articulo.toString(), serie(semanas, inicio, SEMANAS_HISTORIA)));
        var resultado = cliente.detectarAnomalias(series, 4);
        int nuevas = 0;
        Map<Long, Articulo> cache = new HashMap<>();
        for (ServicioIaCliente.AnomaliaSerie hallazgo : resultado.datos()) {
            Long articuloId = Long.valueOf(hallazgo.clave());
            LocalDate lunes = inicio.plusWeeks(hallazgo.anomalia().indice());
            String clave = "CONSUMO:" + articuloId + ":" + lunes;
            if (anomalias.existsByClave(clave)) {
                continue;
            }
            Articulo a = cache.computeIfAbsent(articuloId, id -> articulos.findWithUnidadById(id).orElse(null));
            if (a == null) {
                continue;
            }
            String unidad = a.getUnidadMedida() != null ? " " + a.getUnidadMedida().getSimbolo() : "";
            String descripcion = "El consumo de " + a.getCodigo() + " (" + a.getDescripcion() + ") la semana del "
                    + Formato.fecha(lunes) + " fue " + Formato.numero(BigDecimal.valueOf(hallazgo.anomalia().valor()))
                    + unidad + "; lo habitual es " + Formato.numero(BigDecimal.valueOf(hallazgo.anomalia().esperado()))
                    + unidad + ("ALTO".equals(hallazgo.anomalia().tipo()) ? ". Revisa si hubo un error de registro o una merma."
                            : ". Revisa si se dejó de registrar el consumo.");
            guardarYAvisar(new AnomaliaDetectada("CONSUMO", clave, articuloId, null, lunes,
                    BigDecimal.valueOf(hallazgo.anomalia().valor()), BigDecimal.valueOf(hallazgo.anomalia().esperado()),
                    BigDecimal.valueOf(hallazgo.anomalia().puntaje()), descripcion, resultado.motor()),
                    "Consumo fuera de lo normal: " + a.getCodigo());
            nuevas++;
        }
        for (OrdenCompraService.PlazoReal p : compras.plazosReales()) {
            if (p.diasReales() <= p.diasPactados() * 2 || p.diasReales() - p.diasPactados() < 3
                    || p.recepcion().isBefore(LocalDate.now(ZONA).minusDays(90))) {
                continue;
            }
            String clave = "PLAZO:" + p.proveedorId() + ":" + p.orden() + ":" + p.recepcion();
            if (anomalias.existsByClave(clave)) {
                continue;
            }
            String descripcion = p.proveedor() + " entregó la orden " + p.orden() + " en " + p.diasReales()
                    + " días, cuando lo pactado era " + p.diasPactados() + ". Revisa su plazo de entrega en Proveedores.";
            guardarYAvisar(new AnomaliaDetectada("PLAZO_PROVEEDOR", clave, null, p.proveedorId(), p.recepcion(),
                    BigDecimal.valueOf(p.diasReales()), BigDecimal.valueOf(p.diasPactados()),
                    BigDecimal.valueOf(p.diasReales()).divide(BigDecimal.valueOf(p.diasPactados()), 2, RoundingMode.HALF_UP),
                    descripcion, ServicioIaCliente.MOTOR_LOCAL), "Plazo de proveedor fuera de lo normal: " + p.proveedor());
            nuevas++;
        }
        return new DeteccionResponse(nuevas, resultado.motor(), anomalias());
    }

    private void guardarYAvisar(AnomaliaDetectada anomalia, String titulo) {
        anomalias.save(anomalia);
        notificaciones.notificar(TipoNotificacion.ANOMALIA, SeveridadNotificacion.ADVERTENCIA, titulo,
                anomalia.getDescripcion(), "IA", "ANOMALIA:" + anomalia.getClave(), "/ia?pestana=anomalias",
                "REPORTES_CONSULTAR", true);
    }

    /** Una vez al día revisa las anomalías de las empresas cuyo plan incluye la IA. */
    @Scheduled(cron = "${app.ia.cron:0 30 6 * * *}", zone = "America/La_Paz")
    public void alReloj() {
        empresas.findAll().forEach(e -> {
            try {
                if (!saas.obtenerModulosPorEmpresa(e.getId()).contains("REPORTES_IA")) {
                    return;
                }
                TenantContext.runAs(e.getId(), () -> transaccion.executeWithoutResult(t -> detectar()));
            } catch (RuntimeException ex) {
                LOGGER.warn("No se revisaron las anomalías de la empresa {}: {}", e.getId(), ex.getMessage());
            }
        });
    }

    // --- Apoyo ---

    /** Serie de N semanas desde un lunes, con cero en las semanas sin datos. */
    static double[] serie(Map<LocalDate, BigDecimal> porSemana, LocalDate inicio, int semanas) {
        double[] v = new double[semanas];
        for (int i = 0; i < semanas; i++) {
            BigDecimal valor = porSemana.get(inicio.plusWeeks(i));
            v[i] = valor == null ? 0 : valor.doubleValue();
        }
        return v;
    }

    private static Punto punto(LocalDate lunes, double cantidad, Double inferior, Double superior) {
        return new Punto(lunes.get(IsoFields.WEEK_BASED_YEAR), lunes.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), lunes,
                escala(cantidad), inferior == null ? null : escala(inferior), superior == null ? null : escala(superior));
    }

    private static BigDecimal escala(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    private String nombre(String email) {
        return usuarios.findByEmailIgnoreCase(email).map(u -> (u.getNombre() + " " + u.getApellido()).trim()).orElse(email);
    }
}
