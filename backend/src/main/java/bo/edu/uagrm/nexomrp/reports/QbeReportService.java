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
                ),
                new QbeEntidadMetadato(
                        "ORDENES_COMPRA",
                        "Órdenes de Compra a Proveedores",
                        "Compras emitidas: a quién, en qué estado, para cuándo y por cuánto",
                        List.of(
                                new QbeCampoMetadato("codigo", "Orden de compra", "TEXTO", List.of()),
                                new QbeCampoMetadato("proveedor", "Proveedor", "TEXTO", List.of()),
                                new QbeCampoMetadato("estado", "Estado", "OPCION", List.of("BORRADOR", "POR_APROBAR", "APROBADA", "PARCIAL", "RECIBIDA", "RECHAZADA", "CANCELADA")),
                                new QbeCampoMetadato("fechaEmision", "Fecha de emisión", "FECHA", List.of()),
                                new QbeCampoMetadato("fechaEntrega", "Fecha de entrega", "FECHA", List.of()),
                                new QbeCampoMetadato("total", "Total", "NUMERO", List.of()),
                                new QbeCampoMetadato("atrasada", "Atrasada", "BOOLEANO", List.of("true", "false"))
                        )
                ),
                new QbeEntidadMetadato(
                        "LINEAS_COMPRA",
                        "Artículos Comprados y por Recibir",
                        "Cada artículo de cada orden de compra: cuánto se pidió, cuánto llegó y cuánto falta",
                        List.of(
                                new QbeCampoMetadato("codigoOrden", "Orden de compra", "TEXTO", List.of()),
                                new QbeCampoMetadato("proveedor", "Proveedor", "TEXTO", List.of()),
                                new QbeCampoMetadato("codigoArticulo", "Código Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcionArticulo", "Descripción Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("cantidad", "Cantidad pedida", "NUMERO", List.of()),
                                new QbeCampoMetadato("cantidadRecibida", "Cantidad recibida", "NUMERO", List.of()),
                                new QbeCampoMetadato("pendiente", "Pendiente de recibir", "NUMERO", List.of()),
                                new QbeCampoMetadato("precioUnitario", "Precio Unitario", "NUMERO", List.of()),
                                new QbeCampoMetadato("fechaEntrega", "Fecha de entrega", "FECHA", List.of()),
                                new QbeCampoMetadato("estado", "Estado de la orden", "OPCION", List.of("BORRADOR", "POR_APROBAR", "APROBADA", "PARCIAL", "RECIBIDA", "RECHAZADA", "CANCELADA")),
                                new QbeCampoMetadato("porRecibir", "Por recibir", "BOOLEANO", List.of("true", "false"))
                        )
                ),
                new QbeEntidadMetadato(
                        "ORDENES_PRODUCCION",
                        "Órdenes de Producción",
                        "Lo que se fabrica en la planta: producto, cantidad, avance, estado y fechas",
                        List.of(
                                new QbeCampoMetadato("codigo", "Orden de producción", "TEXTO", List.of()),
                                new QbeCampoMetadato("codigoArticulo", "Código Producto", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcionArticulo", "Producto", "TEXTO", List.of()),
                                new QbeCampoMetadato("cantidadPlanificada", "Cantidad planificada", "NUMERO", List.of()),
                                new QbeCampoMetadato("cantidadProducida", "Cantidad producida", "NUMERO", List.of()),
                                new QbeCampoMetadato("estado", "Estado", "OPCION", List.of("PLANIFICADA", "LIBERADA", "EN_PROCESO", "CERRADA", "ANULADA")),
                                new QbeCampoMetadato("fechaInicio", "Fecha de inicio", "FECHA", List.of()),
                                new QbeCampoMetadato("fechaEntrega", "Fecha de entrega", "FECHA", List.of()),
                                new QbeCampoMetadato("atrasada", "Atrasada", "BOOLEANO", List.of("true", "false"))
                        )
                ),
                new QbeEntidadMetadato(
                        "LOTES",
                        "Lotes y Vencimientos",
                        "Existencias por lote con su fecha de vencimiento (solo lotes con saldo)",
                        List.of(
                                new QbeCampoMetadato("lote", "Lote", "TEXTO", List.of()),
                                new QbeCampoMetadato("codigoArticulo", "Código Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("descripcionArticulo", "Descripción Artículo", "TEXTO", List.of()),
                                new QbeCampoMetadato("nombreAlmacen", "Nombre Almacén", "TEXTO", List.of()),
                                new QbeCampoMetadato("cantidad", "Cantidad", "NUMERO", List.of()),
                                new QbeCampoMetadato("fechaVencimiento", "Fecha de vencimiento", "FECHA", List.of())
                        )
                ),
                new QbeEntidadMetadato(
                        "LISTA_MATERIALES",
                        "Lista de Materiales (BOM) Vigente",
                        "Qué lleva cada producto y en qué productos se usa cada material",
                        List.of(
                                new QbeCampoMetadato("codigoProducto", "Código Producto", "TEXTO", List.of()),
                                new QbeCampoMetadato("producto", "Producto", "TEXTO", List.of()),
                                new QbeCampoMetadato("codigoComponente", "Código Componente", "TEXTO", List.of()),
                                new QbeCampoMetadato("componente", "Componente", "TEXTO", List.of()),
                                new QbeCampoMetadato("cantidad", "Cantidad por unidad", "NUMERO", List.of()),
                                new QbeCampoMetadato("merma", "Merma (%)", "NUMERO", List.of()),
                                new QbeCampoMetadato("version", "Versión", "NUMERO", List.of())
                        )
                )
        );
    }

    /** "campo", "columna", ... en orden: más de diez pares no caben en {@code Map.of}. */
    private static Map<String, String> columnas(String... pares) {
        Map<String, String> mapa = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put(pares[i], pares[i + 1]);
        }
        return mapa;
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
            // Sprint 3: compras, producción, lotes y lista de materiales. "atrasada" y "porRecibir" se calculan como
            // texto 'true'/'false' para que el filtro IGUAL valga igual en PostgreSQL y en H2.
            case "ORDENES_COMPRA" -> {
                columnasDefinidas = List.of("codigo", "proveedor", "estado", "fechaEmision", "fechaEntrega", "total", "atrasada");
                sqlSelect.append("SELECT oc.codigo, pr.razon_social, oc.estado, oc.fecha_emision, oc.fecha_entrega, ")
                        .append("(SELECT COALESCE(SUM(l.cantidad * l.precio_unitario), 0) FROM orden_compra_linea l WHERE l.id_orden_compra = oc.id_orden_compra), ")
                        .append("CASE WHEN oc.estado IN ('APROBADA', 'PARCIAL') AND oc.fecha_entrega < CURRENT_DATE THEN 'true' ELSE 'false' END ");
                sqlCount.append("SELECT COUNT(oc.id_orden_compra) ");
                sqlFromWhere.append("FROM orden_compra oc ")
                        .append("JOIN proveedor pr ON pr.id_proveedor = oc.id_proveedor ")
                        .append("WHERE oc.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), columnas(
                        "codigo", "oc.codigo",
                        "proveedor", "pr.razon_social",
                        "estado", "oc.estado",
                        "fechaEmision", "oc.fecha_emision",
                        "fechaEntrega", "oc.fecha_entrega",
                        "total", "(SELECT COALESCE(SUM(l.cantidad * l.precio_unitario), 0) FROM orden_compra_linea l WHERE l.id_orden_compra = oc.id_orden_compra)",
                        "atrasada", "CASE WHEN oc.estado IN ('APROBADA', 'PARCIAL') AND oc.fecha_entrega < CURRENT_DATE THEN 'true' ELSE 'false' END"
                ));
            }
            case "LINEAS_COMPRA" -> {
                columnasDefinidas = List.of("codigoOrden", "proveedor", "codigoArticulo", "descripcionArticulo", "cantidad",
                        "cantidadRecibida", "pendiente", "precioUnitario", "fechaEntrega", "estado", "porRecibir");
                sqlSelect.append("SELECT oc.codigo, pr.razon_social, a.codigo, a.descripcion, l.cantidad, l.cantidad_recibida, ")
                        .append("l.cantidad - l.cantidad_recibida, l.precio_unitario, oc.fecha_entrega, oc.estado, ")
                        .append("CASE WHEN oc.estado IN ('APROBADA', 'PARCIAL') AND l.cantidad > l.cantidad_recibida THEN 'true' ELSE 'false' END ");
                sqlCount.append("SELECT COUNT(l.id_linea) ");
                sqlFromWhere.append("FROM orden_compra_linea l ")
                        .append("JOIN orden_compra oc ON oc.id_orden_compra = l.id_orden_compra ")
                        .append("JOIN proveedor pr ON pr.id_proveedor = oc.id_proveedor ")
                        .append("JOIN articulo a ON a.id_articulo = l.id_articulo ")
                        .append("WHERE oc.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), columnas(
                        "codigoOrden", "oc.codigo",
                        "proveedor", "pr.razon_social",
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
                        "cantidad", "l.cantidad",
                        "cantidadRecibida", "l.cantidad_recibida",
                        "pendiente", "(l.cantidad - l.cantidad_recibida)",
                        "precioUnitario", "l.precio_unitario",
                        "fechaEntrega", "oc.fecha_entrega",
                        "estado", "oc.estado",
                        "porRecibir", "CASE WHEN oc.estado IN ('APROBADA', 'PARCIAL') AND l.cantidad > l.cantidad_recibida THEN 'true' ELSE 'false' END"
                ));
            }
            case "ORDENES_PRODUCCION" -> {
                columnasDefinidas = List.of("codigo", "codigoArticulo", "descripcionArticulo", "cantidadPlanificada",
                        "cantidadProducida", "estado", "fechaInicio", "fechaEntrega", "atrasada");
                sqlSelect.append("SELECT op.codigo, a.codigo, a.descripcion, op.cantidad_planificada, op.cantidad_producida, ")
                        .append("op.estado, op.fecha_inicio, op.fecha_entrega, ")
                        .append("CASE WHEN op.estado IN ('PLANIFICADA', 'LIBERADA', 'EN_PROCESO') AND op.fecha_entrega < CURRENT_DATE THEN 'true' ELSE 'false' END ");
                sqlCount.append("SELECT COUNT(op.id_orden_produccion) ");
                sqlFromWhere.append("FROM orden_produccion op ")
                        .append("JOIN articulo a ON a.id_articulo = op.id_articulo ")
                        .append("WHERE op.id_empresa = :tenantId ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), columnas(
                        "codigo", "op.codigo",
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
                        "cantidadPlanificada", "op.cantidad_planificada",
                        "cantidadProducida", "op.cantidad_producida",
                        "estado", "op.estado",
                        "fechaInicio", "op.fecha_inicio",
                        "fechaEntrega", "op.fecha_entrega",
                        "atrasada", "CASE WHEN op.estado IN ('PLANIFICADA', 'LIBERADA', 'EN_PROCESO') AND op.fecha_entrega < CURRENT_DATE THEN 'true' ELSE 'false' END"
                ));
            }
            case "LOTES" -> {
                columnasDefinidas = List.of("lote", "codigoArticulo", "descripcionArticulo", "nombreAlmacen", "cantidad", "fechaVencimiento");
                sqlSelect.append("SELECT l.lote, a.codigo, a.descripcion, alm.nombre, l.cantidad, l.fecha_vencimiento ");
                sqlCount.append("SELECT COUNT(l.id_lote) ");
                sqlFromWhere.append("FROM lote_stock l ")
                        .append("JOIN articulo a ON a.id_articulo = l.id_articulo ")
                        .append("JOIN almacen alm ON alm.id_almacen = l.id_almacen ")
                        .append("WHERE l.id_empresa = :tenantId AND l.cantidad > 0 ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), columnas(
                        "lote", "l.lote",
                        "codigoArticulo", "a.codigo",
                        "descripcionArticulo", "a.descripcion",
                        "nombreAlmacen", "alm.nombre",
                        "cantidad", "l.cantidad",
                        "fechaVencimiento", "l.fecha_vencimiento"
                ));
            }
            case "LISTA_MATERIALES" -> {
                columnasDefinidas = List.of("codigoProducto", "producto", "codigoComponente", "componente", "cantidad", "merma", "version");
                sqlSelect.append("SELECT p.codigo, p.descripcion, c.codigo, c.descripcion, d.cantidad, d.merma, b.version ");
                sqlCount.append("SELECT COUNT(d.id_detalle) ");
                sqlFromWhere.append("FROM bom_detalle d ")
                        .append("JOIN bom b ON b.id_bom = d.id_bom ")
                        .append("JOIN articulo p ON p.id_articulo = b.id_articulo ")
                        .append("JOIN articulo c ON c.id_articulo = d.id_articulo_componente ")
                        .append("WHERE b.id_empresa = :tenantId AND b.estado = 'ACTIVO' ");
                aplicarFiltros(sqlFromWhere, params, request.filtros(), columnas(
                        "codigoProducto", "p.codigo",
                        "producto", "p.descripcion",
                        "codigoComponente", "c.codigo",
                        "componente", "c.descripcion",
                        "cantidad", "d.cantidad",
                        "merma", "d.merma",
                        "version", "b.version"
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

    /**
     * El campo como se diría en una frase: "Nombre Almacén" → "almacén", "Descripción Artículo" → "artículo",
     * "Clase ABC" → "clase ABC". Las siglas quedan en mayúsculas.
     */
    public static String nombreNatural(String etiqueta) {
        String texto = etiqueta.strip();
        for (String prefijo : List.of("Nombre de ", "Nombre del ", "Nombre ", "Descripción de ", "Descripción del ",
                "Descripción ")) {
            if (texto.length() > prefijo.length() && texto.regionMatches(true, 0, prefijo, 0, prefijo.length())) {
                texto = texto.substring(prefijo.length());
                break;
            }
        }
        List<String> palabras = new ArrayList<>();
        for (String palabra : texto.split(" ")) {
            boolean sigla = palabra.length() > 1 && palabra.equals(palabra.toUpperCase(java.util.Locale.ROOT))
                    && !palabra.equals(palabra.toLowerCase(java.util.Locale.ROOT));
            palabras.add(sigla ? palabra : palabra.toLowerCase(java.util.Locale.ROOT));
        }
        return String.join(" ", palabras);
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
                    : titulo) + "." + resumenCriterios(consulta.filtros().size())
                    + (consulta.agrupacion() != null
                            ? " " + describirAgrupacion(metadato(consulta.entidad()), consulta.agrupacion()) + "."
                            : "");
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

    /** Un grupo de una consulta agrupada: lo que se ve ("Almacén de Herrajes"), cuántas filas y el valor resumido. */
    public record Grupo(String etiqueta, long registros, BigDecimal valor) {
    }

    /** Agrupa las filas como lo pide la consulta, de mayor a menor valor. */
    public List<Grupo> agrupar(QbeResultadoResponse resultado, ReportDtos.QbeAgrupacion agrupacion) {
        QbeEntidadMetadato entidad = metadato(resultado.entidad());
        Map<String, long[]> conteos = new LinkedHashMap<>();
        Map<String, BigDecimal> sumas = new HashMap<>();
        for (Map<String, Object> fila : resultado.filas()) {
            String clave = valorLegible(entidad, agrupacion.campo(), fila.get(agrupacion.campo()));
            clave = clave.isBlank() ? "Sin dato" : clave;
            conteos.computeIfAbsent(clave, k -> new long[1])[0]++;
            Object numero = agrupacion.metrica() != null ? fila.get(agrupacion.metrica()) : null;
            if (numero instanceof Number) {
                sumas.merge(clave, new BigDecimal(numero.toString()), BigDecimal::add);
            }
        }
        List<Grupo> grupos = new ArrayList<>();
        conteos.forEach((clave, n) -> {
            BigDecimal suma = sumas.getOrDefault(clave, BigDecimal.ZERO);
            BigDecimal valor = switch (agrupacion.tipo()) {
                case "SUMA" -> suma;
                case "PROMEDIO" -> suma.divide(BigDecimal.valueOf(n[0]), 2, java.math.RoundingMode.HALF_UP);
                default -> BigDecimal.valueOf(n[0]);
            };
            grupos.add(new Grupo(clave, n[0], valor));
        });
        grupos.sort(java.util.Comparator.comparing(Grupo::valor).reversed());
        return grupos;
    }

    /** El nombre que ve la persona de un campo de una entidad: nombreAlmacen → Nombre Almacén. */
    public String etiquetaDe(String entidad, String campo) {
        return etiquetaCampo(metadato(entidad), campo);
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

    private static final String SQL_PROVEEDORES =
            "SELECT pr.razon_social FROM proveedor pr WHERE pr.id_empresa = :tenantId AND pr.activo = true ORDER BY pr.razon_social";
    private static final String SQL_ARTICULO_PARECIDO =
            "SELECT COUNT(*) FROM articulo a WHERE a.id_empresa = :tenantId AND TRANSLATE(LOWER(a.descripcion), '"
                    + CON_TILDE + "', '" + SIN_TILDE + "') LIKE :texto";

    /** Qué cantidad se suma al resumir cada consulta ("cuánto hay", "stock por almacén"). */
    public static final Map<String, String> METRICAS = Map.ofEntries(
            Map.entry("INVENTARIO_STOCK", "cantidadDisponible"),
            Map.entry("ORDENES_MRP", "cantidadSugerida"),
            Map.entry("PLAN_MPS", "cantidadMpsFinal"),
            Map.entry("LINEAS_PEDIDO", "cantidad"),
            Map.entry("MOVIMIENTOS_INVENTARIO", "cantidad"),
            Map.entry("ORDENES_COMPRA", "total"),
            Map.entry("LINEAS_COMPRA", "cantidad"),
            Map.entry("ORDENES_PRODUCCION", "cantidadPlanificada"),
            Map.entry("LOTES", "cantidad"));

    private QbeInterpretacionResponse interpretarLocal(String prompt, List<String> almacenes) {
        String texto = normalizar(prompt);
        // Las cantidades dictadas ("más de cien") se leen en cifras; los nombres ("base de cinco puntas") quedan igual.
        String cifras = conNumeros(texto);

        String entidad;
        boolean entendido = true;
        List<QbeFiltro> filtros = new ArrayList<>();
        List<String> columnas;
        StringBuilder explicacion = new StringBuilder();

        Integer limite = limitePedido(cifras);
        String ordenCampo = null;
        String ordenDireccion = "ASC";

        // Lo que pide el MRP (sugerencias) frente a las órdenes reales que ya se emitieron.
        boolean pedirACompras = contiene(texto, "pedirle", "hay que pedir", "tengo que pedir", "que pedir", "falta comprar",
                "hay que comprar", "tengo que comprar", "sugerencia", "sugerid");
        boolean delMrp = pedirACompras || contiene(texto, "planificad", "mrp", "hay que fabricar", "que fabricar",
                "hay que producir", "tengo que fabricar", "tengo que producir");
        boolean precio = contiene(texto, "a cuanto compra", "a que precio", "cuanto cuesta", "cuanto nos cuesta");
        boolean comprasReales = !delMrp && !precio && contiene(texto, "orden de compra", "ordenes de compra", "compras aprobadas",
                "compras por aprobar", "por aprobar", "compras pendientes", "compras atrasadas", "por recibir", "falta recibir",
                "pendiente de recibir", "pendientes de recibir", "cuanto compramos", "que compramos", "cuanto gastamos",
                "gasto en compras", "compras del", "compras de este", "compras de esta", "compras emitidas", "no llego",
                "no llegaron", "compras a ", "compras por")
                || (!delMrp && !precio && contiene(texto, "compra", "compramos", "gastamos") && contiene(texto, "atrasad", "retrasad",
                        "aprobad", "aprobar", "rechazad", "recibid", "emitid", "cancelad", "borrador", "demorad", "gast"));
        boolean produccionReal = !delMrp && contiene(texto, "orden de produccion", "ordenes de produccion", "en proceso",
                "se esta fabricando", "estamos fabricando", "en fabricacion", "produccion en curso", "cuanto producimos",
                "cuanto se produjo", "que se produjo", "lo producido")
                || (!delMrp && contiene(texto, "produccion", "fabricacion") && contiene(texto, "atrasad", "retrasad", "demorad",
                        "en proceso", "cerrad", "liberad", "anulad", "en curso"));
        boolean listaMateriales = contiene(texto, "lista de materiales", "receta", "que lleva", "de que esta hech",
                "componentes de", "componentes del", "en que se usa", "donde se usa", "que productos usan",
                "en que productos", "bom ", "materiales de la", "materiales del");

        if (listaMateriales) {
            entidad = "LISTA_MATERIALES";
            columnas = List.of("codigoProducto", "producto", "codigoComponente", "componente", "cantidad", "merma", "version");
            boolean usos = contiene(texto, "se usa", "usan", "en que productos", "donde va");
            String nombre = usos
                    ? articuloMencionado(texto, "se usa(?:n)?", "usan", "donde va")
                    : articuloMencionado(texto, "que llevan?", "de que esta(?:n)? hech[oa]s?", "componentes del?",
                            "receta del?", "lista de materiales del?", "materiales del?(?: la)?");
            if (nombre != null && existeArticuloParecido(nombre)) {
                filtros.add(new QbeFiltro(usos ? "componente" : "producto", "CONTIENE", nombre, null));
            }
            // "Receta de cocina" no es una lista de materiales: sin un producto real que nombrar no se inventa.
            entendido = !filtros.isEmpty() || contiene(texto, "lista de materiales", "bom ", "componentes");
            ordenCampo = usos ? "componente" : "producto";
            explicacion.append(usos ? "Consulta sobre en qué productos se usa un material (lista de materiales vigente)."
                    : "Consulta sobre la lista de materiales vigente de los productos.");

        } else if (contiene(texto, "lote", "por vencer", "vencimiento", "caduc")
                || (contiene(texto, "vence", "vencen", "venza", "venzan") && !contiene(texto, "pedido", "orden", "compra"))) {
            entidad = "LOTES";
            columnas = List.of("lote", "codigoArticulo", "descripcionArticulo", "nombreAlmacen", "cantidad", "fechaVencimiento");
            String articulo = articuloMencionado(texto, "lotes? del?", "vencen? (?:el|la|los|las)?", "vencimientos? del?");
            if (articulo != null && !articulo.startsWith("este") && !articulo.startsWith("esta") && !articulo.startsWith("proxim")) {
                filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", articulo, null));
            }
            String almacen = almacenMencionado(texto, almacenes);
            if (almacen != null) filtros.add(new QbeFiltro("nombreAlmacen", "CONTIENE", almacen, null));
            if (contiene(texto, "vencido", "ya vencio", "ya vencieron", "caducado")) {
                filtros.add(new QbeFiltro("fechaVencimiento", "MENOR_QUE", LocalDate.now().toString(), null));
            } else if (!agregarPeriodo(cifras, "fechaVencimiento", filtros) && contiene(texto, "por vencer", "vence", "venza", "pronto")) {
                // "Por vencer" sin fecha: el mes que viene, como la alerta de lotes.
                filtros.add(new QbeFiltro("fechaVencimiento", "ENTRE", LocalDate.now().toString(),
                        LocalDate.now().plusDays(30).toString()));
            }
            ordenCampo = "fechaVencimiento";
            explicacion.append("Consulta sobre lotes con saldo y su fecha de vencimiento.");

        } else if (comprasReales) {
            boolean porLinea = contiene(texto, "por recibir", "falta recibir", "pendiente de recibir", "pendientes de recibir",
                    "cuanto compramos", "que compramos", "articulos comprados", "lo que compramos", "unidades", "piezas");
            String proveedor = nombreMencionado(texto, nombres(SQL_PROVEEDORES, 200));
            if (porLinea) {
                entidad = "LINEAS_COMPRA";
                columnas = List.of("codigoOrden", "proveedor", "codigoArticulo", "descripcionArticulo", "cantidad",
                        "cantidadRecibida", "pendiente", "precioUnitario", "fechaEntrega", "estado");
                if (contiene(texto, "por recibir", "falta recibir", "pendiente de recibir", "pendientes de recibir")) {
                    filtros.add(new QbeFiltro("porRecibir", "IGUAL", "true", null));
                }
                extraerNumero(cifras, "(?:mayor a|>|mas de|superior a|por encima de)\\s*(\\d+)", "cantidad", "MAYOR_QUE", filtros);
                String articulo = articuloMencionado(texto, "recibir del?", "compramos(?: de)?", "cuant[oa]s?(?: de)?");
                if (articulo != null && (proveedor == null || !normalizar(proveedor).contains(articulo))) {
                    filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", articulo, null));
                }
                explicacion.append("Consulta sobre los artículos de las órdenes de compra: lo pedido, lo recibido y lo que falta.");
            } else {
                entidad = "ORDENES_COMPRA";
                columnas = List.of("codigo", "proveedor", "estado", "fechaEmision", "fechaEntrega", "total", "atrasada");
                if (contiene(texto, "por aprobar", "sin aprobar", "pendientes de aprobar", "falta aprobar")) {
                    filtros.add(new QbeFiltro("estado", "IGUAL", "POR_APROBAR", null));
                } else if (contiene(texto, "aprobad")) {
                    filtros.add(new QbeFiltro("estado", "IGUAL", "APROBADA", null));
                }
                if (contiene(texto, "borrador")) filtros.add(new QbeFiltro("estado", "IGUAL", "BORRADOR", null));
                if (contiene(texto, "rechazad")) filtros.add(new QbeFiltro("estado", "IGUAL", "RECHAZADA", null));
                if (contiene(texto, "cancelad", "anulad")) filtros.add(new QbeFiltro("estado", "IGUAL", "CANCELADA", null));
                if (contiene(texto, "en parte", "parcial")) filtros.add(new QbeFiltro("estado", "IGUAL", "PARCIAL", null));
                else if (contiene(texto, "recibidas", "completas", "ya llegaron")) filtros.add(new QbeFiltro("estado", "IGUAL", "RECIBIDA", null));
                if (contiene(texto, "atrasad", "retrasad", "vencid", "no llego", "no llegaron", "demorad")) {
                    filtros.add(new QbeFiltro("atrasada", "IGUAL", "true", null));
                }
                extraerNumero(cifras, "(?:mayor a|>|mas de|superior a|por encima de)\\s*(\\d+)", "total", "MAYOR_QUE", filtros);
                extraerNumero(cifras, "(?:menor a|<|menos de|inferior a|por debajo de)\\s*(\\d+)", "total", "MENOR_QUE", filtros);
                ordenCampo = "fechaEmision";
                ordenDireccion = "DESC";
                explicacion.append("Consulta sobre las órdenes de compra emitidas a los proveedores.");
            }
            if (proveedor != null) filtros.add(new QbeFiltro("proveedor", "CONTIENE", proveedor, null));
            agregarPeriodo(cifras, contiene(texto, "entrega", "llega", "llegan") || porLinea ? "fechaEntrega" : "fechaEmision", filtros);

        } else if (produccionReal) {
            entidad = "ORDENES_PRODUCCION";
            columnas = List.of("codigo", "codigoArticulo", "descripcionArticulo", "cantidadPlanificada", "cantidadProducida",
                    "estado", "fechaInicio", "fechaEntrega", "atrasada");
            if (contiene(texto, "planificada")) filtros.add(new QbeFiltro("estado", "IGUAL", "PLANIFICADA", null));
            if (contiene(texto, "liberada")) filtros.add(new QbeFiltro("estado", "IGUAL", "LIBERADA", null));
            if (contiene(texto, "en proceso", "en curso", "fabricando", "en fabricacion")) filtros.add(new QbeFiltro("estado", "IGUAL", "EN_PROCESO", null));
            if (contiene(texto, "cerrad", "terminad", "finalizad", "producido", "se produjo", "producimos")) filtros.add(new QbeFiltro("estado", "IGUAL", "CERRADA", null));
            if (contiene(texto, "anulad", "cancelad")) filtros.add(new QbeFiltro("estado", "IGUAL", "ANULADA", null));
            if (contiene(texto, "atrasad", "retrasad", "vencid", "demorad")) filtros.add(new QbeFiltro("atrasada", "IGUAL", "true", null));
            String producto = articuloMencionado(texto, "produccion del?", "fabricando", "producimos", "se produjo");
            if (producto != null && existeArticuloParecido(producto)) {
                filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", producto, null));
            }
            agregarPeriodo(cifras, contiene(texto, "inici", "empez", "arranc") ? "fechaInicio" : "fechaEntrega", filtros);
            ordenCampo = "fechaEntrega";
            explicacion.append("Consulta sobre las órdenes de producción de la planta.");

        } else if (contiene(texto, "proveedor", "quien me vende", "quien vende", "quien nos vende", "a cuanto compra",
                "quien nos provee", "quien provee", "suplidor", "abastece", "a que precio", "cuanto cuesta", "cuanto nos cuesta",
                "mas barato") && !pedirACompras) {
            entidad = "PROVEEDORES";
            columnas = List.of("proveedor", "contacto", "telefono", "codigoArticulo", "descripcionArticulo", "precioUnitario", "tiempoEntrega");
            String articulo = articuloMencionado(texto, "proveedor(?:es)? del?", "quien (?:me |nos )?vende", "a cuanto compr\\w+",
                    "quien (?:nos )?provee", "abastece", "mas (?:barato|economico|rapido) del?", "a que precio compr\\w+",
                    "cuanto (?:nos )?cuesta");
            if (articulo != null) filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", articulo, null));
            if (contiene(texto, "mas barato", "menor precio", "mas economico")) ordenCampo = "precioUnitario";
            if (contiene(texto, "mas rapido", "entrega mas rapido", "menos tarda")) ordenCampo = "tiempoEntrega";
            explicacion.append("Consulta sobre proveedores y los artículos que suministran.");

        } else if (contiene(texto, "alerta", "excepcion", "problema", "se atraso", "mensajes del mrp")) {
            entidad = "EXCEPCIONES_MRP";
            columnas = List.of("codigoArticulo", "descripcionArticulo", "tipoExcepcion", "mensaje", "fechaGeneracion");
            if (contiene(texto, "vencid", "atrasad", "liberar tarde", "plazo")) {
                filtros.add(new QbeFiltro("tipoExcepcion", "IGUAL", "LEAD_TIME_VENCIDO", null));
            }
            explicacion.append("Consulta sobre las alertas de la corrida vigente del MRP.");

        } else if (contiene(texto, "movimiento", "entrada", "salida", "ajuste", "que entro", "que salio", "kardex", "ingreso",
                "egreso", "despacho", "consumo", "se saco", "sacaron")) {
            entidad = "MOVIMIENTOS_INVENTARIO";
            columnas = List.of("fecha", "tipo", "codigoArticulo", "descripcionArticulo", "nombreAlmacen", "cantidad", "motivo");
            if (contiene(texto, "entrada", "entro", "ingreso")) filtros.add(new QbeFiltro("tipo", "IGUAL", "ENTRADA", null));
            if (contiene(texto, "salida", "salio", "egreso", "despacho", "consumo", "se saco", "sacaron")) filtros.add(new QbeFiltro("tipo", "IGUAL", "SALIDA", null));
            if (contiene(texto, "ajuste")) filtros.add(new QbeFiltro("tipo", "CONTIENE", "AJUSTE", null));
            String almacen = almacenMencionado(texto, almacenes);
            if (almacen != null) filtros.add(new QbeFiltro("nombreAlmacen", "CONTIENE", almacen, null));
            String articulo = articuloMencionado(texto, "kardex del?", "movimientos? del?", "(?:entradas|salidas) del?");
            if (articulo != null && existeArticuloParecido(articulo)) {
                filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", articulo, null));
            }
            agregarPeriodo(cifras, "fecha", filtros);
            ordenCampo = "fecha";
            ordenDireccion = "DESC";
            explicacion.append("Consulta sobre los movimientos de inventario.");

        } else if (contiene(texto, "pidio", "pidieron", "han pedido", "nos piden", "encargaron", "se vendio", "vendimos")) {
            entidad = "LINEAS_PEDIDO";
            columnas = List.of("codigoPedido", "cliente", "codigoArticulo", "descripcionArticulo", "cantidad", "fechaComprometida", "estado");
            String articulo = articuloMencionado(texto, "pidio", "me pidio", "pidieron", "han pedido", "nos piden", "encargaron",
                    "cuant[oa]s", "vendimos");
            if (articulo != null) filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", articulo, null));
            String cliente = nombreMencionado(texto, nombres(SQL_CLIENTES, 200));
            if (cliente != null) filtros.add(new QbeFiltro("cliente", "CONTIENE", cliente, null));
            agregarPeriodo(cifras, "fechaComprometida", filtros);
            explicacion.append("Consulta sobre los productos que pidieron los clientes.");

        } else if (contiene(texto, "stock", "existencia", "almacen", "bodega", "deposito", "saldo", "disponible", "cuanto hay",
                "nos queda", "queda de", "quedan", "acaban", "acabando", "acabarse", "tenemos", "inventario", "agotad", "en cero")) {
            entidad = "INVENTARIO_STOCK";
            columnas = List.of("codigoArticulo", "descripcionArticulo", "nombreAlmacen", "cantidadDisponible", "cantidadReservada", "clasificacionAbc");
            agregarClaseAbc(texto, filtros);
            if (contiene(texto, "producto terminado", "productos terminados", "terminados")) filtros.add(new QbeFiltro("tipoArticulo", "IGUAL", "PRODUCTO_TERMINADO", null));
            if (contiene(texto, "materia prima", "materias primas")) filtros.add(new QbeFiltro("tipoArticulo", "IGUAL", "MATERIA_PRIMA", null));
            if (contiene(texto, "componente")) filtros.add(new QbeFiltro("tipoArticulo", "IGUAL", "COMPONENTE", null));
            extraerNumero(cifras, "(?:menor a|<|menos de|inferior a|por debajo de)\\s*(\\d+)", "cantidadDisponible", "MENOR_QUE", filtros);
            extraerNumero(cifras, "(?:mayor a|>|mas de|superior a|por encima de)\\s*(\\d+)", "cantidadDisponible", "MAYOR_QUE", filtros);
            if (contiene(texto, "agotad", "en cero", "sin stock", "no hay")) filtros.add(new QbeFiltro("cantidadDisponible", "IGUAL", "0", null));
            if (contiene(texto, "reservad")) filtros.add(new QbeFiltro("cantidadReservada", "MAYOR_QUE", "0", null));
            String almacen = almacenMencionado(texto, almacenes);
            // "Terminados" ya filtró el tipo: si además es el nombre de un almacén, vale el almacén.
            if (almacen != null) {
                filtros.removeIf(f -> f.campo().equals("tipoArticulo") && contiene(normalizar(almacen), "terminado"));
                filtros.add(new QbeFiltro("nombreAlmacen", "CONTIENE", almacen, null));
            }
            String articulo = articuloMencionado(texto, "cuanto hay de", "stock de", "existencias? de", "nos queda de", "nos queda",
                    "queda de", "nos quedan", "inventario de", "cuant[oa]s");
            if (articulo != null && !contiene(articulo, "almacen", "bodega", "deposito", "producto", "materia", "stock")) {
                filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", articulo, null));
            }
            if (contiene(texto, "acaban", "acabando", "acabarse", "poco stock", "stock bajo", "bajo stock", "menos stock", "escas")) {
                ordenCampo = "cantidadDisponible";
            }
            if (contiene(texto, "mas stock", "mayor stock", "mas hay", "mas tenemos")) {
                ordenCampo = "cantidadDisponible";
                ordenDireccion = "DESC";
            }
            explicacion.append("Consulta sobre existencias de inventario físico y saldos por almacén.");

        } else if (contiene(texto, "pedido", "cliente", "comprometido", "entrega", "venta", "encargo")) {
            entidad = "PEDIDOS_CLIENTE";
            columnas = List.of("codigoPedido", "cliente", "fechaEmision", "fechaComprometida", "estado");
            if (contiene(texto, "confirmado")) filtros.add(new QbeFiltro("estado", "IGUAL", "CONFIRMADO", null));
            if (contiene(texto, "produccion")) filtros.add(new QbeFiltro("estado", "IGUAL", "EN_PRODUCCION", null));
            if (contiene(texto, "completado", "entregados", "cumplidos")) filtros.add(new QbeFiltro("estado", "IGUAL", "COMPLETADO", null));
            if (contiene(texto, "cancelado", "anulado")) filtros.add(new QbeFiltro("estado", "IGUAL", "CANCELADO", null));
            if (contiene(texto, "borrador")) filtros.add(new QbeFiltro("estado", "IGUAL", "BORRADOR", null));
            if (contiene(texto, "atrasad", "retrasad", "vencid", "pendiente", "por entregar", "sin entregar",
                    "no se han entregado", "no entregad", "abiertos")) {
                filtros.add(new QbeFiltro("estado", "DIFERENTE", "COMPLETADO", null));
                filtros.add(new QbeFiltro("estado", "DIFERENTE", "CANCELADO", null));
            }
            if (contiene(texto, "atrasad", "retrasad", "vencid")) {
                filtros.add(new QbeFiltro("fechaComprometida", "MENOR_QUE", LocalDate.now().toString(), null));
            }
            agregarPeriodo(cifras, contiene(texto, "emitid", "llegaron", "recibimos", "entraron") ? "fechaEmision" : "fechaComprometida", filtros);
            String cliente = nombreMencionado(texto, nombres(SQL_CLIENTES, 200));
            if (cliente != null) filtros.add(new QbeFiltro("cliente", "CONTIENE", cliente, null));
            ordenCampo = "fechaComprometida";
            explicacion.append("Consulta sobre demanda comercial y cartera de pedidos de clientes.");

        } else if (contiene(texto, "mps", "plan maestro", "pronostico", "atp", "vamos a producir", "plan de produccion",
                "disponible para prometer")) {
            entidad = "PLAN_MPS";
            columnas = List.of("codigoArticulo", "descripcionArticulo", "anio", "semanaPeriodo", "cantidadMpsFinal", "disponibleParaPrometer");
            extraerNumero(cifras, "semana\\s*(\\d+)", "semanaPeriodo", "IGUAL", filtros);
            extraerNumero(cifras, "(?:ano|anio)\\s*(\\d{4})", "anio", "IGUAL", filtros);
            agregarSemanas(texto, filtros);
            if (contiene(texto, "vamos a producir", "programa")) filtros.add(new QbeFiltro("cantidadMpsFinal", "MAYOR_QUE", "0", null));
            explicacion.append("Consulta sobre plan maestro de producción (MPS) y cálculo ATP.");

        } else if (delMrp || (contiene(texto, "orden", "compra", "comprar", "produccion", "sugerida", "fabricar", "producir")
                && !contiene(texto, "articulo", "material", "insumo"))) {
            entidad = "ORDENES_MRP";
            columnas = List.of("codigoOrden", "codigoArticulo", "descripcionArticulo", "tipoOrden", "cantidadSugerida", "fechaRequerida", "estadoOrden");
            if (pedirACompras || contiene(texto, "compra", "comprar")) filtros.add(new QbeFiltro("tipoOrden", "IGUAL", "COMPRA", null));
            if (contiene(texto, "produccion", "fabricacion", "fabricar", "producir")) filtros.add(new QbeFiltro("tipoOrden", "IGUAL", "PRODUCCION", null));
            if (contiene(texto, "falta", "tengo que", "hay que")) filtros.add(new QbeFiltro("estadoOrden", "DIFERENTE", "CANCELADA", null));
            agregarPeriodo(cifras, "fechaLiberacion", filtros);
            if (contiene(texto, "planificada")) filtros.add(new QbeFiltro("estadoOrden", "IGUAL", "PLANIFICADA", null));
            if (contiene(texto, "liberada")) filtros.add(new QbeFiltro("estadoOrden", "IGUAL", "LIBERADA", null));
            extraerNumero(cifras, "(?:mayor a|>|mas de|superior a)\\s*(\\d+)", "cantidadSugerida", "MAYOR_QUE", filtros);
            String articulo = articuloMencionado(texto, "comprar", "fabricar", "producir", "pedir(?:le)?");
            if (articulo != null && existeArticuloParecido(articulo)) {
                filtros.add(new QbeFiltro("descripcionArticulo", "CONTIENE", articulo, null));
            }
            explicacion.append("Consulta sobre órdenes de compra y producción de la corrida vigente del MRP.");

        } else {
            entidad = "ARTICULOS";
            columnas = List.of("codigo", "descripcion", "tipo", "origen", "clasificacionAbc", "leadTime", "activo");
            agregarClaseAbc(texto, filtros);
            if (filtros.isEmpty() && contiene(texto, "mas importante", "mayor valor", "estrategico", "prioritario")) {
                filtros.add(new QbeFiltro("clasificacionAbc", "IGUAL", "A", null));
            }
            if (contiene(texto, "fabricado", "producido", "se fabrica", "hacemos")) filtros.add(new QbeFiltro("origen", "IGUAL", "FABRICADO", null));
            if (contiene(texto, "comprado", "se compra", "compramos afuera")) filtros.add(new QbeFiltro("origen", "IGUAL", "COMPRADO", null));
            if (contiene(texto, "materia prima", "materias primas")) filtros.add(new QbeFiltro("tipo", "IGUAL", "MATERIA_PRIMA", null));
            if (contiene(texto, "producto terminado", "productos terminados")) filtros.add(new QbeFiltro("tipo", "IGUAL", "PRODUCTO_TERMINADO", null));
            if (contiene(texto, "subensamble")) filtros.add(new QbeFiltro("tipo", "IGUAL", "SUBENSAMBLE", null));
            if (contiene(texto, "componente")) filtros.add(new QbeFiltro("tipo", "IGUAL", "COMPONENTE", null));
            if (contiene(texto, "inactiv", "dados de baja", "desactivad")) filtros.add(new QbeFiltro("activo", "IGUAL", "false", null));
            extraerNumero(cifras, "(?:lead time|tiempo de entrega|tiempo|demora|tardan?)\\s*(?:mayor a|>|mas de|superior a)\\s*(\\d+)", "leadTime", "MAYOR_QUE", filtros);
            extraerNumero(cifras, "(?:lead time|tiempo de entrega|tiempo|demora|tardan?)\\s*(?:menor a|<|menos de|inferior a)\\s*(\\d+)", "leadTime", "MENOR_QUE", filtros);
            if (contiene(texto, "mas tarda", "tardan mas", "demoran mas", "mas demora")) {
                ordenCampo = "leadTime";
                ordenDireccion = "DESC";
            }
            // Sin ninguna pista del catálogo la frase no se relacionó con nada: no se inventa una consulta.
            entendido = !filtros.isEmpty()
                    || contiene(texto, "articulo", "producto", "material", "catalogo", "insumo", "sku", "codigo", "item");
            explicacion.append("Consulta sobre catálogo maestro de artículos, materiales y productos.");
        }

        QbeEntidadMetadato metadato = metadato(entidad);
        ReportDtos.QbeAgrupacion agrupacion = agrupacionPedida(texto, metadato);
        explicacion.append(resumenCriterios(filtros.size()));
        if (agrupacion != null) {
            explicacion.append(" ").append(describirAgrupacion(metadato, agrupacion)).append('.');
        }
        QbeConsultaRequest consulta = new QbeConsultaRequest(entidad, filtros, columnas,
                ordenCampo != null ? ordenCampo : columnas.get(0), ordenDireccion, 0, limite != null ? limite : 25, agrupacion);
        return new QbeInterpretacionResponse(consulta, explicacion.toString(), entidad, sugerencias(), "LOCAL", entendido);
    }

    /** Palabras de la frase que dicen cómo agrupar: "por almacén" → nombreAlmacen. */
    private static final List<Map.Entry<String, List<String>>> AGRUPAR_POR = List.of(
            Map.entry("por (?:almacen|bodega|deposito)", List.of("nombreAlmacen")),
            Map.entry("por cliente", List.of("cliente")),
            Map.entry("por proveedor", List.of("proveedor")),
            Map.entry("por estado", List.of("estado", "estadoOrden")),
            Map.entry("por tipo", List.of("tipo", "tipoArticulo", "tipoOrden", "tipoExcepcion")),
            Map.entry("por (?:clase|categoria)", List.of("clasificacionAbc")),
            Map.entry("por origen", List.of("origen")),
            Map.entry("por (?:producto|articulo|material|item)", List.of("descripcionArticulo", "producto", "descripcion")),
            Map.entry("por componente", List.of("componente")),
            Map.entry("por semana", List.of("semanaPeriodo")),
            Map.entry("por lote", List.of("lote")),
            Map.entry("por motivo", List.of("motivo")));

    /**
     * "Stock por almacén" suma la cantidad de cada almacén; "cuántos pedidos por cliente" los cuenta. Solo campos de
     * la entidad: lo que no aplica se ignora y quedan las filas.
     */
    static ReportDtos.QbeAgrupacion agrupacionPedida(String texto, QbeEntidadMetadato entidad) {
        for (Map.Entry<String, List<String>> regla : AGRUPAR_POR) {
            if (!java.util.regex.Pattern.compile("\\b" + regla.getKey() + "\\b").matcher(texto).find()) {
                continue;
            }
            for (String campo : regla.getValue()) {
                if (entidad.campos().stream().anyMatch(c -> c.campo().equals(campo))) {
                    String metrica = METRICAS.get(entidad.entidad());
                    boolean contar = metrica == null || contiene(texto, "cuantos", "cuantas", "numero de", "cantidad de pedidos",
                            "cantidad de ordenes", "conteo", "cuenta");
                    boolean promedio = !contar && contiene(texto, "promedio", "en promedio", "media");
                    return new ReportDtos.QbeAgrupacion(campo, contar ? "CONTEO" : promedio ? "PROMEDIO" : "SUMA",
                            contar ? null : metrica);
                }
            }
        }
        return null;
    }

    static String describirAgrupacion(QbeEntidadMetadato entidad, ReportDtos.QbeAgrupacion agrupacion) {
        String porCampo = "Agrupado por " + nombreNatural(etiquetaCampo(entidad, agrupacion.campo()));
        return switch (agrupacion.tipo()) {
            case "SUMA" -> porCampo + ", con la suma de " + nombreNatural(etiquetaCampo(entidad, agrupacion.metrica()));
            case "PROMEDIO" -> porCampo + ", con el promedio de " + nombreNatural(etiquetaCampo(entidad, agrupacion.metrica()));
            default -> porCampo + ", contando los registros";
        };
    }

    /** Hay un artículo con esa palabra en la descripción: "silla" sí, "cocina" no. */
    private boolean existeArticuloParecido(String palabra) {
        Query consulta = entityManager.createNativeQuery(SQL_ARTICULO_PARECIDO);
        consulta.setParameter("tenantId", TenantContext.requireTenantId());
        consulta.setParameter("texto", "%" + normalizar(palabra) + "%");
        Object total = consulta.getSingleResult();
        return total instanceof Number n && n.longValue() > 0;
    }

    /** El nombre real (un cliente, un proveedor) que aparece en la frase, completo o por una palabra distintiva. */
    private static String nombreMencionado(String texto, List<String> nombres) {
        for (String nombre : nombres) {
            if (!nombre.isBlank() && texto.contains(normalizar(nombre))) {
                return nombre;
            }
        }
        // "Ferretería" o "Tajibos": basta una palabra larga del nombre que no sea genérica.
        java.util.Set<String> genericas = java.util.Set.of("industrial", "comercial", "importadora", "distribuidora",
                "hotel", "santa", "cruz", "bolivia", "oriente", "del", "los", "las");
        for (String nombre : nombres) {
            for (String palabra : normalizar(nombre).replaceAll("[^a-z0-9 ]", " ").split("\\s+")) {
                if (palabra.length() >= 6 && !genericas.contains(palabra)
                        && java.util.regex.Pattern.compile("\\b" + palabra + "\\b").matcher(texto).find()) {
                    return nombre;
                }
            }
        }
        return null;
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

    private static final List<String> MESES = List.of("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
            "agosto", "septiembre", "octubre", "noviembre", "diciembre");
    private static final String MES = "(enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|octubre|noviembre|diciembre)";

    private static int numeroDeMes(String nombre) {
        return "setiembre".equals(nombre) ? 9 : MESES.indexOf(nombre) + 1;
    }

    /**
     * El período que dice la frase sobre {@code campo}: relativo ("hoy", "ayer", "esta semana", "los últimos 30 días",
     * "el próximo mes", "este año") o con fechas ("del 1 al 15 de noviembre", "desde el 3 de octubre", "en marzo de
     * 2026", "15/11/2026"). Devuelve si encontró uno.
     */
    static boolean agregarPeriodo(String texto, String campo, List<QbeFiltro> filtros) {
        LocalDate[] rango = periodo(texto, LocalDate.now());
        if (rango == null) {
            return false;
        }
        if (rango[0] == null) {
            filtros.add(new QbeFiltro(campo, "MENOR_QUE", rango[1].toString(), null));
        } else if (rango[1] == null) {
            filtros.add(new QbeFiltro(campo, "MAYOR_QUE", rango[0].minusDays(1).toString(), null));
        } else {
            filtros.add(new QbeFiltro(campo, "ENTRE", rango[0].toString(), rango[1].toString()));
        }
        return true;
    }

    /** [desde, hasta]; un extremo nulo es "antes de" o "desde". Nulo si la frase no nombra un período. */
    static LocalDate[] periodo(String texto, LocalDate hoy) {
        LocalDate lunes = hoy.with(java.time.DayOfWeek.MONDAY);
        java.util.regex.Matcher m;
        // Fechas escritas: 15/11/2026 o 15/11.
        m = java.util.regex.Pattern.compile("\\b(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}))?\\b").matcher(texto);
        if (m.find()) {
            LocalDate dia = fecha(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                    m.group(3) != null ? Integer.parseInt(m.group(3)) : hoy.getYear());
            if (dia != null) {
                return new LocalDate[] {dia, dia};
            }
        }
        // "del 1 al 15 de noviembre", "entre el 3 y el 10 de octubre de 2026".
        m = java.util.regex.Pattern.compile("(?:del|entre el|desde el)\\s+(\\d{1,2})\\s+(?:al|y el|hasta el)\\s+(\\d{1,2})\\s+de\\s+"
                + MES + "(?:\\s+(?:de|del)\\s+(\\d{4}))?").matcher(texto);
        if (m.find()) {
            int anio = m.group(4) != null ? Integer.parseInt(m.group(4)) : hoy.getYear();
            int mes = numeroDeMes(m.group(3));
            LocalDate desde = fecha(Integer.parseInt(m.group(1)), mes, anio);
            LocalDate hasta = fecha(Integer.parseInt(m.group(2)), mes, anio);
            if (desde != null && hasta != null) {
                return new LocalDate[] {desde, hasta};
            }
        }
        // "desde el 3 de octubre", "a partir del 1 de noviembre", "antes del 20 de noviembre", "el 5 de diciembre".
        m = java.util.regex.Pattern.compile("(desde el|a partir del|despues del|antes del|hasta el|el)\\s+(\\d{1,2})\\s+de\\s+"
                + MES + "(?:\\s+(?:de|del)\\s+(\\d{4}))?").matcher(texto);
        if (m.find()) {
            LocalDate dia = fecha(Integer.parseInt(m.group(2)), numeroDeMes(m.group(3)),
                    m.group(4) != null ? Integer.parseInt(m.group(4)) : hoy.getYear());
            if (dia != null) {
                return switch (m.group(1)) {
                    case "desde el", "a partir del", "despues del" -> new LocalDate[] {dia, null};
                    case "antes del" -> new LocalDate[] {null, dia};
                    case "hasta el" -> new LocalDate[] {null, dia.plusDays(1)};
                    default -> new LocalDate[] {dia, dia};
                };
            }
        }
        // "los últimos 30 días", "las últimas 2 semanas", "los próximos 3 meses".
        m = java.util.regex.Pattern.compile("(ultim|proxim)[oa]s\\s+(\\d{1,3})\\s+(dias|semanas|meses)").matcher(texto);
        if (m.find()) {
            int n = Integer.parseInt(m.group(2));
            LocalDate otro = switch (m.group(3)) {
                case "semanas" -> m.group(1).equals("ultim") ? hoy.minusWeeks(n) : hoy.plusWeeks(n);
                case "meses" -> m.group(1).equals("ultim") ? hoy.minusMonths(n) : hoy.plusMonths(n);
                default -> m.group(1).equals("ultim") ? hoy.minusDays(n) : hoy.plusDays(n);
            };
            return m.group(1).equals("ultim") ? new LocalDate[] {otro, hoy} : new LocalDate[] {hoy, otro};
        }
        if (contiene(texto, "esta semana")) {
            return new LocalDate[] {lunes, lunes.plusDays(6)};
        }
        if (contiene(texto, "proxima semana", "semana que viene", "siguiente semana")) {
            return new LocalDate[] {lunes.plusWeeks(1), lunes.plusDays(13)};
        }
        if (contiene(texto, "semana pasada", "ultima semana")) {
            return new LocalDate[] {lunes.minusWeeks(1), lunes.minusDays(1)};
        }
        if (contiene(texto, "este mes", "mes actual", "en lo que va del mes")) {
            return new LocalDate[] {hoy.withDayOfMonth(1), hoy.withDayOfMonth(hoy.lengthOfMonth())};
        }
        if (contiene(texto, "proximo mes", "mes que viene", "siguiente mes")) {
            LocalDate primero = hoy.plusMonths(1).withDayOfMonth(1);
            return new LocalDate[] {primero, primero.withDayOfMonth(primero.lengthOfMonth())};
        }
        if (contiene(texto, "mes pasado", "ultimo mes")) {
            return new LocalDate[] {hoy.minusMonths(1).withDayOfMonth(1), hoy.withDayOfMonth(1).minusDays(1)};
        }
        if (contiene(texto, "este ano", "ano actual", "en lo que va del ano")) {
            return new LocalDate[] {hoy.withDayOfYear(1), hoy.withDayOfYear(hoy.lengthOfYear())};
        }
        if (contiene(texto, "ano pasado")) {
            LocalDate primero = hoy.minusYears(1).withDayOfYear(1);
            return new LocalDate[] {primero, primero.withDayOfYear(primero.lengthOfYear())};
        }
        if (contiene(texto, "pasado manana")) {
            return new LocalDate[] {hoy.plusDays(2), hoy.plusDays(2)};
        }
        if (java.util.regex.Pattern.compile("\\bmanana\\b").matcher(texto).find() && !contiene(texto, "en la manana", "de la manana")) {
            return new LocalDate[] {hoy.plusDays(1), hoy.plusDays(1)};
        }
        if (contiene(texto, "anteayer", "antes de ayer")) {
            return new LocalDate[] {hoy.minusDays(2), hoy.minusDays(2)};
        }
        if (contiene(texto, "ayer")) {
            return new LocalDate[] {hoy.minusDays(1), hoy.minusDays(1)};
        }
        if (java.util.regex.Pattern.compile("\\bhoy\\b").matcher(texto).find()) {
            return new LocalDate[] {hoy, hoy};
        }
        // "en marzo", "octubre de 2025".
        m = java.util.regex.Pattern.compile("\\b" + MES + "\\b(?:\\s+(?:de|del)?\\s*(\\d{4}))?").matcher(texto);
        if (m.find()) {
            int anio = m.group(2) != null ? Integer.parseInt(m.group(2)) : hoy.getYear();
            LocalDate primero = LocalDate.of(anio, numeroDeMes(m.group(1)), 1);
            return new LocalDate[] {primero, primero.withDayOfMonth(primero.lengthOfMonth())};
        }
        return null;
    }

    private static LocalDate fecha(int dia, int mes, int anio) {
        try {
            return LocalDate.of(anio, mes, dia);
        } catch (java.time.DateTimeException e) {
            return null;
        }
    }

    /** "los 5 artículos", "top 10", "los diez primeros": cuántas filas pide la frase. */
    private static Integer limitePedido(String texto) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\\b(?:los|las|top|primeros|primeras)\\s+(\\d{1,2})\\b(?!\\s*(?:dias|semanas|meses|de\\s+" + MES + "))")
                .matcher(texto);
        return m.find() ? Integer.valueOf(m.group(1)) : null;
    }

    private static final Map<String, String> NUMEROS = Map.ofEntries(
            Map.entry("dos", "2"), Map.entry("tres", "3"), Map.entry("cuatro", "4"), Map.entry("cinco", "5"),
            Map.entry("seis", "6"), Map.entry("siete", "7"), Map.entry("ocho", "8"), Map.entry("nueve", "9"),
            Map.entry("diez", "10"), Map.entry("quince", "15"), Map.entry("veinte", "20"), Map.entry("treinta", "30"),
            Map.entry("cuarenta", "40"), Map.entry("cincuenta", "50"), Map.entry("sesenta", "60"), Map.entry("noventa", "90"),
            Map.entry("cien", "100"), Map.entry("ciento", "100"), Map.entry("doscientos", "200"), Map.entry("trescientos", "300"),
            Map.entry("quinientos", "500"), Map.entry("mil", "1000"));

    /** Al dictar se dice "más de cien" o "los cinco": las cantidades frecuentes pasan a cifras. */
    static String conNumeros(String texto) {
        StringBuilder salida = new StringBuilder();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b[a-z]+\\b").matcher(texto);
        while (m.find()) {
            m.appendReplacement(salida, NUMEROS.getOrDefault(m.group(), m.group()));
        }
        m.appendTail(salida);
        return salida.toString().replaceAll("\\b(\\d+) 1000\\b", "$1000");
    }

    /** La palabra que sigue a "cuánto hay de", "proveedor de"...: pino, barniz, mesa de comedor. */
    private static String articuloMencionado(String texto, String... antes) {
        for (String expresion : antes) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile(expresion + "\\s+(?:el |la |los |las |un |una |de |del )?([a-z0-9 ]{3,40}?)(?:\\s+(?:en|para|del|con|por|que|tenemos|tengo|hay|nos|me|quedan|queda|compramos|pedimos|falta|faltan|llego|llegaron|esta|estan|este|esta semana|este mes|hoy|ayer|desde|hasta|entre|antes|a partir)\\b|[?.!,]|$)")
                    .matcher(texto);
            if (m.find()) {
                String palabra = m.group(1).replaceAll("(?<=[a-z]{3})(es|s)$", "").trim();
                if (!palabra.isBlank() && !palabra.matches("\\d+")) {
                    return palabra;
                }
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
                .compile("(?:almacen|deposito|bodega)(?:es)?\\s+(?:de\\s+la\\s+|de\\s+|del\\s+)?(?!(?:con|que|por|y|en|este|esta|estos|estas|hoy|ayer|mes|semana|para|al|los|las|ano)\\b)([a-z0-9]{3,})")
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
