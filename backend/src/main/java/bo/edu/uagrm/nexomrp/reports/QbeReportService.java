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
                sqlSelect.append("SELECT o.codigo_orden, a.codigo, o.tipo_orden, o.cantidad, o.fecha_requerida, o.fecha_liberacion, o.estado ");
                sqlCount.append("SELECT COUNT(o.id_orden) ");
                sqlFromWhere.append("FROM orden_planificada_mrp o ")
                        .append("JOIN articulo a ON a.id_articulo = o.id_articulo ")
                        .append("WHERE o.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), Map.of(
                        "codigoOrden", "o.codigo_orden",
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
}
