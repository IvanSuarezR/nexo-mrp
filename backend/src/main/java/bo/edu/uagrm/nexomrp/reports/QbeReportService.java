package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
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

    @PersistenceContext
    private EntityManager entityManager;

    private final QbeTraductorIa traductor;

    public QbeReportService(QbeTraductorIa traductor) {
        this.traductor = traductor;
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
                                new QbeCampoMetadato("estadoOrden", "Estado", "OPCION", List.of("PLANIFICADA", "LIBERADA", "CANCELADA"))
                        )
                )
        );
    }

    public QbeResultadoResponse ejecutarConsulta(QbeConsultaRequest request) {
        return ejecutar(request, 100);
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

    /** Archivo exportado de una consulta QBE. */
    public record ArchivoQbe(byte[] contenido, String tipoContenido, String extension) {
    }

    /** Exporta la consulta (hasta 5000 filas) en csv, xlsx o pdf, con los nombres legibles de cada campo. */
    public ArchivoQbe exportar(QbeConsultaRequest request, String formato) {
        QbeResultadoResponse resultado = ejecutar(new QbeConsultaRequest(
                request.entidad(), request.filtros(), request.columnas(), request.ordenCampo(),
                request.ordenDireccion(), 0, 5000), 5000);
        QbeEntidadMetadato entidad = metadato(resultado.entidad());
        List<String> titulos = resultado.columnas().stream().map(c -> etiquetaCampo(entidad, c)).toList();
        List<List<String>> filas = new ArrayList<>();
        for (Map<String, Object> fila : resultado.filas()) {
            filas.add(resultado.columnas().stream().map(c -> valorLegible(entidad, c, fila.get(c))).toList());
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

    /** PRODUCTO_TERMINADO → Producto terminado; true → Sí. */
    private static String valorLegible(QbeEntidadMetadato entidad, String campo, Object valor) {
        if (valor == null) {
            return "";
        }
        String tipo = entidad.campos().stream().filter(c -> c.campo().equals(campo)).map(QbeCampoMetadato::tipo)
                .findFirst().orElse("TEXTO");
        String texto = String.valueOf(valor);
        return switch (tipo) {
            case "OPCION" -> {
                String legible = texto.replace('_', ' ').toLowerCase();
                yield legible.isEmpty() ? legible : Character.toUpperCase(legible.charAt(0)) + legible.substring(1);
            }
            case "BOOLEANO" -> Boolean.parseBoolean(texto) ? "Sí" : "No";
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
                    + ("ENTRE".equalsIgnoreCase(f.operador()) ? " y " + f.valorHasta() : "");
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
    // Consultas en lenguaje natural: modelo de lenguaje si está configurado; si no, intérprete local
    // =========================================================================

    private static final String SQL_ALMACENES =
            "SELECT alm.nombre FROM almacen alm WHERE alm.id_empresa = :tenantId AND alm.activo = true ORDER BY alm.nombre";
    private static final String SQL_CLIENTES =
            "SELECT p.cliente FROM pedido_cliente p WHERE p.id_empresa = :tenantId GROUP BY p.cliente ORDER BY COUNT(*) DESC, p.cliente";

    public QbeInterpretacionResponse interpretarLenguajeNatural(QbeInterpretacionRequest request) {
        String prompt = request.prompt() != null ? request.prompt().trim() : "";
        List<String> almacenes = nombres(SQL_ALMACENES, 50);
        Optional<QbeConsultaRequest> traducida =
                traductor.traducir(prompt, getMetadatos(), almacenes, LocalDate.now());
        if (traducida.isPresent()) {
            QbeConsultaRequest consulta = traducida.get();
            String explicacion = "Consulta sobre " + metadato(consulta.entidad()).etiqueta().toLowerCase() + "."
                    + resumenCriterios(consulta.filtros().size());
            return new QbeInterpretacionResponse(consulta, explicacion, consulta.entidad(), sugerencias(), "IA", true);
        }
        return interpretarLocal(prompt, almacenes);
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

        if (contiene(texto, "stock", "existencia", "almacen", "saldo", "disponible")) {
            entidad = "INVENTARIO_STOCK";
            columnas = List.of("codigoArticulo", "descripcionArticulo", "nombreAlmacen", "cantidadDisponible", "cantidadReservada", "clasificacionAbc");
            agregarClaseAbc(texto, filtros);
            extraerNumero(texto, "(?:menor a|<|menos de|inferior a)\\s*(\\d+)", "cantidadDisponible", "MENOR_QUE", filtros);
            extraerNumero(texto, "(?:mayor a|>|mas de|superior a)\\s*(\\d+)", "cantidadDisponible", "MAYOR_QUE", filtros);
            String almacen = almacenMencionado(texto, almacenes);
            if (almacen != null) filtros.add(new QbeFiltro("nombreAlmacen", "CONTIENE", almacen, null));
            explicacion.append("Consulta sobre existencias de inventario físico y saldos por almacén.");

        } else if (contiene(texto, "pedido", "cliente", "comprometido", "entrega", "venta")) {
            entidad = "PEDIDOS_CLIENTE";
            columnas = List.of("codigoPedido", "cliente", "fechaEmision", "fechaComprometida", "estado");
            if (contiene(texto, "confirmado")) filtros.add(new QbeFiltro("estado", "IGUAL", "CONFIRMADO", null));
            if (contiene(texto, "produccion")) filtros.add(new QbeFiltro("estado", "IGUAL", "EN_PRODUCCION", null));
            if (contiene(texto, "completado")) filtros.add(new QbeFiltro("estado", "IGUAL", "COMPLETADO", null));
            if (contiene(texto, "cancelado")) filtros.add(new QbeFiltro("estado", "IGUAL", "CANCELADO", null));
            if (contiene(texto, "borrador")) filtros.add(new QbeFiltro("estado", "IGUAL", "BORRADOR", null));
            for (String cliente : nombres(SQL_CLIENTES, 200)) {
                if (!cliente.isBlank() && texto.contains(normalizar(cliente))) {
                    filtros.add(new QbeFiltro("cliente", "CONTIENE", cliente, null));
                    break;
                }
            }
            explicacion.append("Consulta sobre demanda comercial y cartera de pedidos de clientes.");

        } else if (contiene(texto, "mps", "plan maestro", "pronostico", "atp")) {
            entidad = "PLAN_MPS";
            columnas = List.of("codigoArticulo", "descripcionArticulo", "anio", "semanaPeriodo", "cantidadMpsFinal", "disponibleParaPrometer");
            extraerNumero(texto, "semana\\s*(\\d+)", "semanaPeriodo", "IGUAL", filtros);
            extraerNumero(texto, "(?:ano|anio)\\s*(\\d{4})", "anio", "IGUAL", filtros);
            explicacion.append("Consulta sobre plan maestro de producción (MPS) y cálculo ATP.");

        } else if (contiene(texto, "orden", "compra", "produccion", "sugerida")) {
            entidad = "ORDENES_MRP";
            columnas = List.of("codigoOrden", "codigoArticulo", "tipoOrden", "cantidadSugerida", "fechaRequerida", "estadoOrden");
            if (contiene(texto, "compra")) filtros.add(new QbeFiltro("tipoOrden", "IGUAL", "COMPRA", null));
            if (contiene(texto, "produccion", "fabricacion")) filtros.add(new QbeFiltro("tipoOrden", "IGUAL", "PRODUCCION", null));
            if (contiene(texto, "planificada")) filtros.add(new QbeFiltro("estadoOrden", "IGUAL", "PLANIFICADA", null));
            if (contiene(texto, "liberada")) filtros.add(new QbeFiltro("estadoOrden", "IGUAL", "LIBERADA", null));
            explicacion.append("Consulta sobre órdenes de compra y producción sugeridas por el motor MRP.");

        } else {
            entidad = "ARTICULOS";
            columnas = List.of("codigo", "descripcion", "tipo", "origen", "clasificacionAbc", "leadTime", "activo");
            agregarClaseAbc(texto, filtros);
            if (contiene(texto, "fabricado", "producido")) filtros.add(new QbeFiltro("origen", "IGUAL", "FABRICADO", null));
            if (contiene(texto, "comprado")) filtros.add(new QbeFiltro("origen", "IGUAL", "COMPRADO", null));
            if (contiene(texto, "materia prima", "materias primas")) filtros.add(new QbeFiltro("tipo", "IGUAL", "MATERIA_PRIMA", null));
            if (contiene(texto, "producto terminado", "productos terminados")) filtros.add(new QbeFiltro("tipo", "IGUAL", "PRODUCTO_TERMINADO", null));
            if (contiene(texto, "subensamble")) filtros.add(new QbeFiltro("tipo", "IGUAL", "SUBENSAMBLE", null));
            if (contiene(texto, "componente")) filtros.add(new QbeFiltro("tipo", "IGUAL", "COMPONENTE", null));
            extraerNumero(texto, "(?:lead time|tiempo de entrega|tiempo)\\s*(?:mayor a|>|mas de|superior a)\\s*(\\d+)", "leadTime", "MAYOR_QUE", filtros);
            extraerNumero(texto, "(?:lead time|tiempo de entrega|tiempo)\\s*(?:menor a|<|menos de|inferior a)\\s*(\\d+)", "leadTime", "MENOR_QUE", filtros);
            // Sin ninguna pista del catálogo la frase no se relacionó con nada: no se inventa una consulta.
            entendido = !filtros.isEmpty()
                    || contiene(texto, "articulo", "producto", "material", "catalogo", "insumo", "sku", "codigo", "item");
            explicacion.append("Consulta sobre catálogo maestro de artículos, materiales y productos.");
        }

        explicacion.append(resumenCriterios(filtros.size()));
        QbeConsultaRequest consulta = new QbeConsultaRequest(entidad, filtros, columnas, columnas.get(0), "ASC", 0, 25);
        return new QbeInterpretacionResponse(consulta, explicacion.toString(), entidad, sugerencias(), "LOCAL", entendido);
    }

    private static String resumenCriterios(int cantidad) {
        return cantidad == 0
                ? " (Se muestran todos los registros, sin criterios)."
                : cantidad == 1 ? " (Se aplicó 1 criterio)." : String.format(" (Se aplicaron %d criterios).", cantidad);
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
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("almacen(?:es)?\\s+(?!con\\b|de\\b|del\\b|que\\b|por\\b|y\\b|en\\b)([a-z0-9]{3,})")
                .matcher(texto);
        return m.find() ? m.group(1) : null;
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
