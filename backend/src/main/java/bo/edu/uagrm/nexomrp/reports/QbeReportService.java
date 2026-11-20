package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.mrp.MrpCorrida;
import bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeCampoMetadato;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeConsultaRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeEntidadMetadato;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeFiltro;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeInterpretacionRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeInterpretacionResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeResultadoResponse;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

@Service
@Transactional(readOnly = true)
public class QbeReportService {

    /** Tope de filas por consulta y por descarga: el tablero BI calcula sobre todas las que recibe. */
    private static final int MAX_FILAS = 5000;
    private static final String CON_TILDE = "áéíóúüñ";
    private static final String SIN_TILDE = "aeiouun";
    /** Ninguna corrida tiene este id: sin corrida vigente, las órdenes y las alertas no devuelven filas. */
    private static final long SIN_CORRIDA = -1L;

    @PersistenceContext
    private EntityManager entityManager;

    private final QbeTraductorIa traductor;
    private final MrpCorridaRepository corridaRepository;

    public QbeReportService(QbeTraductorIa traductor, MrpCorridaRepository corridaRepository) {
        this.traductor = traductor;
        this.corridaRepository = corridaRepository;
    }

    /** Cada corrida repite las órdenes y las alertas: se cuentan las de la vigente, igual que en el Catálogo y el tablero. */
    private Long corridaVigente(Long tenantId) {
        return corridaRepository.corridaVigente(tenantId).map(MrpCorrida::getId).orElse(SIN_CORRIDA);
    }

