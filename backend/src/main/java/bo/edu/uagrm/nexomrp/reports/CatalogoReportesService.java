package bo.edu.uagrm.nexomrp.reports;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lowagie.text.Document;
import com.lowagie.text.pdf.PdfWriter;
import java.util.LinkedHashMap;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import java.math.RoundingMode;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.mrp.MrpCorrida;
import bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AnaliticaCarteraPedidosDto;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AnaliticaInventarioEvolucionDto;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AnaliticaKardexFlujoDto;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AnaliticaMpsCumplimientoDto;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AnaliticaParetoAbcDto;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.ArticuloAbcReporteItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.CatalogoReporteItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.CategoriaAbcResumen;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.ConsultaQbeGuardadaItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.EstadoPedidoResumen;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.FiltroDefinicion;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.GuardarConsultaQbeRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.ItemEvolucionSemanal;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.KardexMovimientoItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.MpsCumplimientoItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.PedidoClienteReporteItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.PeriodoFlujoKardex;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.ReportePaginadoResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.SemanaMpsResumen;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.TopArticuloCapital;
import bo.edu.uagrm.nexomrp.reports.ValoracionInventarioService.ArticuloValorizado;
import bo.edu.uagrm.nexomrp.reports.ValoracionInventarioService.Valoracion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

@Service
@Transactional(readOnly = true)
public class CatalogoReportesService {

    @PersistenceContext
    private EntityManager entityManager;

    /** Topes para no agotar la memoria; un Kárdex de un año cabe de sobra en el Excel, y el PDF avisa si no entra todo. */
    private static final int MAX_FILAS_EXCEL = 20000;
    private static final int MAX_FILAS_PDF = 2000;

    private final QbeConsultaGuardadaRepository consultaGuardadaRepository;
    private final MrpCorridaRepository corridaRepository;
    private final ValoracionInventarioService valoracionInventario;

    public CatalogoReportesService(
            QbeConsultaGuardadaRepository consultaGuardadaRepository,
            MrpCorridaRepository corridaRepository,
            ValoracionInventarioService valoracionInventario) {
        this.consultaGuardadaRepository = consultaGuardadaRepository;
        this.corridaRepository = corridaRepository;
        this.valoracionInventario = valoracionInventario;
    }


