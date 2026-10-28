package bo.edu.uagrm.nexomrp.reports;

import java.io.ByteArrayOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeCampoMetadato;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeConsultaRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeEntidadMetadato;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeFiltro;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeResultadoResponse;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

@Service
@Transactional(readOnly = true)
public class QbeReportService {

    @PersistenceContext
    private EntityManager entityManager;

    public List<QbeEntidadMetadato> getMetadatos() {
        return List.of(
                new QbeEntidadMetadato(
                        "ARTICULOS",
                        "Catálogo de Artículos y Materiales",
                        "Consulta dinámica de artículos, clasificaciones ABC, lead times y mermas",
                        List.of(
                                new QbeCampoMetadato("codigo", "Código SKU", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcion", "Descripción", "TEXTO", List.of()),
                                new QbeCampoMetadato("tipo", "Tipo de Artículo", "OPCION", List.of("TERMINADO", "SUBENSAMBLE", "MATERIA_PRIMA", "SUMINISTRO")),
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
                        "Sugerencias de producción y compra generadas por la corrida MRP",
                        List.of(
                                new QbeCampoMetadato("codigoOrden", "Código de Orden", "TEXTO", List.of()),
                                new QbeCampoMetadato("codigoArticulo", "Código Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("tipoOrden", "Tipo de Orden", "OPCION", List.of("PRODUCCION", "COMPRA")),
                                new QbeCampoMetadato("cantidadSugerida", "Cantidad Planificada", "NUMERO", List.of()),
                                new QbeCampoMetadato("fechaRequerida", "Fecha Requerida", "FECHA", List.of()),
                                new QbeCampoMetadato("fechaLiberacion", "Fecha de Liberación", "FECHA", List.of()),
                                new QbeCampoMetadato("estadoOrden", "Estado", "OPCION", List.of("PLANIFICADA", "LIBERADA", "CONFIRMADA", "CANCELADA"))
                        )
                )
        );
    }

    public QbeResultadoResponse ejecutarConsulta(QbeConsultaRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = TenantContext.DEFAULT_TENANT_ID;
        }

        String entidad = request.entidad() != null ? request.entidad().toUpperCase() : "ARTICULOS";
        int pagina = request.pagina() != null && request.pagina() >= 0 ? request.pagina() : 0;
        int tamano = request.tamano() != null && request.tamano() > 0 ? Math.min(request.tamano(), 100) : 20;

        StringBuilder sqlSelect = new StringBuilder();
        StringBuilder sqlCount = new StringBuilder();
        StringBuilder sqlFromWhere = new StringBuilder();
        Map<String, Object> params = new HashMap<>();
        params.put("tenantId", tenantId);

        List<String> columnasDefinidas;

        switch (entidad) {
            case "INVENTARIO_STOCK" -> {
                columnasDefinidas = List.of("codigoArticulo", "descripcionArticulo", "codigoAlmacen", "nombreAlmacen", "cantidadDisponible", "cantidadReservada", "clasificacionAbc");
                sqlSelect.append("SELECT a.codigo, a.descripcion, CAST(alm.id_almacen AS VARCHAR(20)), alm.nombre, s.cantidad_disponible, s.cantidad_reservada, a.clasificacion_abc ");
                sqlCount.append("SELECT COUNT(s.id_stock) ");
                sqlFromWhere.append("FROM stock s ")
                        .append("JOIN articulo a ON a.id_articulo = s.id_articulo ")
                        .append("JOIN almacen alm ON alm.id_almacen = s.id_almacen ")
                        .append("WHERE s.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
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
                columnasDefinidas = List.of("codigoOrden", "codigoArticulo", "tipoOrden", "cantidadSugerida", "fechaRequerida", "fechaLiberacion", "estadoOrden");
                sqlSelect.append("SELECT CAST(o.id_orden_planificada AS VARCHAR(20)), a.codigo, o.tipo_orden, o.cantidad, o.fecha_requerida, o.fecha_liberacion, o.estado ");
                sqlCount.append("SELECT COUNT(o.id_orden_planificada) ");
                sqlFromWhere.append("FROM orden_planificada_mrp o ")
                        .append("JOIN articulo a ON a.id_articulo = o.id_articulo ")
                        .append("WHERE o.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "codigoOrden", "CAST(o.id_orden_planificada AS VARCHAR(20))",
                        "codigoArticulo", "a.codigo",
                        "tipoOrden", "o.tipo_orden",
                        "cantidadSugerida", "o.cantidad",
                        "fechaRequerida", "o.fecha_requerida",
                        "fechaLiberacion", "o.fecha_liberacion",
                        "estadoOrden", "o.estado"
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

    public byte[] exportarCsv(QbeConsultaRequest request) {
        // Ejecutar consulta sin paginación restringida (hasta 5000 registros para descarga)
        QbeConsultaRequest exportRequest = new QbeConsultaRequest(
                request.entidad(),
                request.filtros(),
                request.columnas(),
                request.ordenCampo(),
                request.ordenDireccion(),
                0,
                5000
        );

        QbeResultadoResponse resultado = ejecutarConsulta(exportRequest);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             OutputStreamWriter osw = new OutputStreamWriter(baos, StandardCharsets.UTF_8);
             PrintWriter writer = new PrintWriter(osw)) {

            // Escribir UTF-8 BOM para soporte automático en Excel
            baos.write(0xEF);
            baos.write(0xBB);
            baos.write(0xBF);

            // Cabeceras
            List<String> columnas = resultado.columnas();
            writer.println(String.join(";", columnas));

            // Filas
            for (Map<String, Object> fila : resultado.filas()) {
                List<String> celdas = new ArrayList<>();
                for (String col : columnas) {
                    Object val = fila.get(col);
                    String strVal = val != null ? String.valueOf(val).replace("\"", "\"\"") : "";
                    if (strVal.contains(";") || strVal.contains("\n") || strVal.contains("\"")) {
                        strVal = "\"" + strVal + "\"";
                    }
                    celdas.add(strVal);
                }
                writer.println(String.join(";", celdas));
            }

            writer.flush();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error al exportar consulta QBE a CSV", e);
        }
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
                        sql.append(" AND LOWER(CAST(").append(dbCol).append(" AS TEXT)) LIKE LOWER(:").append(pName).append(") ");
                        params.put(pName, "%" + f.valor().trim() + "%");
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
    // Nivel 2 Extendido: Inferencia de Consultas Dinámicas mediante IA (NLP)
    // =========================================================================

    public bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeInterpretacionResponse interpretarLenguajeNatural(
            bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeInterpretacionRequest request) {

        String prompt = request.prompt() != null ? request.prompt().trim() : "";
        String texto = java.text.Normalizer.normalize(prompt, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase();

        String entidad = "ARTICULOS";
        List<QbeFiltro> filtros = new ArrayList<>();
        List<String> columnas = new ArrayList<>();
        List<String> sugerencias = new ArrayList<>();
        StringBuilder explicacion = new StringBuilder();

        // 1. Detectar Entidad
        if (contiene(texto, "stock", "existencia", "almacen", "saldo", "disponible")) {
            entidad = "INVENTARIO_STOCK";
            columnas = List.of("codigoArticulo", "descripcionArticulo", "nombreAlmacen", "cantidadDisponible", "cantidadReservada", "clasificacionAbc");

            // Filtros Stock
            if (contiene(texto, "clase a")) filtros.add(new QbeFiltro("clasificacionAbc", "IGUAL", "A", null));
            if (contiene(texto, "clase b")) filtros.add(new QbeFiltro("clasificacionAbc", "IGUAL", "B", null));
            if (contiene(texto, "clase c")) filtros.add(new QbeFiltro("clasificacionAbc", "IGUAL", "C", null));

            extraerNumero(texto, "(?:menor a|<|menos de|inferior a)\\s*(\\d+)", "cantidadDisponible", "MENOR_QUE", filtros);
            extraerNumero(texto, "(?:mayor a|>|mas de|superior a)\\s*(\\d+)", "cantidadDisponible", "MAYOR_QUE", filtros);

            if (contiene(texto, "central")) filtros.add(new QbeFiltro("nombreAlmacen", "CONTIENE", "Central", null));
            if (contiene(texto, "materia")) filtros.add(new QbeFiltro("nombreAlmacen", "CONTIENE", "Materia", null));

            explicacion.append("Consulta sobre existencias de inventario físico y saldos por almacén.");
            sugerencias.add("Filtrar por almacén central");
            sugerencias.add("Stock con menos de 50 unidades");

        } else if (contiene(texto, "pedido", "cliente", "comprometido", "entrega", "venta")) {
            entidad = "PEDIDOS_CLIENTE";
            columnas = List.of("codigoPedido", "cliente", "fechaEmision", "fechaComprometida", "estado");

            if (contiene(texto, "confirmado", "confirmados")) filtros.add(new QbeFiltro("estado", "IGUAL", "CONFIRMADO", null));
            if (contiene(texto, "produccion")) filtros.add(new QbeFiltro("estado", "IGUAL", "EN_PRODUCCION", null));
            if (contiene(texto, "completado", "completados")) filtros.add(new QbeFiltro("estado", "IGUAL", "COMPLETADO", null));
            if (contiene(texto, "cancelado", "cancelados")) filtros.add(new QbeFiltro("estado", "IGUAL", "CANCELADO", null));
            if (contiene(texto, "borrador")) filtros.add(new QbeFiltro("estado", "IGUAL", "BORRADOR", null));

            explicacion.append("Consulta sobre demanda comercial y cartera de pedidos de clientes.");
            sugerencias.add("Pedidos en estado CONFIRMADO");
            sugerencias.add("Pedidos en EN_PRODUCCION");

        } else if (contiene(texto, "mps", "plan maestro", "pronostico", "atp")) {
            entidad = "PLAN_MPS";
            columnas = List.of("codigoArticulo", "descripcionArticulo", "anio", "semanaPeriodo", "cantidadMpsFinal", "disponibleParaPrometer");

            extraerNumero(texto, "semana\\s*(\\d+)", "semanaPeriodo", "IGUAL", filtros);
            extraerNumero(texto, "(?:ano|anio)\\s*(\\d{4})", "anio", "IGUAL", filtros);

            explicacion.append("Consulta sobre Plan Maestro de Producción (MPS) y cálculo ATP.");
            sugerencias.add("MPS semana 43");
            sugerencias.add("Productos con ATP mayor a 0");

        } else if (contiene(texto, "orden", "compra", "produccion", "sugerida")) {
            entidad = "ORDENES_MRP";
            columnas = List.of("codigoOrden", "codigoArticulo", "tipoOrden", "cantidadSugerida", "fechaRequerida", "estadoOrden");

            if (contiene(texto, "compra")) filtros.add(new QbeFiltro("tipoOrden", "IGUAL", "COMPRA", null));
            if (contiene(texto, "produccion", "fabricacion")) filtros.add(new QbeFiltro("tipoOrden", "IGUAL", "PRODUCCION", null));

            explicacion.append("Consulta sobre órdenes de compra y producción sugeridas por el motor MRP.");
            sugerencias.add("Órdenes de compra sugeridas");
            sugerencias.add("Órdenes de producción planificadas");

        } else {
            entidad = "ARTICULOS";
            columnas = List.of("codigo", "descripcion", "tipo", "origen", "clasificacionAbc", "leadTime", "activo");

            if (contiene(texto, "clase a", "categoria a")) filtros.add(new QbeFiltro("clasificacionAbc", "IGUAL", "A", null));
            if (contiene(texto, "clase b", "categoria b")) filtros.add(new QbeFiltro("clasificacionAbc", "IGUAL", "B", null));
            if (contiene(texto, "clase c", "categoria c")) filtros.add(new QbeFiltro("clasificacionAbc", "IGUAL", "C", null));

            if (contiene(texto, "fabricado", "fabricados", "producido")) filtros.add(new QbeFiltro("origen", "IGUAL", "FABRICADO", null));
            if (contiene(texto, "comprado", "comprados", "materia prima")) filtros.add(new QbeFiltro("origen", "IGUAL", "COMPRADO", null));

            extraerNumero(texto, "(?:lead time|tiempo de entrega|tiempo)\\s*(?:mayor a|>|mas de|superior a)\\s*(\\d+)", "leadTime", "MAYOR_QUE", filtros);
            extraerNumero(texto, "(?:lead time|tiempo de entrega|tiempo)\\s*(?:menor a|<|menos de|inferior a)\\s*(\\d+)", "leadTime", "MENOR_QUE", filtros);

            explicacion.append("Consulta sobre catálogo maestro de artículos, materiales y productos.");
            sugerencias.add("Artículos fabricados de clase A");
            sugerencias.add("Materiales comprados con lead time mayor a 5 días");
        }

        if (filtros.isEmpty()) {
            explicacion.append(" (Se muestran todos los registros disponibles sin filtros restrictivos).");
        } else {
            explicacion.append(String.format(" (Se aplicaron %d criterios inferidos).", filtros.size()));
        }

        QbeConsultaRequest consulta = new QbeConsultaRequest(
                entidad,
                filtros,
                columnas,
                columnas.isEmpty() ? null : columnas.get(0),
                "ASC",
                0,
                25
        );

        return new bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeInterpretacionResponse(
                consulta,
                explicacion.toString(),
                entidad,
                sugerencias
        );
    }

    private void extraerNumero(String texto, String regex, String campo, String operador, List<QbeFiltro> filtros) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(texto);
        if (m.find()) {
            filtros.add(new QbeFiltro(campo, operador, m.group(1), null));
        }
    }

    private boolean contiene(String texto, String... palabras) {
        for (String p : palabras) {
            if (texto.contains(p)) {
                return true;
            }
        }
        return false;
    }
}