    public List<QbeEntidadMetadato> getMetadatos() {
        return List.of(
                new QbeEntidadMetadato(
                        "ARTICULOS",
                        "Catálogo de Artículos y Materiales",
                        "Consulta dinámica de artículos, clasificaciones ABC, lead times y mermas",
                        List.of(
                                new QbeCampoMetadato("codigo", "Código SKU", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcion", "Descripción", "TEXTO", List.of()),
                                new QbeCampoMetadato("tipo", "Tipo de Artículo", "OPCION", List.of("MATERIA_PRIMA", "COMPONENTE", "SUBENSAMBLE", "PRODUCTO_TERMINADO")),
                                new QbeCampoMetadato("origen", "Origen de Suministro", "OPCION", List.of("FABRICADO", "COMPRADO")),
                                new QbeCampoMetadato("clasificacionAbc", "Clase ABC", "OPCION", List.of("A", "B", "C")),
                                new QbeCampoMetadato("leadTime", "Tiempo de Entrega (Días)", "NUMERO", List.of()),
                                new QbeCampoMetadato("activo", "Estado Activo", "BOOLEANO", List.of("true", "false"))
                        )
                ),
                new QbeEntidadMetadato(
                        "INVENTARIO_STOCK",
                        "Existencias Físicas y Stock por Almacén",
                        "Saldos disponibles, stock reservado y ubicaciones de almacenamiento",
                        List.of(
                                new QbeCampoMetadato("codigoArticulo", "Código Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcionArticulo", "Descripción Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("tipoArticulo", "Tipo de Artículo", "OPCION", List.of("MATERIA_PRIMA", "COMPONENTE", "SUBENSAMBLE", "PRODUCTO_TERMINADO")),
                                new QbeCampoMetadato("codigoAlmacen", "Código Almacén", "TEXTO", List.of()),
                                new QbeCampoMetadato("nombreAlmacen", "Nombre Almacén", "TEXTO", List.of()),
                                new QbeCampoMetadato("cantidadDisponible", "Cantidad Disponible", "NUMERO", List.of()),
                                new QbeCampoMetadato("cantidadReservada", "Cantidad Reservada", "NUMERO", List.of()),
                                new QbeCampoMetadato("clasificacionAbc", "Clase ABC", "OPCION", List.of("A", "B", "C"))
                        )
                ),
                new QbeEntidadMetadato(
                        "PEDIDOS_CLIENTE",
                        "Demanda Comercial y Pedidos de Clientes",
                        "Órdenes de clientes, fechas comprometidas y estado de cumplimiento",
                        List.of(
                                new QbeCampoMetadato("codigoPedido", "Código Pedido", "TEXTO", List.of()),
                                new QbeCampoMetadato("cliente", "Nombre de Cliente", "TEXTO", List.of()),
                                new QbeCampoMetadato("fechaEmision", "Fecha de Emisión", "FECHA", List.of()),
                                new QbeCampoMetadato("fechaComprometida", "Fecha Comprometida", "FECHA", List.of()),
                                new QbeCampoMetadato("estado", "Estado del Pedido", "OPCION", List.of("BORRADOR", "CONFIRMADO", "EN_PRODUCCION", "COMPLETADO", "CANCELADO"))
                        )
                ),
                new QbeEntidadMetadato(
                        "PLAN_MPS",
                        "Plan Maestro de Producción (MPS & ATP)",
                        "Demanda independiente, pronósticos y disponibilidad para prometer",
                        List.of(
                                new QbeCampoMetadato("codigoArticulo", "Código Producto Terminado", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcionArticulo", "Descripción Producto", "TEXTO", List.of()),
                                new QbeCampoMetadato("anio", "Año Planificado", "NUMERO", List.of()),
                                new QbeCampoMetadato("semanaPeriodo", "Semana del Año", "NUMERO", List.of()),
                                new QbeCampoMetadato("cantidadPronosticada", "Pronóstico de Ventas", "NUMERO", List.of()),
                                new QbeCampoMetadato("cantidadPedidosFirmes", "Pedidos Firmes", "NUMERO", List.of()),
                                new QbeCampoMetadato("cantidadMpsFinal", "Programa MPS Final", "NUMERO", List.of()),
                                new QbeCampoMetadato("disponibleParaPrometer", "ATP (Disponible para Prometer)", "NUMERO", List.of())
                        )
                ),
                new QbeEntidadMetadato(
                        "ORDENES_MRP",
                        "Órdenes Planificadas por Motor MRP",
                        "Sugerencias de producción y compra de la corrida vigente del MRP",
                        List.of(
                                new QbeCampoMetadato("codigoOrden", "Código de Orden", "TEXTO", List.of()),
                                new QbeCampoMetadato("codigoArticulo", "Código Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcionArticulo", "Descripción Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("tipoOrden", "Tipo de Orden", "OPCION", List.of("PRODUCCION", "COMPRA")),
                                new QbeCampoMetadato("cantidadSugerida", "Cantidad Planificada", "NUMERO", List.of()),
                                new QbeCampoMetadato("fechaRequerida", "Fecha Requerida", "FECHA", List.of()),
                                new QbeCampoMetadato("fechaLiberacion", "Fecha de Liberación", "FECHA", List.of()),
                                new QbeCampoMetadato("estadoOrden", "Estado", "OPCION", List.of("PLANIFICADA", "LIBERADA", "CANCELADA"))
                        )
                ),
                new QbeEntidadMetadato(
                        "EXCEPCIONES_MRP",
                        "Alertas y Excepciones del MRP",
                        "Mensajes de la corrida vigente del MRP: lo que se atrasó o necesita una decisión",
                        List.of(
                                new QbeCampoMetadato("codigoArticulo", "Código Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcionArticulo", "Descripción Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("tipoExcepcion", "Tipo de Alerta", "OPCION", List.of("LEAD_TIME_VENCIDO", "FANTASMA_SIN_ESTRUCTURA")),
                                new QbeCampoMetadato("mensaje", "Mensaje", "TEXTO", List.of()),
                                new QbeCampoMetadato("fechaGeneracion", "Fecha", "FECHA", List.of())
                        )
                ),
                new QbeEntidadMetadato(
                        "LINEAS_PEDIDO",
                        "Productos Pedidos por los Clientes",
                        "Cada producto de cada pedido: quién lo pidió, cuánto y para cuándo",
                        List.of(
                                new QbeCampoMetadato("codigoPedido", "Código Pedido", "TEXTO", List.of()),
                                new QbeCampoMetadato("cliente", "Nombre de Cliente", "TEXTO", List.of()),
                                new QbeCampoMetadato("codigoArticulo", "Código Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcionArticulo", "Descripción Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("cantidad", "Cantidad", "NUMERO", List.of()),
                                new QbeCampoMetadato("fechaComprometida", "Fecha Comprometida", "FECHA", List.of()),
                                new QbeCampoMetadato("estado", "Estado del Pedido", "OPCION", List.of("BORRADOR", "CONFIRMADO", "EN_PRODUCCION", "COMPLETADO", "CANCELADO"))
                        )
                ),
                new QbeEntidadMetadato(
                        "MOVIMIENTOS_INVENTARIO",
                        "Movimientos de Inventario",
                        "Entradas, salidas y ajustes por artículo, almacén y fecha",
                        List.of(
                                new QbeCampoMetadato("fecha", "Fecha", "FECHA", List.of()),
                                new QbeCampoMetadato("tipo", "Tipo de Movimiento", "OPCION", List.of("ENTRADA", "SALIDA", "AJUSTE_POSITIVO", "AJUSTE_NEGATIVO")),
                                new QbeCampoMetadato("codigoArticulo", "Código Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcionArticulo", "Descripción Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("nombreAlmacen", "Nombre Almacén", "TEXTO", List.of()),
                                new QbeCampoMetadato("cantidad", "Cantidad", "NUMERO", List.of()),
                                new QbeCampoMetadato("motivo", "Motivo", "TEXTO", List.of())
                        )
                ),
                new QbeEntidadMetadato(
                        "PROVEEDORES",
                        "Proveedores y lo que Suministran",
                        "Quién vende cada artículo, a qué precio y en cuánto tiempo",
                        List.of(
                                new QbeCampoMetadato("proveedor", "Proveedor", "TEXTO", List.of()),
                                new QbeCampoMetadato("contacto", "Contacto", "TEXTO", List.of()),
                                new QbeCampoMetadato("telefono", "Teléfono", "TEXTO", List.of()),
                                new QbeCampoMetadato("codigoArticulo", "Código Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcionArticulo", "Descripción Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("precioUnitario", "Precio Unitario", "NUMERO", List.of()),
                                new QbeCampoMetadato("tiempoEntrega", "Tiempo de Entrega (Días)", "NUMERO", List.of())
                        )
                )
        );
    }

    public QbeResultadoResponse ejecutarConsulta(QbeConsultaRequest request) {
        return ejecutar(request, MAX_FILAS);
    }

    private QbeResultadoResponse ejecutar(QbeConsultaRequest request, int tamanoMaximo) {
        Long tenantId = TenantContext.requireTenantId();

        String entidad = request.entidad() != null ? request.entidad().toUpperCase() : "ARTICULOS";
        int pagina = request.pagina() != null && request.pagina() >= 0 ? request.pagina() : 0;
        int tamano = request.tamano() != null && request.tamano() > 0 ? Math.min(request.tamano(), tamanoMaximo) : 20;

        StringBuilder sqlSelect = new StringBuilder();
        StringBuilder sqlCount = new StringBuilder();
        StringBuilder sqlFromWhere = new StringBuilder();
        Map<String, Object> params = new HashMap<>();
        params.put("tenantId", tenantId);

        List<String> columnasDefinidas;

        switch (entidad) {
            case "INVENTARIO_STOCK" -> {
                columnasDefinidas = List.of("codigoArticulo", "descripcionArticulo", "tipoArticulo", "codigoAlmacen", "nombreAlmacen", "cantidadDisponible", "cantidadReservada", "clasificacionAbc");
                sqlSelect.append("SELECT a.codigo, a.descripcion, a.tipo, CAST(alm.id_almacen AS VARCHAR(20)), alm.nombre, s.cantidad_disponible, s.cantidad_reservada, a.clasificacion_abc ");
                sqlCount.append("SELECT COUNT(s.id_stock) ");
                sqlFromWhere.append("FROM stock s ")
                        .append("JOIN articulo a ON a.id_articulo = s.id_articulo ")
                        .append("JOIN almacen alm ON alm.id_almacen = s.id_almacen ")
                        .append("WHERE s.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
                        "tipoArticulo", "a.tipo",
                        "codigoAlmacen", "CAST(alm.id_almacen AS VARCHAR(20))",
                        "nombreAlmacen", "alm.nombre",
                        "cantidadDisponible", "s.cantidad_disponible",
                        "cantidadReservada", "s.cantidad_reservada",
                        "clasificacionAbc", "a.clasificacion_abc"
                ));
            }
            case "PEDIDOS_CLIENTE" -> {
                columnasDefinidas = List.of("codigoPedido", "cliente", "fechaEmision", "fechaComprometida", "estado");
                sqlSelect.append("SELECT p.codigo_pedido, p.cliente, p.fecha_emision, p.fecha_comprometida, p.estado ");
                sqlCount.append("SELECT COUNT(p.id_pedido) ");
                sqlFromWhere.append("FROM pedido_cliente p ")
                        .append("WHERE p.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "codigoPedido", "p.codigo_pedido",
                        "cliente", "p.cliente",
                        "fechaEmision", "p.fecha_emision",
                        "fechaComprometida", "p.fecha_comprometida",
                        "estado", "p.estado"
                ));
            }
            case "PLAN_MPS" -> {
                columnasDefinidas = List.of("codigoArticulo", "descripcionArticulo", "anio", "semanaPeriodo", "cantidadPronosticada", "cantidadPedidosFirmes", "cantidadMpsFinal", "disponibleParaPrometer");
                sqlSelect.append("SELECT a.codigo, a.descripcion, m.anio, m.semana_periodo, m.cantidad_pronosticada, m.cantidad_pedidos_firmes, m.cantidad_mps_final, m.disponible_para_prometer ");
                sqlCount.append("SELECT COUNT(m.id_mps) ");
                sqlFromWhere.append("FROM plan_maestro_produccion m ")
                        .append("JOIN articulo a ON a.id_articulo = m.id_articulo ")
                        .append("WHERE m.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
                        "anio", "m.anio",
                        "semanaPeriodo", "m.semana_periodo",
                        "cantidadPronosticada", "m.cantidad_pronosticada",
                        "cantidadPedidosFirmes", "m.cantidad_pedidos_firmes",
                        "cantidadMpsFinal", "m.cantidad_mps_final",
                        "disponibleParaPrometer", "m.disponible_para_prometer"
                ));
            }
            case "ORDENES_MRP" -> {
                columnasDefinidas = List.of("codigoOrden", "codigoArticulo", "descripcionArticulo", "tipoOrden", "cantidadSugerida", "fechaRequerida", "fechaLiberacion", "estadoOrden");
                sqlSelect.append("SELECT CAST(o.id_orden_planificada AS VARCHAR(20)), a.codigo, a.descripcion, o.tipo_orden, o.cantidad, o.fecha_requerida, o.fecha_liberacion, o.estado ");
                sqlCount.append("SELECT COUNT(o.id_orden_planificada) ");
                params.put("corridaId", corridaVigente(tenantId));
                sqlFromWhere.append("FROM orden_planificada_mrp o ")
                        .append("JOIN articulo a ON a.id_articulo = o.id_articulo ")
                        .append("WHERE o.id_empresa = :tenantId AND o.id_corrida = :corridaId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "codigoOrden", "CAST(o.id_orden_planificada AS VARCHAR(20))",
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
                        "tipoOrden", "o.tipo_orden",
                        "cantidadSugerida", "o.cantidad",
                        "fechaRequerida", "o.fecha_requerida",
                        "fechaLiberacion", "o.fecha_liberacion",
                        "estadoOrden", "o.estado"
                ));
            }
            case "EXCEPCIONES_MRP" -> {
                columnasDefinidas = List.of("codigoArticulo", "descripcionArticulo", "tipoExcepcion", "mensaje", "fechaGeneracion");
                sqlSelect.append("SELECT a.codigo, a.descripcion, e.tipo_excepcion, e.descripcion AS mensaje, CAST(e.fecha_generacion AS DATE) ");
                sqlCount.append("SELECT COUNT(e.id_mensaje) ");
                params.put("corridaId", corridaVigente(tenantId));
                sqlFromWhere.append("FROM mensaje_excepcion_mrp e ")
                        .append("JOIN articulo a ON a.id_articulo = e.id_articulo ")
                        .append("WHERE e.id_empresa = :tenantId AND e.id_corrida = :corridaId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
                        "tipoExcepcion", "e.tipo_excepcion",
                        "mensaje", "e.descripcion",
                        "fechaGeneracion", "CAST(e.fecha_generacion AS DATE)"
                ));
            }
            case "LINEAS_PEDIDO" -> {
                columnasDefinidas = List.of("codigoPedido", "cliente", "codigoArticulo", "descripcionArticulo", "cantidad", "fechaComprometida", "estado");
                sqlSelect.append("SELECT p.codigo_pedido, p.cliente, a.codigo, a.descripcion, d.cantidad, p.fecha_comprometida, p.estado ");
                sqlCount.append("SELECT COUNT(d.id_pedido_detalle) ");
                sqlFromWhere.append("FROM pedido_cliente_detalle d ")
                        .append("JOIN pedido_cliente p ON p.id_pedido = d.id_pedido ")
                        .append("JOIN articulo a ON a.id_articulo = d.id_articulo ")
                        .append("WHERE p.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "codigoPedido", "p.codigo_pedido",
                        "cliente", "p.cliente",
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
                        "cantidad", "d.cantidad",
                        "fechaComprometida", "p.fecha_comprometida",
                        "estado", "p.estado"
                ));
            }
            case "MOVIMIENTOS_INVENTARIO" -> {
                columnasDefinidas = List.of("fecha", "tipo", "codigoArticulo", "descripcionArticulo", "nombreAlmacen", "cantidad", "motivo");
                sqlSelect.append("SELECT CAST(m.fecha AS DATE), m.tipo, a.codigo, a.descripcion, alm.nombre, m.cantidad, m.motivo ");
                sqlCount.append("SELECT COUNT(m.id_movimiento) ");
                sqlFromWhere.append("FROM movimiento_inventario m ")
                        .append("JOIN articulo a ON a.id_articulo = m.id_articulo ")
                        .append("JOIN almacen alm ON alm.id_almacen = m.id_almacen ")
                        .append("WHERE m.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "fecha", "CAST(m.fecha AS DATE)",
                        "tipo", "m.tipo",
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
                        "nombreAlmacen", "alm.nombre",
                        "cantidad", "m.cantidad",
                        "motivo", "m.motivo"
                ));
            }
            case "PROVEEDORES" -> {
                columnasDefinidas = List.of("proveedor", "contacto", "telefono", "codigoArticulo", "descripcionArticulo", "precioUnitario", "tiempoEntrega");
                sqlSelect.append("SELECT pr.razon_social, pr.contacto, pr.telefono, a.codigo, a.descripcion, ap.precio_unitario, COALESCE(ap.tiempo_entrega_dias, pr.lead_time_dias) ");
                sqlCount.append("SELECT COUNT(*) ");
                sqlFromWhere.append("FROM proveedor pr ")
                        .append("LEFT JOIN articulo_proveedor ap ON ap.id_proveedor = pr.id_proveedor ")
                        .append("LEFT JOIN articulo a ON a.id_articulo = ap.id_articulo ")
                        .append("WHERE pr.id_empresa = :tenantId AND pr.activo = true ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "proveedor", "pr.razon_social",
                        "contacto", "pr.contacto",
                        "telefono", "pr.telefono",
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
                        "precioUnitario", "ap.precio_unitario",
                        "tiempoEntrega", "COALESCE(ap.tiempo_entrega_dias, pr.lead_time_dias)"
                ));
            }
            default -> { // ARTICULOS
                entidad = "ARTICULOS";
                columnasDefinidas = List.of("codigo", "descripcion", "tipo", "origen", "clasificacionAbc", "leadTime", "activo");
                sqlSelect.append("SELECT a.codigo, a.descripcion, a.tipo, a.origen, a.clasificacion_abc, a.lead_time, a.activo ");
                sqlCount.append("SELECT COUNT(a.id_articulo) ");
                sqlFromWhere.append("FROM articulo a ")
                        .append("WHERE a.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "codigo", "a.codigo",
                        "descripcion", "a.descripcion",
                        "tipo", "a.tipo",
                        "origen", "a.origen",
                        "clasificacionAbc", "a.clasificacion_abc",
                        "leadTime", "a.lead_time",
                        "activo", "a.activo"
                ));
            }
        }