    private Long resolveTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
            throw new IllegalStateException("No se pueden consultar reportes sin contexto de tenant activo");
        }
        return TenantContext.requireTenantId();
    }

    // =========================================================================
    // 1. Catálogo de Reportes Predefinidos (SpE-25)
    // =========================================================================

    public List<CatalogoReporteItem> obtenerCatalogo() {
        List<CatalogoReporteItem> catalogo = new ArrayList<>();

        catalogo.add(new CatalogoReporteItem(
                "INVENTARIO_PROYECTADO",
                "Inventario Proyectado y Quiebres de Stock (MRP)",
                "PLANIFICACION_MRP",
                "Evolución periódica temporal del inventario semana a semana frente a la demanda y recepciones programadas.",
                List.of(
                        new FiltroDefinicion("corridaId", "Corrida MRP", "CORRIDA", List.of(), false),
                        new FiltroDefinicion("clasificacionAbc", "Clasificación ABC", "OPCION", List.of("A", "B", "C"), false),
                        new FiltroDefinicion("origen", "Origen de Suministro", "OPCION", List.of("FABRICADO", "COMPRADO"), false),
                        new FiltroDefinicion("soloFaltantes", "Solo Quiebres Críticos", "BOOLEANO", List.of("true", "false"), false)
                ),
                List.of("XLSX", "PDF")
        ));

        catalogo.add(new CatalogoReporteItem(
                "FALTANTES_CRITICOS",
                "Tablero de Faltantes Críticos y Riesgo de Stockout",
                "PLANIFICACION_MRP",
                "Identificación prioritaria de ítems en peligro de quiebre con semana estimada de déficit y acción recomendada.",
                List.of(
                        new FiltroDefinicion("corridaId", "Corrida MRP", "CORRIDA", List.of(), false),
                        new FiltroDefinicion("clasificacionAbc", "Clase ABC", "OPCION", List.of("A", "B", "C"), false),
                        new FiltroDefinicion("origen", "Origen", "OPCION", List.of("FABRICADO", "COMPRADO"), false)
                ),
                List.of("PDF", "XLSX")
        ));

        catalogo.add(new CatalogoReporteItem(
                "KARDEX_VALORIZADO",
                "Kardex y Movimientos de Inventario Valorizado",
                "INVENTARIOS_ALMACENES",
                "Registro cronológico de entradas, salidas y ajustes de stock con desglose por almacén y costo valorizado.",
                List.of(
                        new FiltroDefinicion("almacenId", "Almacén", "ALMACEN", List.of(), false),
                        new FiltroDefinicion("articuloId", "Artículo", "ARTICULO", List.of(), false),
                        new FiltroDefinicion("tipoMovimiento", "Tipo de Movimiento", "OPCION", List.of("ENTRADA", "SALIDA", "AJUSTE", "TRANSFERENCIA"), false)
                ),
                List.of("XLSX", "PDF")
        ));

        catalogo.add(new CatalogoReporteItem(
                "CATALOGO_ABC",
                "Catálogo de Artículos y Clasificación ABC",
                "CATALOGO_MATERIALES",
                "Padrón maestro de materiales con stocks de seguridad, costos unitarios y valoración estimada de existencias.",
                List.of(
                        new FiltroDefinicion("clasificacionAbc", "Clasificación ABC", "OPCION", List.of("A", "B", "C"), false),
                        new FiltroDefinicion("tipo", "Tipo de Artículo", "OPCION", List.of("PRODUCTO_TERMINADO", "SUBENSAMBLE", "MATERIA_PRIMA", "COMPONENTE"), false),
                        new FiltroDefinicion("origen", "Origen", "OPCION", List.of("FABRICADO", "COMPRADO"), false),
                        new FiltroDefinicion("soloActivos", "Solo Activos", "BOOLEANO", List.of("true", "false"), false)
                ),
                List.of("XLSX", "PDF")
        ));

        catalogo.add(new CatalogoReporteItem(
                "MPS_CUMPLIMIENTO",
                "Plan Maestro de Producción (MPS) y Cumplimiento ATP",
                "PRODUCCION_DEMANDA",
                "Balance comparativo de demanda pronosticada vs pedidos firmes, volumen planificado y Disponible para Prometer.",
                List.of(
                        new FiltroDefinicion("anio", "Año de Planificación", "NUMERO", List.of(), false),
                        new FiltroDefinicion("articuloId", "Artículo PT", "ARTICULO", List.of(), false)
                ),
                List.of("XLSX", "PDF")
        ));

        catalogo.add(new CatalogoReporteItem(
                "PEDIDOS_CLIENTES",
                "Cartera y Estado de Pedidos de Clientes",
                "COMERCIAL_DEMANDA",
                "Seguimiento de pedidos comprometidos, fechas de entrega pactadas, clientes y avance en manufactura.",
                List.of(
                        new FiltroDefinicion("estado", "Estado del Pedido", "OPCION", List.of("BORRADOR", "CONFIRMADO", "EN_PRODUCCION", "COMPLETADO", "CANCELADO"), false),
                        new FiltroDefinicion("cliente", "Nombre de Cliente", "TEXTO", List.of(), false)
                ),
                List.of("XLSX", "PDF")
        ));

        return catalogo;
    }

    // =========================================================================
    // 2. Ejecución Paginada de Reportes Predefinidos
    // =========================================================================

    public ReportePaginadoResponse<KardexMovimientoItem> obtenerKardexMovimientos(
            Long almacenId, Long articuloId, String tipoMovimiento, Integer page, Integer size) {
        return obtenerKardexMovimientos(almacenId, articuloId, tipoMovimiento, null, null, page, size);
    }

    public ReportePaginadoResponse<KardexMovimientoItem> obtenerKardexMovimientos(
            Long almacenId, Long articuloId, String tipoMovimiento, String fechaInicio, String fechaFin, Integer page, Integer size) {

        Long tenantId = resolveTenantId();
        int pagina = (page != null && page >= 0) ? page : 0;
        int tamanio = (size != null && size > 0) ? size : 20;

        StringBuilder where = new StringBuilder(" WHERE m.id_empresa = :tenantId ");
        if (almacenId != null) where.append(" AND m.id_almacen = :almacenId ");
        if (articuloId != null) where.append(" AND m.id_articulo = :articuloId ");
        if (tipoMovimiento != null && !tipoMovimiento.isBlank()) where.append(" AND m.tipo = :tipoMovimiento ");
        if (fechaInicio != null && !fechaInicio.isBlank()) where.append(" AND CAST(m.fecha AS VARCHAR) >= :fechaInicio ");
        if (fechaFin != null && !fechaFin.isBlank()) where.append(" AND CAST(m.fecha AS VARCHAR) <= :fechaFin ");

        Query countQ = entityManager.createNativeQuery("SELECT COUNT(m.id_movimiento) FROM movimiento_inventario m " + where);
        countQ.setParameter("tenantId", tenantId);
        if (almacenId != null) countQ.setParameter("almacenId", almacenId);
        if (articuloId != null) countQ.setParameter("articuloId", articuloId);
        if (tipoMovimiento != null && !tipoMovimiento.isBlank()) countQ.setParameter("tipoMovimiento", tipoMovimiento);
        if (fechaInicio != null && !fechaInicio.isBlank()) countQ.setParameter("fechaInicio", fechaInicio.trim());
        if (fechaFin != null && !fechaFin.isBlank()) countQ.setParameter("fechaFin", fechaFin.trim());

        long totalRegistros = ((Number) countQ.getSingleResult()).longValue();
        int totalPaginas = (int) Math.ceil((double) totalRegistros / tamanio);

        String sql = "SELECT m.id_movimiento, m.fecha, m.tipo, a.codigo, a.descripcion, alm.nombre, m.cantidad, m.motivo, u.nombre " +
                "FROM movimiento_inventario m " +
                "JOIN articulo a ON a.id_articulo = m.id_articulo " +
                "JOIN almacen alm ON alm.id_almacen = m.id_almacen " +
                "JOIN usuario u ON u.id_usuario = m.id_usuario " +
                where + " ORDER BY m.fecha DESC, m.id_movimiento DESC";

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("tenantId", tenantId);
        if (almacenId != null) query.setParameter("almacenId", almacenId);
        if (articuloId != null) query.setParameter("articuloId", articuloId);
        if (tipoMovimiento != null && !tipoMovimiento.isBlank()) query.setParameter("tipoMovimiento", tipoMovimiento);
        if (fechaInicio != null && !fechaInicio.isBlank()) query.setParameter("fechaInicio", fechaInicio.trim());
        if (fechaFin != null && !fechaFin.isBlank()) query.setParameter("fechaFin", fechaFin.trim());
        query.setFirstResult(pagina * tamanio);
        query.setMaxResults(tamanio);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<KardexMovimientoItem> datos = new ArrayList<>();
        for (Object[] r : rows) {
            datos.add(new KardexMovimientoItem(
                    ((Number) r[0]).longValue(),
                    r[1] != null ? r[1].toString() : "",
                    r[2] != null ? r[2].toString() : "",
                    r[3] != null ? r[3].toString() : "",
                    r[4] != null ? r[4].toString() : "",
                    r[5] != null ? r[5].toString() : "",
                    r[6] != null ? new BigDecimal(r[6].toString()) : BigDecimal.ZERO,
                    r[7] != null ? r[7].toString() : "",
                    r[8] != null ? r[8].toString() : ""
            ));
        }

        return new ReportePaginadoResponse<>(
                "KARDEX_VALORIZADO",
                "Kardex y Movimientos de Inventario Valorizado",
                totalRegistros,
                pagina,
                totalPaginas,
                tamanio,
                datos
        );
    }

    public ReportePaginadoResponse<ArticuloAbcReporteItem> obtenerArticulosAbc(
            String clasificacionAbc, String tipo, String origen, Boolean soloActivos, Integer page, Integer size) {

        Long tenantId = resolveTenantId();
        int pagina = (page != null && page >= 0) ? page : 0;
        int tamanio = (size != null && size > 0) ? size : 20;

        StringBuilder where = new StringBuilder(" WHERE a.id_empresa = :tenantId ");
        if (clasificacionAbc != null && !clasificacionAbc.isBlank()) where.append(" AND a.clasificacion_abc = :clasificacionAbc ");
        if (tipo != null && !tipo.isBlank()) where.append(" AND a.tipo = :tipo ");
        if (origen != null && !origen.isBlank()) where.append(" AND a.origen = :origen ");
        if (soloActivos != null && soloActivos) where.append(" AND a.activo = true ");

        Query countQ = entityManager.createNativeQuery("SELECT COUNT(a.id_articulo) FROM articulo a " + where);
        countQ.setParameter("tenantId", tenantId);
        if (clasificacionAbc != null && !clasificacionAbc.isBlank()) countQ.setParameter("clasificacionAbc", clasificacionAbc);
        if (tipo != null && !tipo.isBlank()) countQ.setParameter("tipo", tipo);
        if (origen != null && !origen.isBlank()) countQ.setParameter("origen", origen);

        long totalRegistros = ((Number) countQ.getSingleResult()).longValue();
        int totalPaginas = (int) Math.ceil((double) totalRegistros / tamanio);

        String sql = "SELECT a.id_articulo, a.codigo, a.descripcion, u.simbolo, a.tipo, a.origen, a.clasificacion_abc, " +
                "COALESCE(p.stock_seguridad, 0), COALESCE(p.lote_minimo, 0), " +
                "COALESCE((SELECT SUM(s.cantidad_disponible) FROM stock s WHERE s.id_articulo = a.id_articulo AND s.id_empresa = :tenantId), 0) AS stock_total " +
                "FROM articulo a " +
                "LEFT JOIN unidad_medida u ON u.id_unidad = a.id_unidad " +
                "LEFT JOIN parametro_planificacion p ON p.id_articulo = a.id_articulo AND p.id_empresa = :tenantId " +
                where + " ORDER BY a.clasificacion_abc ASC, a.codigo ASC";

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("tenantId", tenantId);
        if (clasificacionAbc != null && !clasificacionAbc.isBlank()) query.setParameter("clasificacionAbc", clasificacionAbc);
        if (tipo != null && !tipo.isBlank()) query.setParameter("tipo", tipo);
        if (origen != null && !origen.isBlank()) query.setParameter("origen", origen);
        query.setFirstResult(pagina * tamanio);
        query.setMaxResults(tamanio);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        Map<Long, BigDecimal> costos = valoracionInventario.costosUnitarios(tenantId);
        List<ArticuloAbcReporteItem> datos = new ArrayList<>();
        for (Object[] r : rows) {
            Long idArticulo = ((Number) r[0]).longValue();
            BigDecimal costo = costos.get(idArticulo);
            BigDecimal stock = r[9] != null ? new BigDecimal(r[9].toString()) : BigDecimal.ZERO;

            datos.add(new ArticuloAbcReporteItem(
                    idArticulo,
                    r[1] != null ? r[1].toString() : "",
                    r[2] != null ? r[2].toString() : "",
                    r[3] != null ? r[3].toString() : "und",
                    r[4] != null ? r[4].toString() : "",
                    r[5] != null ? r[5].toString() : "",
                    r[6] != null ? r[6].toString() : "C",
                    costo,
                    r[7] != null ? new BigDecimal(r[7].toString()) : BigDecimal.ZERO,
                    r[8] != null ? new BigDecimal(r[8].toString()) : BigDecimal.ZERO,
                    stock,
                    ValoracionInventarioService.valorDe(stock, costo)
            ));
        }

        return new ReportePaginadoResponse<>(
                "CATALOGO_ABC",
                "Catálogo de Artículos y Clasificación ABC",
                totalRegistros,
                pagina,
                totalPaginas,
                tamanio,
                datos
        );
    }

    public ReportePaginadoResponse<MpsCumplimientoItem> obtenerMpsCumplimiento(
            Integer anio, Long articuloId, Integer page, Integer size) {

        Long tenantId = resolveTenantId();
        int pagina = (page != null && page >= 0) ? page : 0;
        int tamanio = (size != null && size > 0) ? size : 20;

        StringBuilder where = new StringBuilder(" WHERE m.id_empresa = :tenantId ");
        if (anio != null) where.append(" AND m.anio = :anio ");
        if (articuloId != null) where.append(" AND m.id_articulo = :articuloId ");

        Query countQ = entityManager.createNativeQuery("SELECT COUNT(m.id_mps) FROM plan_maestro_produccion m " + where);
        countQ.setParameter("tenantId", tenantId);
        if (anio != null) countQ.setParameter("anio", anio);
        if (articuloId != null) countQ.setParameter("articuloId", articuloId);

        long totalRegistros = ((Number) countQ.getSingleResult()).longValue();
        int totalPaginas = (int) Math.ceil((double) totalRegistros / tamanio);

        String sql = "SELECT m.id_mps, m.semana_periodo, m.anio, a.codigo, a.descripcion, " +
                "COALESCE(m.cantidad_pronosticada, 0), COALESCE(m.cantidad_pedidos_firmes, 0), " +
                "m.cantidad_mps_final, COALESCE(m.disponible_para_prometer, 0) " +
                "FROM plan_maestro_produccion m " +
                "JOIN articulo a ON a.id_articulo = m.id_articulo " +
                where + " ORDER BY m.anio ASC, m.semana_periodo ASC, a.codigo ASC";

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("tenantId", tenantId);
        if (anio != null) query.setParameter("anio", anio);
        if (articuloId != null) query.setParameter("articuloId", articuloId);
        query.setFirstResult(pagina * tamanio);
        query.setMaxResults(tamanio);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<MpsCumplimientoItem> datos = new ArrayList<>();
        for (Object[] r : rows) {
            datos.add(new MpsCumplimientoItem(
                    ((Number) r[0]).longValue(),
                    ((Number) r[1]).intValue(),
                    ((Number) r[2]).intValue(),
                    r[3] != null ? r[3].toString() : "",
                    r[4] != null ? r[4].toString() : "",
                    new BigDecimal(r[5].toString()),
                    new BigDecimal(r[6].toString()),
                    new BigDecimal(r[7].toString()),
                    new BigDecimal(r[8].toString())
            ));
        }

        return new ReportePaginadoResponse<>(
                "MPS_CUMPLIMIENTO",
                "Plan Maestro de Producción (MPS) y Cumplimiento ATP",
                totalRegistros,
                pagina,
                totalPaginas,
                tamanio,
                datos
        );
    }

    public ReportePaginadoResponse<PedidoClienteReporteItem> obtenerPedidosClientes(
            String estado, String cliente, Integer page, Integer size) {

        Long tenantId = resolveTenantId();
        int pagina = (page != null && page >= 0) ? page : 0;
        int tamanio = (size != null && size > 0) ? size : 20;

        StringBuilder where = new StringBuilder(" WHERE p.id_empresa = :tenantId ");
        if (estado != null && !estado.isBlank()) where.append(" AND p.estado = :estado ");
        if (cliente != null && !cliente.isBlank()) where.append(" AND LOWER(p.cliente) LIKE LOWER(:cliente) ");

        Query countQ = entityManager.createNativeQuery("SELECT COUNT(p.id_pedido) FROM pedido_cliente p " + where);
        countQ.setParameter("tenantId", tenantId);
        if (estado != null && !estado.isBlank()) countQ.setParameter("estado", estado);
        if (cliente != null && !cliente.isBlank()) countQ.setParameter("cliente", "%" + cliente.trim() + "%");

        long totalRegistros = ((Number) countQ.getSingleResult()).longValue();
        int totalPaginas = (int) Math.ceil((double) totalRegistros / tamanio);

        String sql = "SELECT p.id_pedido, p.codigo_pedido, p.cliente, p.fecha_emision, p.fecha_comprometida, p.estado, " +
                "COUNT(d.id_pedido_detalle), COALESCE(SUM(d.cantidad), 0) " +
                "FROM pedido_cliente p " +
                "LEFT JOIN pedido_cliente_detalle d ON d.id_pedido = p.id_pedido " +
                where + " GROUP BY p.id_pedido, p.codigo_pedido, p.cliente, p.fecha_emision, p.fecha_comprometida, p.estado " +
                "ORDER BY p.fecha_emision DESC, p.id_pedido DESC";

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("tenantId", tenantId);
        if (estado != null && !estado.isBlank()) query.setParameter("estado", estado);
        if (cliente != null && !cliente.isBlank()) query.setParameter("cliente", "%" + cliente.trim() + "%");
        query.setFirstResult(pagina * tamanio);
        query.setMaxResults(tamanio);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<PedidoClienteReporteItem> datos = new ArrayList<>();
        for (Object[] r : rows) {
            datos.add(new PedidoClienteReporteItem(
                    ((Number) r[0]).longValue(),
                    r[1] != null ? r[1].toString() : "",
                    r[2] != null ? r[2].toString() : "",
                    r[3] != null ? r[3].toString() : "",
                    r[4] != null ? r[4].toString() : "",
                    r[5] != null ? r[5].toString() : "",
                    ((Number) r[6]).intValue(),
                    new BigDecimal(r[7].toString())
            ));
        }

        return new ReportePaginadoResponse<>(
                "PEDIDOS_CLIENTES",
                "Cartera y Estado de Pedidos de Clientes",
                totalRegistros,
                pagina,
                totalPaginas,
                tamanio,
                datos
        );
    }

    // =========================================================================
    // 3. Exportación Binaria Excel y PDF Universal para Reportes Generales (SpE-29)
    // =========================================================================

    public byte[] exportarReporteGeneralExcel(String codigoReporte, Map<String, String> filtros) {
        exigirExportable(codigoReporte);
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Reporte");

            // Estilos
            XSSFCellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFillForegroundColor(new XSSFColor(new Color(30, 58, 138), null)); // Azul corporativo
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            XSSFFont font = workbook.createFont();
            font.setBold(true);
            font.setColor(new XSSFColor(Color.WHITE, null));
            headerStyle.setFont(font);

            XSSFCellStyle dataStyle = workbook.createCellStyle();
            dataStyle.setBorderBottom(BorderStyle.THIN);
            dataStyle.setBorderTop(BorderStyle.THIN);
            dataStyle.setBorderRight(BorderStyle.THIN);
            dataStyle.setBorderLeft(BorderStyle.THIN);

            List<String> headers = new ArrayList<>();
            List<List<Object>> rows = new ArrayList<>();

            switch (codigoReporte.toUpperCase()) {
                case "CATALOGO_ABC" -> {
                    String moneda = valoracionInventario.moneda();
                    headers = List.of("Código", "Descripción", "Unidad", "Tipo", "Origen", "Clase ABC", "Costo Unit. (" + moneda + ")", "Stock Seg.", "Stock Actual", "Valor Total (" + moneda + ")");
                    var res = obtenerArticulosAbc(filtros.get("clasificacionAbc"), filtros.get("tipo"), filtros.get("origen"), Boolean.parseBoolean(filtros.get("soloActivos")), 0, MAX_FILAS_EXCEL);
                    for (var it : res.datos()) {
                        rows.add(Arrays.asList(it.codigo(), it.descripcion(), it.unidad(), TextoLegible.de(it.tipo()), TextoLegible.de(it.origen()), it.clasificacionAbc(), it.costoUnitario(), it.stockSeguridad(), it.stockActual(), it.valorTotalEstimado()));
                    }
                }
                case "KARDEX_VALORIZADO", "KARDEX_MOVIMIENTOS" -> {
                    headers = List.of("Fecha", "Tipo", "Código", "Artículo", "Almacén", "Cantidad", "Motivo", "Usuario");
                    var res = kardexParaExportar(filtros, MAX_FILAS_EXCEL);
                    for (var it : res.datos()) {
                        rows.add(List.of(TextoLegible.fecha(it.fecha()), TextoLegible.de(it.tipoMovimiento()), it.codigoArticulo(), it.nombreArticulo(), it.nombreAlmacen(), it.cantidad(), it.motivo(), it.usuarioNombre()));
                    }
                }
                case "MPS_CUMPLIMIENTO" -> {
                    headers = List.of("Semana", "Año", "Código", "Artículo", "Pronóstico", "Pedidos Firmes", "MPS Final", "ATP");
                    var res = mpsParaExportar(filtros, MAX_FILAS_EXCEL);
                    for (var it : res.datos()) {
                        rows.add(List.of(it.semana(), it.anio(), it.codigoArticulo(), it.nombreArticulo(), it.pronostico(), it.pedidosFirmes(), it.mpsFinal(), it.disponibleParaPrometer()));
                    }
                }
                case "PEDIDOS_CLIENTES" -> {
                    headers = List.of("Código Pedido", "Cliente", "Emisión", "Comprometida", "Estado", "Líneas", "Cantidad Total");
                    var res = obtenerPedidosClientes(filtros.get("estado"), filtros.get("cliente"), 0, MAX_FILAS_EXCEL);
                    for (var it : res.datos()) {
                        rows.add(List.of(it.codigoPedido(), it.cliente(), TextoLegible.fecha(it.fechaEmision()), TextoLegible.fecha(it.fechaComprometida()), TextoLegible.de(it.estado()), it.totalLineas(), it.cantidadTotal()));
                    }
                }
            }

            // Escribir cabecera
            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(24);
            for (int i = 0; i < headers.size(); i++) {
                var cell = headerRow.createCell(i);
                cell.setCellValue(headers.get(i));
                cell.setCellStyle(headerStyle);
            }

            // Escribir filas
            int rIdx = 1;
            for (var rData : rows) {
                Row row = sheet.createRow(rIdx++);
                for (int cIdx = 0; cIdx < rData.size(); cIdx++) {
                    var cell = row.createCell(cIdx);
                    Object val = rData.get(cIdx);
                    if (val instanceof Number n) {
                        cell.setCellValue(n.doubleValue());
                    } else if (val != null) {
                        cell.setCellValue(val.toString());
                    }
                    cell.setCellStyle(dataStyle);
                }
            }

            for (int i = 0; i < headers.size(); i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Error al generar reporte Excel para " + codigoReporte + ": " + e.getMessage(), e);
        }
    }

    /** Inventario proyectado y faltantes se descargan por su propia ruta, con la corrida elegida. */
    private static void exigirExportable(String codigoReporte) {
        if (!java.util.Set.of("CATALOGO_ABC", "KARDEX_VALORIZADO", "KARDEX_MOVIMIENTOS", "MPS_CUMPLIMIENTO", "PEDIDOS_CLIENTES")
                .contains(codigoReporte.toUpperCase())) {
            throw new bo.edu.uagrm.nexomrp.common.BadRequestException("Este reporte no se exporta desde aquí: " + codigoReporte);
        }
    }

    private static String nombreReporte(String codigoReporte) {
        return switch (codigoReporte.toUpperCase()) {
            case "CATALOGO_ABC" -> "Catálogo de Artículos Valorizado ABC";
            case "KARDEX_VALORIZADO", "KARDEX_MOVIMIENTOS" -> "Kárdex de Movimientos";
            case "MPS_CUMPLIMIENTO" -> "Programa Maestro de Producción (MPS)";
            case "PEDIDOS_CLIENTES" -> "Cartera de Pedidos de Clientes";
            default -> TextoLegible.de(codigoReporte);
        };
    }

    /** Excel y PDF leen los filtros aquí, para que un formato no respete lo que el otro ignora. */
    private ReportePaginadoResponse<KardexMovimientoItem> kardexParaExportar(Map<String, String> filtros, int maxFilas) {
        return obtenerKardexMovimientos(
                numeroDe(filtros, "almacenId", Long::valueOf),
                numeroDe(filtros, "articuloId", Long::valueOf),
                filtros.get("tipoMovimiento"),
                filtros.get("fechaInicio"),
                filtros.get("fechaFin"),
                0,
                maxFilas);
    }

    private ReportePaginadoResponse<MpsCumplimientoItem> mpsParaExportar(Map<String, String> filtros, int maxFilas) {
        return obtenerMpsCumplimiento(
                numeroDe(filtros, "anio", Integer::valueOf),
                numeroDe(filtros, "articuloId", Long::valueOf),
                0,
                maxFilas);
    }

    /** Vacío es "todos". Un valor que no es número se rechaza, igual que en la consulta: nunca se ignora en silencio. */
    private static <T> T numeroDe(Map<String, String> filtros, String filtro, Function<String, T> convertir) {
        String valor = filtros.get(filtro);
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return convertir.apply(valor.trim());
        } catch (NumberFormatException e) {
            throw new BadRequestException("Revisa los filtros del reporte: \"" + valor.trim() + "\" no es un número.");
        }
    }

    public byte[] exportarReporteGeneralPdf(String codigoReporte, Map<String, String> filtros) {
        exigirExportable(codigoReporte);
        Document document = new Document(PageSize.A4.rotate(), 20, 20, 25, 36);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            PdfPiePaginaHelper.instalar(writer);
            document.open();

            Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, new Color(15, 23, 42));
            Font fontHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
            Font fontData = FontFactory.getFont(FontFactory.HELVETICA, 8, new Color(51, 65, 85));

            Paragraph titulo = new Paragraph("NexoMRP — Reporte Oficial: " + nombreReporte(codigoReporte), fontTitulo);
            titulo.setSpacingAfter(10);
            document.add(titulo);

            List<String> headers = new ArrayList<>();
            List<List<Object>> rows = new ArrayList<>();
            long totalRegistros = 0;

            switch (codigoReporte.toUpperCase()) {
                case "CATALOGO_ABC" -> {
                    String moneda = valoracionInventario.moneda();
                    headers = List.of("Código", "Descripción", "Unidad", "Tipo", "Clase", "Costo (" + moneda + ")", "Stock Seg.", "Stock", "Valor Est. (" + moneda + ")");
                    var res = obtenerArticulosAbc(filtros.get("clasificacionAbc"), filtros.get("tipo"), filtros.get("origen"), Boolean.parseBoolean(filtros.get("soloActivos")), 0, MAX_FILAS_PDF);
                    totalRegistros = res.totalRegistros();
                    for (var it : res.datos()) {
                        rows.add(Arrays.asList(it.codigo(), it.descripcion(), it.unidad(), TextoLegible.de(it.tipo()), it.clasificacionAbc(), it.costoUnitario(), it.stockSeguridad(), it.stockActual(), it.valorTotalEstimado()));
                    }
                }
                case "KARDEX_VALORIZADO", "KARDEX_MOVIMIENTOS" -> {
                    headers = List.of("Fecha", "Tipo", "Código", "Artículo", "Almacén", "Cantidad", "Motivo", "Usuario");
                    var res = kardexParaExportar(filtros, MAX_FILAS_PDF);
                    totalRegistros = res.totalRegistros();
                    for (var it : res.datos()) {
                        rows.add(List.of(TextoLegible.fecha(it.fecha()), TextoLegible.de(it.tipoMovimiento()), it.codigoArticulo(), it.nombreArticulo(), it.nombreAlmacen(), it.cantidad(), it.motivo(), it.usuarioNombre()));
                    }
                }
                case "MPS_CUMPLIMIENTO" -> {
                    headers = List.of("Sem.", "Año", "Código", "Artículo", "Pronóstico", "Firmes", "MPS", "ATP");
                    var res = mpsParaExportar(filtros, MAX_FILAS_PDF);
                    totalRegistros = res.totalRegistros();
                    for (var it : res.datos()) {
                        rows.add(List.of(it.semana(), it.anio(), it.codigoArticulo(), it.nombreArticulo(), it.pronostico(), it.pedidosFirmes(), it.mpsFinal(), it.disponibleParaPrometer()));
                    }
                }
                case "PEDIDOS_CLIENTES" -> {
                    headers = List.of("Pedido", "Cliente", "Emisión", "Compromiso", "Estado", "Líneas", "Total Uds");
                    var res = obtenerPedidosClientes(filtros.get("estado"), filtros.get("cliente"), 0, MAX_FILAS_PDF);
                    totalRegistros = res.totalRegistros();
                    for (var it : res.datos()) {
                        rows.add(List.of(it.codigoPedido(), it.cliente(), TextoLegible.fecha(it.fechaEmision()), TextoLegible.fecha(it.fechaComprometida()), TextoLegible.de(it.estado()), it.totalLineas(), it.cantidadTotal()));
                    }
                }
            }

            PdfPTable table = new PdfPTable(headers.size());
            table.setWidthPercentage(100);
            table.setSpacingBefore(5);

            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, fontHeader));
                cell.setBackgroundColor(new Color(30, 58, 138));
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                cell.setPadding(5);
                table.addCell(cell);
            }

            for (var rowData : rows) {
                for (Object val : rowData) {
                    PdfPCell cell = new PdfPCell(new Phrase(TextoLegible.dato(val), fontData));
                    cell.setPadding(4);
                    cell.setHorizontalAlignment(val instanceof Number ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
                    table.addCell(cell);
                }
            }

            document.add(table);
            if (totalRegistros > rows.size()) {
                document.add(new Paragraph("Se muestran " + rows.size() + " de " + totalRegistros
                        + " registros. El archivo de Excel los trae todos.", fontData));
            }
            document.close();
            return out.toByteArray();
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Error al generar reporte PDF para " + codigoReporte + ": " + e.getMessage(), e);
        }
    }

    // =========================================================================
    // 4. Gestión de Consultas Dinámicas Guardadas QBE (SpE-26)
    // =========================================================================

    public List<ConsultaQbeGuardadaItem> listarConsultasGuardadas() {
        Long tenantId = resolveTenantId();
        List<QbeConsultaGuardada> lista = consultaGuardadaRepository.findAllByIdEmpresaOrderByFechaCreacionDesc(tenantId);
        List<ConsultaQbeGuardadaItem> dtos = new ArrayList<>();
        for (QbeConsultaGuardada c : lista) {
            dtos.add(new ConsultaQbeGuardadaItem(
                    c.getId(),
                    c.getNombre(),
                    c.getDescripcion(),
                    c.getEntidad(),
                    c.getConfiguracionJson(),
                    c.getUsuarioEmail(),
                    c.getFechaCreacion()
            ));
        }
        return dtos;
    }

    @Transactional
    public ConsultaQbeGuardadaItem guardarConsulta(GuardarConsultaQbeRequest request, String usuarioEmail) {
        Long tenantId = resolveTenantId();
        if (request.nombre() == null || request.nombre().isBlank() || request.nombre().trim().length() > 120) {
            throw new bo.edu.uagrm.nexomrp.common.BadRequestException(
                    "Escribe un nombre de hasta 120 caracteres para la consulta.");
        }
        if (request.entidad() == null || request.entidad().isBlank() || request.configuracionJson() == null) {
            throw new bo.edu.uagrm.nexomrp.common.BadRequestException("La consulta a guardar está incompleta.");
        }
        QbeConsultaGuardada entidad = new QbeConsultaGuardada(
                tenantId,
                request.nombre().trim(),
                request.descripcion(),
                request.entidad(),
                request.configuracionJson(),
                usuarioEmail
        );
        entidad = consultaGuardadaRepository.save(entidad);
        return new ConsultaQbeGuardadaItem(
                entidad.getId(),
                entidad.getNombre(),
                entidad.getDescripcion(),
                entidad.getEntidad(),
                entidad.getConfiguracionJson(),
                entidad.getUsuarioEmail(),
                entidad.getFechaCreacion()
        );
    }

    @Transactional
    public void eliminarConsultaGuardada(Long id) {
        Long tenantId = resolveTenantId();
        QbeConsultaGuardada entidad = consultaGuardadaRepository.findByIdAndIdEmpresa(id, tenantId)
                .orElseThrow(() -> new NotFoundException("Consulta guardada no encontrada: " + id));
        consultaGuardadaRepository.delete(entidad);
    }

    // =========================================================================
    // 5. Consultas Analíticas para Gráficas y Soporte a la Toma de Decisiones
    // =========================================================================

    public AnaliticaInventarioEvolucionDto obtenerAnaliticaInventario(
            Long corridaId, Long articuloId, Integer horizonteSemanas) {

        Long tenantId = resolveTenantId();

        MrpCorrida corrida;
        if (corridaId != null) {
            corrida = corridaRepository.findByIdAndEmpresaId(corridaId, tenantId)
                    .orElse(null);
        } else {
            corrida = corridaRepository.corridaVigente(tenantId).orElse(null);
        }

        if (corrida == null) {
            return new AnaliticaInventarioEvolucionDto(
                    null, "Sin Ejecución MRP", null, null, List.of());
        }

        int limite = (horizonteSemanas != null && horizonteSemanas > 0) ? horizonteSemanas : 12;

        String articuloCodigo = null;
        String articuloDescripcion = null;

        String sql;
        if (articuloId != null) {
            sql = "SELECT m.periodo_semana, m.anio, NULL, " +
                    "COALESCE(m.inventario_proyectado, 0), COALESCE(p.stock_seguridad, 0), " +
                    "COALESCE(m.necesidades_brutas, 0), COALESCE(m.recepciones_programadas, 0), " +
                    "CASE WHEN m.inventario_proyectado < 0 THEN 1 ELSE 0 END AS es_quiebre, " +
                    "a.codigo, a.descripcion " +
                    "FROM mrp_matriz_periodo m " +
                    "JOIN articulo a ON a.id_articulo = m.id_articulo " +
                    "LEFT JOIN parametro_planificacion p ON p.id_articulo = a.id_articulo AND p.id_empresa = :tenantId " +
                    "WHERE m.id_corrida = :corridaId AND m.id_articulo = :articuloId " +
                    "ORDER BY m.anio ASC, m.periodo_semana ASC";
        } else {
            sql = "SELECT m.periodo_semana, m.anio, NULL, " +
                    "COALESCE(SUM(m.inventario_proyectado), 0), COALESCE(SUM(p.stock_seguridad), 0), " +
                    "COALESCE(SUM(m.necesidades_brutas), 0), COALESCE(SUM(m.recepciones_programadas), 0), " +
                    "COALESCE(SUM(CASE WHEN m.inventario_proyectado < 0 THEN 1 ELSE 0 END), 0) AS total_quiebres, " +
                    "'CONSOLIDADO', 'Inventario Total de Fábrica' " +
                    "FROM mrp_matriz_periodo m " +
                    "JOIN mrp_corrida c ON c.id_corrida = m.id_corrida AND c.id_empresa = :tenantId " +
                    "LEFT JOIN parametro_planificacion p ON p.id_articulo = m.id_articulo AND p.id_empresa = :tenantId " +
                    "WHERE m.id_corrida = :corridaId " +
                    "GROUP BY m.periodo_semana, m.anio " +
                    "ORDER BY m.anio ASC, m.periodo_semana ASC";
        }

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("tenantId", tenantId);
        query.setParameter("corridaId", corrida.getId());
        if (articuloId != null) {
            query.setParameter("articuloId", articuloId);
        }
        query.setMaxResults(limite);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<ItemEvolucionSemanal> periodos = new ArrayList<>();

        for (Object[] r : rows) {
            if (articuloCodigo == null && r[8] != null) {
                articuloCodigo = r[8].toString();
                articuloDescripcion = r[9] != null ? r[9].toString() : "";
            }

            periodos.add(new ItemEvolucionSemanal(
                    ((Number) r[0]).intValue(),
                    ((Number) r[1]).intValue(),
                    inicioSemana(((Number) r[1]).intValue(), ((Number) r[0]).intValue()),
                    new BigDecimal(r[3].toString()).setScale(2, RoundingMode.HALF_UP),
                    new BigDecimal(r[4].toString()).setScale(2, RoundingMode.HALF_UP),
                    new BigDecimal(r[5].toString()).setScale(2, RoundingMode.HALF_UP),
                    new BigDecimal(r[6].toString()).setScale(2, RoundingMode.HALF_UP),
                    ((Number) r[7]).intValue()
            ));
        }

        return new AnaliticaInventarioEvolucionDto(
                corrida.getId(),
                corrida.getCodigo(),
                articuloCodigo != null ? articuloCodigo : "PLANTA",
                articuloDescripcion != null ? articuloDescripcion : "Planta Consolidada",
                periodos
        );
    }

    /** Lunes de la semana ISO: la matriz MRP guarda el año y la semana, no la fecha. */
    private static String inicioSemana(int anio, int semana) {
        return LocalDate.of(anio, 1, 4)
                .with(WeekFields.ISO.weekOfWeekBasedYear(), semana)
                .with(WeekFields.ISO.dayOfWeek(), DayOfWeek.MONDAY.getValue())
                .toString();
    }

    public AnaliticaParetoAbcDto obtenerAnaliticaParetoAbc() {
        Long tenantId = resolveTenantId();
        Valoracion valoracion = valoracionInventario.valorarExistencias(tenantId);
        BigDecimal capitalTotal = valoracion.valorTotal();

        // 1. Resumen por Clase ABC
        Map<String, List<ArticuloValorizado>> porClase = new TreeMap<>();
        for (ArticuloValorizado articulo : valoracion.articulos()) {
            porClase.computeIfAbsent(articulo.clase(), clase -> new ArrayList<>()).add(articulo);
        }

        List<CategoriaAbcResumen> catList = new ArrayList<>();
        for (var entrada : porClase.entrySet()) {
            BigDecimal val = entrada.getValue().stream()
                    .map(ArticuloValorizado::valor)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal pct = BigDecimal.ZERO;
            if (capitalTotal.compareTo(BigDecimal.ZERO) > 0) {
                pct = val.multiply(BigDecimal.valueOf(100)).divide(capitalTotal, 1, RoundingMode.HALF_UP);
            }
            catList.add(new CategoriaAbcResumen(entrada.getKey(), entrada.getValue().size(), val, pct));
        }

        // 2. Top Artículos para Curva de Pareto 80/20: solo los que retienen valor
        List<ArticuloValorizado> mayores = valoracion.articulos().stream()
                .filter(a -> a.valor() != null && a.valor().signum() > 0)
                .sorted(Comparator.comparing(ArticuloValorizado::valor).reversed()
                        .thenComparing(ArticuloValorizado::codigo))
                .limit(15)
                .toList();

        List<TopArticuloCapital> topList = new ArrayList<>();
        BigDecimal acumulado = BigDecimal.ZERO;
        for (ArticuloValorizado articulo : mayores) {
            acumulado = acumulado.add(articulo.valor());
            BigDecimal pctAcumulado = acumulado.multiply(BigDecimal.valueOf(100)).divide(capitalTotal, 1, RoundingMode.HALF_UP);

            topList.add(new TopArticuloCapital(
                    articulo.codigo(),
                    articulo.descripcion(),
                    articulo.clase(),
                    articulo.existencia().setScale(2, RoundingMode.HALF_UP),
                    articulo.costoUnitario(),
                    articulo.valor(),
                    pctAcumulado
            ));
        }

        return new AnaliticaParetoAbcDto(
                capitalTotal.setScale(2, RoundingMode.HALF_UP),
                valoracion.moneda(),
                valoracion.articulosSinCosto(),
                valoracion.articulos().size(),
                catList,
                topList
        );
    }

    public AnaliticaMpsCumplimientoDto obtenerAnaliticaMps(Integer anio, Long articuloId) {
        Long tenantId = resolveTenantId();
        int anioEvaluado = (anio != null && anio > 2000) ? anio : LocalDate.now().getYear();

        StringBuilder where = new StringBuilder(" WHERE m.id_empresa = :tenantId AND m.anio = :anio ");
        if (articuloId != null) {
            where.append(" AND m.id_articulo = :articuloId ");
        }

        String sql = "SELECT m.semana_periodo, m.anio, " +
                "COALESCE(SUM(m.cantidad_pronosticada), 0) AS pronostico, " +
                "COALESCE(SUM(m.cantidad_pedidos_firmes), 0) AS pedidos_firmes, " +
                "COALESCE(SUM(m.cantidad_mps_final), 0) AS mps_final, " +
                "COALESCE(SUM(m.disponible_para_prometer), 0) AS atp " +
                "FROM plan_maestro_produccion m " +
                where + " GROUP BY m.semana_periodo, m.anio ORDER BY m.semana_periodo ASC";

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("tenantId", tenantId);
        query.setParameter("anio", anioEvaluado);
        if (articuloId != null) {
            query.setParameter("articuloId", articuloId);
        }

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<SemanaMpsResumen> semanas = new ArrayList<>();

        BigDecimal totalPronostico = BigDecimal.ZERO;
        BigDecimal totalPedidos = BigDecimal.ZERO;
        BigDecimal totalMps = BigDecimal.ZERO;

        for (Object[] r : rows) {
            BigDecimal pron = new BigDecimal(r[2].toString()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal firm = new BigDecimal(r[3].toString()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal mps = new BigDecimal(r[4].toString()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal atp = new BigDecimal(r[5].toString()).setScale(2, RoundingMode.HALF_UP);

            totalPronostico = totalPronostico.add(pron);
            totalPedidos = totalPedidos.add(firm);
            totalMps = totalMps.add(mps);

            boolean sobrecarga = firm.compareTo(mps) > 0;

            semanas.add(new SemanaMpsResumen(
                    ((Number) r[0]).intValue(),
                    ((Number) r[1]).intValue(),
                    pron,
                    firm,
                    mps,
                    atp,
                    sobrecarga
            ));
        }

        return new AnaliticaMpsCumplimientoDto(
                anioEvaluado,
                totalPronostico,
                totalPedidos,
                totalMps,
                semanas
        );
    }

    public AnaliticaKardexFlujoDto obtenerAnaliticaKardexFlujo(
            Long almacenId, String fechaInicio, String fechaFin) {

        Long tenantId = resolveTenantId();

        StringBuilder where = new StringBuilder(" WHERE m.id_empresa = :tenantId ");
        if (almacenId != null) {
            where.append(" AND m.id_almacen = :almacenId ");
        }
        if (fechaInicio != null && !fechaInicio.isBlank()) {
            where.append(" AND CAST(m.fecha AS VARCHAR) >= :fechaInicio ");
        }
        if (fechaFin != null && !fechaFin.isBlank()) {
            where.append(" AND CAST(m.fecha AS VARCHAR) <= :fechaFin ");
        }

        String sql = "SELECT SUBSTRING(CAST(m.fecha AS VARCHAR), 1, 7) AS periodo, " +
                "COALESCE(SUM(CASE WHEN CAST(m.tipo AS VARCHAR) = 'ENTRADA' OR CAST(m.tipo AS VARCHAR) = 'AJUSTE_POSITIVO' THEN m.cantidad ELSE 0 END), 0) AS entradas, " +
                "COALESCE(SUM(CASE WHEN CAST(m.tipo AS VARCHAR) = 'SALIDA' OR CAST(m.tipo AS VARCHAR) = 'AJUSTE_NEGATIVO' THEN m.cantidad ELSE 0 END), 0) AS salidas, " +
                "COALESCE(SUM(CASE WHEN CAST(m.tipo AS VARCHAR) LIKE 'AJUSTE%' THEN m.cantidad ELSE 0 END), 0) AS ajustes " +
                "FROM movimiento_inventario m " +
                where + " GROUP BY SUBSTRING(CAST(m.fecha AS VARCHAR), 1, 7) " +
                "ORDER BY periodo ASC";

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("tenantId", tenantId);
        if (almacenId != null) query.setParameter("almacenId", almacenId);
        if (fechaInicio != null && !fechaInicio.isBlank()) query.setParameter("fechaInicio", fechaInicio.trim());
        if (fechaFin != null && !fechaFin.isBlank()) query.setParameter("fechaFin", fechaFin.trim());

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<PeriodoFlujoKardex> series = new ArrayList<>();

        BigDecimal totalEntradas = BigDecimal.ZERO;
        BigDecimal totalSalidas = BigDecimal.ZERO;

        for (Object[] r : rows) {
            String per = r[0] != null ? r[0].toString() : "N/D";
            BigDecimal ent = new BigDecimal(r[1].toString()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal sal = new BigDecimal(r[2].toString()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal aju = new BigDecimal(r[3].toString()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal balance = ent.subtract(sal);

            totalEntradas = totalEntradas.add(ent);
            totalSalidas = totalSalidas.add(sal);

            series.add(new PeriodoFlujoKardex(per, ent, sal, balance, aju));
        }

        return new AnaliticaKardexFlujoDto(
                totalEntradas,
                totalSalidas,
                totalEntradas.subtract(totalSalidas),
                series
        );
    }

    public AnaliticaCarteraPedidosDto obtenerAnaliticaCarteraPedidos() {
        Long tenantId = resolveTenantId();

        String sql = "SELECT p.estado, CAST(p.fecha_comprometida AS VARCHAR), " +
                "COALESCE(SUM(d.cantidad), 0) " +
                "FROM pedido_cliente p " +
                "LEFT JOIN pedido_cliente_detalle d ON d.id_pedido = p.id_pedido " +
                "WHERE p.id_empresa = :tenantId " +
                "GROUP BY p.id_pedido, p.estado, p.fecha_comprometida";

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("tenantId", tenantId);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();

        long totalPedidos = rows.size();
        long pedidosATiempo = 0;
        long pedidosEnRiesgo = 0;
        long pedidosAtrasados = 0;
        long pedidosCompletados = 0;
        BigDecimal totalUnidades = BigDecimal.ZERO;

        LocalDate hoy = LocalDate.now();
        LocalDate limiteRiesgo = hoy.plusDays(7);

        Map<String, Long> countPorEstado = new LinkedHashMap<>();
        Map<String, BigDecimal> udsPorEstado = new LinkedHashMap<>();

        for (Object[] r : rows) {
            String estado = r[0] != null ? r[0].toString() : "BORRADOR";
            String fCompStr = r[1] != null ? r[1].toString() : null;
            BigDecimal cant = r[2] != null ? new BigDecimal(r[2].toString()) : BigDecimal.ZERO;

            totalUnidades = totalUnidades.add(cant);

            countPorEstado.put(estado, countPorEstado.getOrDefault(estado, 0L) + 1);
            udsPorEstado.put(estado, udsPorEstado.getOrDefault(estado, BigDecimal.ZERO).add(cant));

            if ("COMPLETADO".equalsIgnoreCase(estado)) {
                pedidosCompletados++;
            } else if ("CANCELADO".equalsIgnoreCase(estado)) {
                // Cancelados se excluyen de la evaluación de atraso
            } else {
                LocalDate fComp = null;
                if (fCompStr != null && !fCompStr.isBlank()) {
                    try {
                        fComp = LocalDate.parse(fCompStr.substring(0, 10));
                    } catch (Exception ignored) {
                    }
                }

                if (fComp != null) {
                    if (fComp.isBefore(hoy)) {
                        pedidosAtrasados++;
                    } else if (!fComp.isAfter(limiteRiesgo)) {
                        pedidosEnRiesgo++;
                    } else {
                        pedidosATiempo++;
                    }
                } else {
                    pedidosATiempo++;
                }
            }
        }

        long pedidosActivos = totalPedidos - pedidosCompletados - countPorEstado.getOrDefault("CANCELADO", 0L);
        BigDecimal tasaCumplimiento = BigDecimal.valueOf(100);
        if (pedidosActivos > 0) {
            tasaCumplimiento = BigDecimal.valueOf(pedidosATiempo)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(pedidosActivos), 1, RoundingMode.HALF_UP);
        }

        List<EstadoPedidoResumen> distribucion = new ArrayList<>();
        for (Map.Entry<String, Long> entry : countPorEstado.entrySet()) {
            distribucion.add(new EstadoPedidoResumen(
                    entry.getKey(),
                    entry.getValue(),
                    udsPorEstado.getOrDefault(entry.getKey(), BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
            ));
        }

        return new AnaliticaCarteraPedidosDto(
                totalPedidos,
                pedidosATiempo,
                pedidosEnRiesgo,
                pedidosAtrasados,
                pedidosCompletados,
                tasaCumplimiento,
                totalUnidades.setScale(2, RoundingMode.HALF_UP),
                distribucion
        );
    }
}