        // Conteo total
        Query countQuery = entityManager.createNativeQuery(sqlCount.toString() + sqlFromWhere.toString());
        params.forEach(countQuery::setParameter);
        Number total = (Number) countQuery.getSingleResult();
        long totalRegistros = total != null ? total.longValue() : 0L;

        // Orden y Paginación
        String ordenDireccion = "DESC".equalsIgnoreCase(request.ordenDireccion()) ? "DESC" : "ASC";
        String ordenSql = " ORDER BY 1 " + ordenDireccion;
        if (request.ordenCampo() != null && columnasDefinidas.contains(request.ordenCampo())) {
            int idx = columnasDefinidas.indexOf(request.ordenCampo()) + 1;
            ordenSql = " ORDER BY " + idx + " " + ordenDireccion;
        }

        Query dataQuery = entityManager.createNativeQuery(sqlSelect.toString() + sqlFromWhere.toString() + ordenSql);
        params.forEach(dataQuery::setParameter);
        dataQuery.setFirstResult(pagina * tamano);
        dataQuery.setMaxResults(tamano);

        @SuppressWarnings("unchecked")
        List<Object[]> rawList = dataQuery.getResultList();
        List<Map<String, Object>> filas = new ArrayList<>();

        for (Object item : rawList) {
            Map<String, Object> fila = new HashMap<>();
            if (item instanceof Object[] array) {
                for (int i = 0; i < columnasDefinidas.size() && i < array.length; i++) {
                    fila.put(columnasDefinidas.get(i), array[i]);
                }
            } else {
                if (!columnasDefinidas.isEmpty()) {
                    fila.put(columnasDefinidas.get(0), item);
                }
            }
            filas.add(fila);
        }

        int totalPaginas = (int) Math.ceil((double) totalRegistros / tamano);

        return new QbeResultadoResponse(
                entidad,
                totalRegistros,
                pagina,
                totalPaginas,
                columnasDefinidas,
                filas
        );
    }

    /** Archivo exportado de una consulta QBE. */
    public record ArchivoQbe(byte[] contenido, String tipoContenido, String extension) {
    }

    /** Exporta la consulta (hasta 5000 filas) en csv, xlsx o pdf, con los nombres legibles de cada campo. */
    public ArchivoQbe exportar(QbeConsultaRequest request, String formato) {
        QbeResultadoResponse resultado = ejecutar(new QbeConsultaRequest(
                request.entidad(), request.filtros(), request.columnas(), request.ordenCampo(),
                request.ordenDireccion(), 0, MAX_FILAS), MAX_FILAS);
        QbeEntidadMetadato entidad = metadato(resultado.entidad());
        List<String> titulos = resultado.columnas().stream().map(c -> etiquetaCampo(entidad, c)).toList();
        // El Excel recibe el número tal cual, para poder sumarlo; el PDF y el CSV, como se lee en la pantalla.
        boolean excel = "xlsx".equalsIgnoreCase(formato);
        List<List<String>> filas = new ArrayList<>();
        for (Map<String, Object> fila : resultado.filas()) {
            filas.add(resultado.columnas().stream()
                    .map(c -> excel ? valorLegible(entidad, c, fila.get(c)) : datoLegible(entidad, c, fila.get(c)))
                    .toList());
        }
        String descripcion = describirCriterios(entidad, request.filtros()) + " · "
                + resultado.totalRegistros() + " registros";
        return switch (formato == null ? "csv" : formato.toLowerCase()) {
            case "xlsx" -> new ArchivoQbe(QbeExportador.excel(entidad.etiqueta(), titulos, filas),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx");
            case "pdf" -> new ArchivoQbe(QbeExportador.pdf(entidad.etiqueta(), descripcion, titulos, filas),
                    "application/pdf", "pdf");
            default -> new ArchivoQbe(QbeExportador.csv(titulos, filas), "text/csv; charset=UTF-8", "csv");
        };
    }

    private QbeEntidadMetadato metadato(String entidad) {
        List<QbeEntidadMetadato> metadatos = getMetadatos();
        return metadatos.stream().filter(m -> m.entidad().equals(entidad)).findFirst().orElse(metadatos.get(0));
    }

    private static String etiquetaCampo(QbeEntidadMetadato entidad, String campo) {
        return entidad.campos().stream().filter(c -> c.campo().equals(campo)).map(QbeCampoMetadato::etiqueta)
                .findFirst().orElse(campo);
    }

    private static final ThreadLocal<java.text.NumberFormat> NUMERO_LEGIBLE = ThreadLocal.withInitial(() -> {
        java.text.NumberFormat formato = java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag("es-BO"));
        formato.setMaximumFractionDigits(2);
        return formato;
    });
    private static final java.time.format.DateTimeFormatter FECHA_LEGIBLE =
            java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** 2026-11-04 → 04/11/2026; lo que no es una fecha queda igual. */
    private static String fechaLegible(String texto) {
        try {
            return LocalDate.parse(texto.length() > 10 ? texto.substring(0, 10) : texto).format(FECHA_LEGIBLE);
        } catch (java.time.format.DateTimeParseException e) {
            return texto;
        }
    }

    /** Las cantidades con formato (1.505,5); los códigos numéricos, como la orden 2336, sin separador. */
    private static String datoLegible(QbeEntidadMetadato entidad, String campo, Object valor) {
        return valor instanceof java.math.BigDecimal || valor instanceof Double
                ? NUMERO_LEGIBLE.get().format(valor)
                : valorLegible(entidad, campo, valor);
    }

    /** PRODUCTO_TERMINADO → Producto terminado; true → Sí. */
    private static String valorLegible(QbeEntidadMetadato entidad, String campo, Object valor) {
        if (valor == null) {
            return "";
        }
        String tipo = entidad.campos().stream().filter(c -> c.campo().equals(campo)).map(QbeCampoMetadato::tipo)
                .findFirst().orElse("TEXTO");
        String texto = String.valueOf(valor);
        return switch (tipo) {
            case "OPCION" -> TextoLegible.de(texto);
            case "BOOLEANO" -> Boolean.parseBoolean(texto) ? "Sí" : "No";
            case "FECHA" -> fechaLegible(texto);
            default -> texto;
        };
    }

    /** "Clase ABC es A; Tiempo de Entrega (Días) mayor que 3", o "Sin criterios". */
    static String describirCriterios(QbeEntidadMetadato entidad, List<QbeFiltro> filtros) {
        if (filtros == null || filtros.isEmpty()) {
            return "Sin criterios";
        }
        List<String> partes = new ArrayList<>();
        for (QbeFiltro f : filtros) {
            String operador = switch (f.operador() == null ? "" : f.operador().toUpperCase()) {
                case "IGUAL" -> "es";
                case "DIFERENTE" -> "no es";
                case "CONTIENE" -> "contiene";
                case "MAYOR_QUE" -> "mayor que";
                case "MENOR_QUE" -> "menor que";
                case "ENTRE" -> "entre";
                default -> f.operador();
            };
            String valor = valorLegible(entidad, f.campo(), f.valor())
                    + ("ENTRE".equalsIgnoreCase(f.operador()) ? " y " + valorLegible(entidad, f.campo(), f.valorHasta()) : "");
            partes.add(etiquetaCampo(entidad, f.campo()) + " " + operador + " " + valor);
        }
        return String.join("; ", partes);
    }

    private void aplicarFiltros(StringBuilder sql, Map<String, Object> params, List<QbeFiltro> filtros, Map<String, String> columnMap) {
        if (filtros == null || filtros.isEmpty()) {
            return;
        }

        int paramIndex = 0;
        for (QbeFiltro f : filtros) {
            if (f.campo() == null || !columnMap.containsKey(f.campo()) || f.operador() == null) {
                continue;
            }

            String dbCol = columnMap.get(f.campo());
            String pName = "p_qbe_" + (++paramIndex);
            String pNameHasta = pName + "_h";

            switch (f.operador().toUpperCase()) {
                case "CONTIENE" -> {
                    if (f.valor() != null && !f.valor().isBlank()) {
                        // Sin distinguir mayúsculas ni tildes: al dictar "cafe" o "Café" es lo mismo.
                        sql.append(" AND TRANSLATE(LOWER(CAST(").append(dbCol).append(" AS TEXT)), '").append(CON_TILDE)
                                .append("', '").append(SIN_TILDE).append("') LIKE :").append(pName).append(" ");
                        params.put(pName, "%" + normalizar(f.valor()) + "%");
                    }
                }
                case "IGUAL" -> {
                    if (f.valor() != null && !f.valor().isBlank()) {
                        sql.append(" AND CAST(").append(dbCol).append(" AS TEXT) = :").append(pName).append(" ");
                        params.put(pName, f.valor().trim());
                    }
                }
                case "DIFERENTE" -> {
                    if (f.valor() != null && !f.valor().isBlank()) {
                        sql.append(" AND CAST(").append(dbCol).append(" AS TEXT) != :").append(pName).append(" ");
                        params.put(pName, f.valor().trim());
                    }
                }
                case "MAYOR_QUE" -> {
                    if (f.valor() != null && !f.valor().isBlank()) {
                        sql.append(" AND ").append(dbCol).append(" > :").append(pName).append(" ");
                        params.put(pName, parseValor(f.valor()));
                    }
                }
                case "MENOR_QUE" -> {
                    if (f.valor() != null && !f.valor().isBlank()) {
                        sql.append(" AND ").append(dbCol).append(" < :").append(pName).append(" ");
                        params.put(pName, parseValor(f.valor()));
                    }
                }
                case "ENTRE" -> {
                    if (f.valor() != null && f.valorHasta() != null) {
                        sql.append(" AND ").append(dbCol).append(" BETWEEN :").append(pName).append(" AND :").append(pNameHasta).append(" ");
                        params.put(pName, parseValor(f.valor()));
                        params.put(pNameHasta, parseValor(f.valorHasta()));
                    }
                }
            }
        }
    }

    private Object parseValor(String v) {
        try {
            return new BigDecimal(v.trim());
        } catch (Exception e1) {
            try {
                return LocalDate.parse(v.trim());
            } catch (Exception e2) {
                return v.trim();
            }
        }
    }

    // =========================================================================
    // Consultas en lenguaje natural: modelo de lenguaje si está configurado; si no, intérprete local
    // =========================================================================

    private static final String SQL_ALMACENES =
            "SELECT alm.nombre FROM almacen alm WHERE alm.id_empresa = :tenantId AND alm.activo = true ORDER BY alm.nombre";
    private static final String SQL_CLIENTES =
            "SELECT p.cliente FROM pedido_cliente p WHERE p.id_empresa = :tenantId GROUP BY p.cliente ORDER BY COUNT(*) DESC, p.cliente";

    public QbeInterpretacionResponse interpretarLenguajeNatural(QbeInterpretacionRequest request) {
        String prompt = request.prompt() != null ? request.prompt().trim() : "";
        List<String> almacenes = nombres(SQL_ALMACENES, 50);
        Optional<QbeTraductorIa.Interpretacion> traducida =
                traductor.interpretar(prompt, getMetadatos(), almacenes, LocalDate.now(), false);
        if (traducida.isPresent() && QbeTraductorIa.NO_ENTENDIDO.equals(traducida.get().indicador())) {
            return new QbeInterpretacionResponse(new QbeConsultaRequest("ARTICULOS", List.of(), List.of(), null, "ASC", 0, 25),
                    "", "ARTICULOS", sugerencias(), "IA", false);
        }
        if (traducida.isPresent()) {
            QbeConsultaRequest consulta = traducida.get().consulta();
            String titulo = traducida.get().titulo();
            String explicacion = (titulo.isBlank()
                    ? "Consulta sobre " + metadato(consulta.entidad()).etiqueta().toLowerCase()
                    : titulo) + "." + resumenCriterios(consulta.filtros().size());
            return new QbeInterpretacionResponse(consulta, explicacion, consulta.entidad(), sugerencias(), "IA", true);
        }
        return interpretarLocal(prompt, almacenes);
    }

    /** Para el asistente: lo que entendió el modelo (consulta o indicador), si hay modelo. */
    public Optional<QbeTraductorIa.Interpretacion> interpretarParaAsistente(String pregunta) {
        return traductor.interpretar(pregunta, getMetadatos(), nombres(SQL_ALMACENES, 50), LocalDate.now(), true);
    }

    /** Para el asistente, sin modelo: la misma frase con el intérprete por palabras clave. */
    public QbeInterpretacionResponse interpretarSinModelo(String pregunta) {
        return interpretarLocal(pregunta, nombres(SQL_ALMACENES, 50));
    }

    /** Filas con los nombres que ve la persona, en el orden de las columnas, para responder en palabras. */
    public List<Map<String, Object>> filasLegibles(QbeResultadoResponse resultado, int maximo) {
        QbeEntidadMetadato entidad = metadato(resultado.entidad());
        List<Map<String, Object>> filas = new ArrayList<>();
        for (Map<String, Object> fila : resultado.filas().subList(0, Math.min(maximo, resultado.filas().size()))) {
            Map<String, Object> legible = new LinkedHashMap<>();
            for (String columna : resultado.columnas()) {
                Object valor = fila.get(columna);
                legible.put(etiquetaCampo(entidad, columna), datoLegible(entidad, columna, valor));
            }
            filas.add(legible);
        }
        return filas;
    }

    public String criteriosLegibles(QbeConsultaRequest consulta) {
        return describirCriterios(metadato(consulta.entidad()), consulta.filtros());
    }

    /** Preguntas de ejemplo armadas con los nombres reales de la empresa. */
    public List<String> sugerencias() {
        List<String> ejemplos = new ArrayList<>();
        ejemplos.add("Artículos fabricados clase A con lead time mayor a 3 días");
        List<String> almacenes = nombres(SQL_ALMACENES, 1);
        ejemplos.add(almacenes.isEmpty()
                ? "Stock con menos de 50 unidades"
                : "Stock en " + almacenes.get(0) + " con menos de 50 unidades");
        List<String> clientes = nombres(SQL_CLIENTES, 1);
        ejemplos.add(clientes.isEmpty() ? "Pedidos confirmados" : "Pedidos confirmados de " + clientes.get(0));
        ejemplos.add("Órdenes de compra planificadas");
        ejemplos.add("Plan maestro de la semana " + LocalDate.now().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
        return ejemplos;
    }

    private List<String> nombres(String sql, int limite) {
        Query consulta = entityManager.createNativeQuery(sql);
        consulta.setParameter("tenantId", TenantContext.requireTenantId());
        consulta.setMaxResults(limite);
        List<?> filas = consulta.getResultList();
        return filas.stream().filter(Objects::nonNull).map(String::valueOf).toList();
    }

    private QbeInterpretacionResponse interpretarLocal(String prompt, List<String> almacenes) {
        String texto = normalizar(prompt);

        String entidad;
        boolean entendido = true;
        List<QbeFiltro> filtros = new ArrayList<>();
        List<String> columnas;
        StringBuilder explicacion = new StringBuilder();

        Integer limite = limitePedido(texto);
        String ordenCampo = null;
        String ordenDireccion = "ASC";

        boolean pedirACompras = contiene(texto, "pedirle", "hay que pedir", "tengo que pedir", "que pedir");
        if (contiene(texto, "proveedor", "quien me vende", "quien vende", "a cuanto compra") && !pedirACompras) {
            entidad = "PROVEEDORES";
            columnas = List.of("proveedor", "contacto", "telefono", "codigoArticulo", "descripcionArticulo", "precioUnitario", "tiempoEntrega");
            String articulo = articuloMencionado(texto, "proveedor(?:es)? de", "quien (?:me )?vende", "a cuanto compr\\w+");
            if (articulo != null) filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", articulo, null));
            explicacion.append("Consulta sobre proveedores y los artículos que suministran.");

        } else if (contiene(texto, "alerta", "excepcion", "problema", "se atraso")) {
            entidad = "EXCEPCIONES_MRP";
            columnas = List.of("codigoArticulo", "descripcionArticulo", "tipoExcepcion", "mensaje", "fechaGeneracion");
            explicacion.append("Consulta sobre las alertas de la corrida vigente del MRP.");

        } else if (contiene(texto, "movimiento", "entrada", "salida", "ajuste", "que entro", "que salio")) {
            entidad = "MOVIMIENTOS_INVENTARIO";
            columnas = List.of("fecha", "tipo", "codigoArticulo", "descripcionArticulo", "nombreAlmacen", "cantidad", "motivo");
            if (contiene(texto, "entrada", "entro")) filtros.add(new QbeFiltro("tipo", "IGUAL", "ENTRADA", null));
            if (contiene(texto, "salida", "salio")) filtros.add(new QbeFiltro("tipo", "IGUAL", "SALIDA", null));
            if (contiene(texto, "ajuste")) filtros.add(new QbeFiltro("tipo", "CONTIENE", "AJUSTE", null));
            agregarPeriodo(texto, "fecha", filtros);
            ordenCampo = "fecha";
            ordenDireccion = "DESC";
            explicacion.append("Consulta sobre los movimientos de inventario.");

        } else if (contiene(texto, "pidio", "pidieron", "han pedido", "nos piden")) {
            entidad = "LINEAS_PEDIDO";
            columnas = List.of("codigoPedido", "cliente", "codigoArticulo", "descripcionArticulo", "cantidad", "fechaComprometida", "estado");
            String articulo = articuloMencionado(texto, "pidio", "me pidio", "pidieron", "han pedido", "nos piden", "cuant[oa]s");
            if (articulo != null) filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", articulo, null));
            agregarPeriodo(texto, "fechaComprometida", filtros);
            explicacion.append("Consulta sobre los productos que pidieron los clientes.");

        } else if (contiene(texto, "stock", "existencia", "almacen", "saldo", "disponible", "cuanto hay", "nos queda", "queda de",
                "acaban", "acabando", "acabarse", "tenemos")) {
            entidad = "INVENTARIO_STOCK";
            columnas = List.of("codigoArticulo", "descripcionArticulo", "nombreAlmacen", "cantidadDisponible", "cantidadReservada", "clasificacionAbc");
            agregarClaseAbc(texto, filtros);
            if (contiene(texto, "producto terminado", "productos terminados")) filtros.add(new QbeFiltro("tipoArticulo", "IGUAL", "PRODUCTO_TERMINADO", null));
            if (contiene(texto, "materia prima", "materias primas")) filtros.add(new QbeFiltro("tipoArticulo", "IGUAL", "MATERIA_PRIMA", null));
            extraerNumero(texto, "(?:menor a|<|menos de|inferior a)\\s*(\\d+)", "cantidadDisponible", "MENOR_QUE", filtros);
            extraerNumero(texto, "(?:mayor a|>|mas de|superior a)\\s*(\\d+)", "cantidadDisponible", "MAYOR_QUE", filtros);
            String almacen = almacenMencionado(texto, almacenes);
            if (almacen != null) filtros.add(new QbeFiltro("nombreAlmacen", "CONTIENE", almacen, null));
            String articulo = articuloMencionado(texto, "cuanto hay de", "stock de", "existencias? de", "nos queda de", "nos queda",
                    "queda de", "cuant[oa]s");
            if (articulo != null && !articulo.contains("almacen")) {
                filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", articulo, null));
            }
            if (contiene(texto, "acaban", "acabando", "acabarse", "poco stock", "stock bajo", "bajo stock")) {
                ordenCampo = "cantidadDisponible";
            }
            explicacion.append("Consulta sobre existencias de inventario físico y saldos por almacén.");

        } else if (contiene(texto, "pedido", "cliente", "comprometido", "entrega", "venta")) {
            entidad = "PEDIDOS_CLIENTE";
            columnas = List.of("codigoPedido", "cliente", "fechaEmision", "fechaComprometida", "estado");
            if (contiene(texto, "confirmado")) filtros.add(new QbeFiltro("estado", "IGUAL", "CONFIRMADO", null));
            if (contiene(texto, "produccion")) filtros.add(new QbeFiltro("estado", "IGUAL", "EN_PRODUCCION", null));
            if (contiene(texto, "completado")) filtros.add(new QbeFiltro("estado", "IGUAL", "COMPLETADO", null));
            if (contiene(texto, "cancelado")) filtros.add(new QbeFiltro("estado", "IGUAL", "CANCELADO", null));
            if (contiene(texto, "borrador")) filtros.add(new QbeFiltro("estado", "IGUAL", "BORRADOR", null));
            if (contiene(texto, "atrasad", "retrasad", "vencid", "pendiente", "por entregar", "sin entregar",
                    "no se han entregado", "no entregad")) {
                filtros.add(new QbeFiltro("estado", "DIFERENTE", "COMPLETADO", null));
                filtros.add(new QbeFiltro("estado", "DIFERENTE", "CANCELADO", null));
            }
            if (contiene(texto, "atrasad", "retrasad", "vencid")) {
                filtros.add(new QbeFiltro("fechaComprometida", "MENOR_QUE", LocalDate.now().toString(), null));
            }
            agregarPeriodo(texto, "fechaComprometida", filtros);
            for (String cliente : nombres(SQL_CLIENTES, 200)) {
                if (!cliente.isBlank() && texto.contains(normalizar(cliente))) {
                    filtros.add(new QbeFiltro("cliente", "CONTIENE", cliente, null));
                    break;
                }
            }
            explicacion.append("Consulta sobre demanda comercial y cartera de pedidos de clientes.");

        } else if (contiene(texto, "mps", "plan maestro", "pronostico", "atp", "vamos a producir", "plan de produccion")) {
            entidad = "PLAN_MPS";
            columnas = List.of("codigoArticulo", "descripcionArticulo", "anio", "semanaPeriodo", "cantidadMpsFinal", "disponibleParaPrometer");
            extraerNumero(texto, "semana\\s*(\\d+)", "semanaPeriodo", "IGUAL", filtros);
            extraerNumero(texto, "(?:ano|anio)\\s*(\\d{4})", "anio", "IGUAL", filtros);
            agregarSemanas(texto, filtros);
            explicacion.append("Consulta sobre plan maestro de producción (MPS) y cálculo ATP.");

        } else if (pedirACompras || (contiene(texto, "orden", "compra", "comprar", "produccion", "sugerida", "fabricar", "producir")
                && !contiene(texto, "articulo", "material", "insumo"))) {
            entidad = "ORDENES_MRP";
            columnas = List.of("codigoOrden", "codigoArticulo", "descripcionArticulo", "tipoOrden", "cantidadSugerida", "fechaRequerida", "estadoOrden");
            if (pedirACompras || contiene(texto, "compra", "comprar")) filtros.add(new QbeFiltro("tipoOrden", "IGUAL", "COMPRA", null));
            if (contiene(texto, "produccion", "fabricacion", "fabricar", "producir")) filtros.add(new QbeFiltro("tipoOrden", "IGUAL", "PRODUCCION", null));
            if (contiene(texto, "falta", "tengo que", "hay que")) filtros.add(new QbeFiltro("estadoOrden", "DIFERENTE", "CANCELADA", null));
            agregarPeriodo(texto, "fechaLiberacion", filtros);
            if (contiene(texto, "planificada")) filtros.add(new QbeFiltro("estadoOrden", "IGUAL", "PLANIFICADA", null));
            if (contiene(texto, "liberada")) filtros.add(new QbeFiltro("estadoOrden", "IGUAL", "LIBERADA", null));
            extraerNumero(texto, "(?:mayor a|>|mas de|superior a)\\s*(\\d+)", "cantidadSugerida", "MAYOR_QUE", filtros);
            explicacion.append("Consulta sobre órdenes de compra y producción de la corrida vigente del MRP.");

        } else {
            entidad = "ARTICULOS";
            columnas = List.of("codigo", "descripcion", "tipo", "origen", "clasificacionAbc", "leadTime", "activo");
            agregarClaseAbc(texto, filtros);
            if (filtros.isEmpty() && contiene(texto, "mas importante", "mayor valor", "estrategico", "prioritario")) {
                filtros.add(new QbeFiltro("clasificacionAbc", "IGUAL", "A", null));
            }
            if (contiene(texto, "fabricado", "producido", "se fabrica")) filtros.add(new QbeFiltro("origen", "IGUAL", "FABRICADO", null));
            if (contiene(texto, "comprado", "se compra")) filtros.add(new QbeFiltro("origen", "IGUAL", "COMPRADO", null));
            if (contiene(texto, "materia prima", "materias primas")) filtros.add(new QbeFiltro("tipo", "IGUAL", "MATERIA_PRIMA", null));
            if (contiene(texto, "producto terminado", "productos terminados")) filtros.add(new QbeFiltro("tipo", "IGUAL", "PRODUCTO_TERMINADO", null));
            if (contiene(texto, "subensamble")) filtros.add(new QbeFiltro("tipo", "IGUAL", "SUBENSAMBLE", null));
            if (contiene(texto, "componente")) filtros.add(new QbeFiltro("tipo", "IGUAL", "COMPONENTE", null));
            extraerNumero(texto, "(?:lead time|tiempo de entrega|tiempo)\\s*(?:mayor a|>|mas de|superior a)\\s*(\\d+)", "leadTime", "MAYOR_QUE", filtros);
            extraerNumero(texto, "(?:lead time|tiempo de entrega|tiempo)\\s*(?:menor a|<|menos de|inferior a)\\s*(\\d+)", "leadTime", "MENOR_QUE", filtros);
            if (contiene(texto, "mas tarda", "tardan mas", "demoran mas", "mas demora")) {
                ordenCampo = "leadTime";
                ordenDireccion = "DESC";
            }
            // Sin ninguna pista del catálogo la frase no se relacionó con nada: no se inventa una consulta.
            entendido = !filtros.isEmpty()
                    || contiene(texto, "articulo", "producto", "material", "catalogo", "insumo", "sku", "codigo", "item");
            explicacion.append("Consulta sobre catálogo maestro de artículos, materiales y productos.");
        }

        explicacion.append(resumenCriterios(filtros.size()));
        QbeConsultaRequest consulta = new QbeConsultaRequest(entidad, filtros, columnas,
                ordenCampo != null ? ordenCampo : columnas.get(0), ordenDireccion, 0, limite != null ? limite : 25);
        return new QbeInterpretacionResponse(consulta, explicacion.toString(), entidad, sugerencias(), "LOCAL", entendido);
    }

    private static String resumenCriterios(int cantidad) {
        return cantidad == 0
                ? " (Se muestran todos los registros, sin criterios)."
                : cantidad == 1 ? " (Se aplicó 1 criterio)." : String.format(" (Se aplicaron %d criterios).", cantidad);
    }

    /** El plan maestro va por semanas: "esta semana", "la próxima semana", "este mes". */
    private static void agregarSemanas(String texto, List<QbeFiltro> filtros) {
        LocalDate hoy = LocalDate.now();
        LocalDate desde = contiene(texto, "proxima semana", "semana que viene", "siguiente semana") ? hoy.plusWeeks(1)
                : contiene(texto, "esta semana") ? hoy
                : contiene(texto, "este mes") ? hoy.withDayOfMonth(1) : null;
        if (desde == null) {
            return;
        }
        LocalDate hasta = contiene(texto, "este mes") ? hoy.withDayOfMonth(hoy.lengthOfMonth()) : desde;
        filtros.add(new QbeFiltro("anio", "IGUAL", String.valueOf(desde.get(IsoFields.WEEK_BASED_YEAR)), null));
        filtros.add(new QbeFiltro("semanaPeriodo", "ENTRE", String.valueOf(desde.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)),
                String.valueOf(hasta.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))));
    }

    /** "hoy", "ayer", "esta semana", "la próxima semana", "este mes", "el mes pasado". */
    private static void agregarPeriodo(String texto, String campo, List<QbeFiltro> filtros) {
        LocalDate hoy = LocalDate.now();
        LocalDate lunes = hoy.with(java.time.DayOfWeek.MONDAY);
        LocalDate desde = null;
        LocalDate hasta = null;
        if (contiene(texto, "esta semana")) {
            desde = lunes;
            hasta = lunes.plusDays(6);
        } else if (contiene(texto, "proxima semana", "semana que viene", "siguiente semana")) {
            desde = lunes.plusWeeks(1);
            hasta = lunes.plusDays(13);
        } else if (contiene(texto, "semana pasada")) {
            desde = lunes.minusWeeks(1);
            hasta = lunes.minusDays(1);
        } else if (contiene(texto, "este mes")) {
            desde = hoy.withDayOfMonth(1);
            hasta = hoy.withDayOfMonth(hoy.lengthOfMonth());
        } else if (contiene(texto, "mes pasado")) {
            desde = hoy.minusMonths(1).withDayOfMonth(1);
            hasta = hoy.withDayOfMonth(1).minusDays(1);
        } else if (contiene(texto, "ayer")) {
            desde = hoy.minusDays(1);
            hasta = desde;
        } else if (java.util.regex.Pattern.compile("\\bhoy\\b").matcher(texto).find()) {
            desde = hoy;
            hasta = hoy;
        } else {
            List<String> meses = List.of("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
                    "septiembre", "octubre", "noviembre", "diciembre");
            for (int i = 0; i < meses.size(); i++) {
                if (java.util.regex.Pattern.compile("\\b" + meses.get(i) + "\\b").matcher(texto).find()) {
                    desde = LocalDate.of(hoy.getYear(), i + 1, 1);
                    hasta = desde.withDayOfMonth(desde.lengthOfMonth());
                }
            }
        }
        if (desde != null) {
            filtros.add(new QbeFiltro(campo, "ENTRE", desde.toString(), hasta.toString()));
        }
    }

    /** "los 5 artículos", "top 10": cuántas filas pide la frase. */
    private static Integer limitePedido(String texto) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b(?:los|las|top|primeros|primeras)\\s+(\\d{1,2})\\b")
                .matcher(texto);
        return m.find() ? Integer.valueOf(m.group(1)) : null;
    }

    /** La palabra que sigue a "cuánto hay de", "proveedor de"...: pino, barniz, mesa de comedor. */
    private static String articuloMencionado(String texto, String... antes) {
        for (String expresion : antes) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile(expresion + "\\s+(?:el |la |los |las )?([a-z0-9 ]{3,40}?)(?:\\s+(?:en|para|del|con|por|que|tenemos|tengo|hay|nos|me|quedan|queda)\\b|[?.!,]|$)")
                    .matcher(texto);
            if (m.find()) {
                return m.group(1).replaceAll("(?<=[a-z]{3})(es|s)$", "").trim();
            }
        }
        return null;
    }

    private static void agregarClaseAbc(String texto, List<QbeFiltro> filtros) {
        for (String clase : List.of("a", "b", "c")) {
            java.util.regex.Pattern patron = java.util.regex.Pattern.compile("(?:clase|categoria) " + clase + "\\b");
            if (patron.matcher(texto).find()) {
                filtros.add(new QbeFiltro("clasificacionAbc", "IGUAL", clase.toUpperCase(), null));
            }
        }
    }

    /** El almacén que nombra la frase: por su nombre real o por la palabra que sigue a "almacén". */
    private static String almacenMencionado(String texto, List<String> almacenes) {
        for (String almacen : almacenes) {
            String nombre = normalizar(almacen);
            String sinPrefijo = nombre.replaceFirst("^almacen\\s+", "");
            if (texto.contains(nombre) || (sinPrefijo.length() >= 4 && texto.contains(sinPrefijo))) {
                return almacen;
            }
        }
        // "almacén de terminados" nombra al de Producto Terminado: basta la palabra que lo distingue, en singular.
        java.util.regex.Matcher dicho = java.util.regex.Pattern
                .compile("(?:almacen|deposito|bodega)(?:es)?\\s+(?:de\\s+la\\s+|de\\s+|del\\s+)?(?!con\\b|que\\b|por\\b|y\\b|en\\b)([a-z0-9]{3,})")
                .matcher(texto);
        if (!dicho.find()) {
            return null;
        }
        String palabra = dicho.group(1).replaceFirst("(?<=[a-z]{4})s$", "");
        return almacenes.stream().filter(a -> normalizar(a).contains(palabra)).findFirst().orElse(palabra);
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase()
                .trim();
    }

    private static void extraerNumero(String texto, String regex, String campo, String operador, List<QbeFiltro> filtros) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(texto);
        if (m.find()) {
            filtros.add(new QbeFiltro(campo, operador, m.group(1), null));
        }
    }

    private static boolean contiene(String texto, String... palabras) {
        for (String p : palabras) {
            if (texto.contains(p)) {
                return true;
            }
        }
        return false;
    }
}
