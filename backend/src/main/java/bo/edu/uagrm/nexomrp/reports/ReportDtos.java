package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ReportDtos {

    private ReportDtos() {
    }

    public record InventarioProyectadoReportResponse(
            Long corridaId,
            String codigoCorrida,
            Instant fechaEjecucion,
            int totalArticulos,
            Integer paginaActual,
            Integer totalPaginas,
            List<ArticuloInventarioItem> items
    ) {
    }

    public record ArticuloInventarioItem(
            Long articuloId,
            String codigo,
            String descripcion,
            String unidad,
            String clasificacionAbc,
            String origen,
            BigDecimal stockActual,
            BigDecimal stockSeguridad,
            List<PeriodoInventarioItem> periodos
    ) {
    }

    public record PeriodoInventarioItem(
            int semana,
            int anio,
            LocalDate fechaInicio,
            BigDecimal inventarioProyectado,
            String alerta
    ) {
    }

    public record FaltanteCriticoItem(
            Long articuloId,
            String codigo,
            String descripcion,
            String unidad,
            String clasificacionAbc,
            BigDecimal stockActual,
            BigDecimal stockSeguridad,
            int semanaPrimerQuiebre,
            LocalDate fechaEstimada,
            BigDecimal cantidadFaltante,
            String tipoAccionRecomendada
    ) {
    }

    // =========================================================================
    // DTOs para Nivel 2: Consultas Dinámicas QBE (Query By Example)
    // =========================================================================

    public record QbeCampoMetadato(
            String campo,
            String etiqueta,
            String tipo, // TEXTO, NUMERO, FECHA, BOOLEANO, OPCION
            List<String> opciones
    ) {
    }

    public record QbeEntidadMetadato(
            String entidad,
            String etiqueta,
            String descripcion,
            List<QbeCampoMetadato> campos
    ) {
    }

    public record QbeFiltro(
            String campo,
            String operador, // IGUAL, DIFERENTE, CONTIENE, MAYOR_QUE, MENOR_QUE, ENTRE
            String valor,
            String valorHasta
    ) {
    }

    public record QbeConsultaRequest(
            String entidad,
            List<QbeFiltro> filtros,
            List<String> columnas,
            String ordenCampo,
            String ordenDireccion,
            Integer pagina,
            Integer tamano,
            /** "Stock por almacén", "pedidos por cliente": cómo resumir las filas; null si se piden las filas. */
            QbeAgrupacion agrupacion
    ) {
        public QbeConsultaRequest(String entidad, List<QbeFiltro> filtros, List<String> columnas, String ordenCampo,
                String ordenDireccion, Integer pagina, Integer tamano) {
            this(entidad, filtros, columnas, ordenCampo, ordenDireccion, pagina, tamano, null);
        }
    }

    /**
     * Resumen de una consulta por un campo: {@code CONTEO} de filas, o {@code SUMA} o {@code PROMEDIO} de
     * {@code metrica} (un campo numérico). La web lo dibuja como gráfico; el asistente lo dice en palabras.
     */
    public record QbeAgrupacion(String campo, String tipo, String metrica) {
    }

    public record QbeResultadoResponse(
            String entidad,
            long totalRegistros,
            int pagina,
            int totalPaginas,
            List<String> columnas,
            List<java.util.Map<String, Object>> filas
    ) {
    }

    public record QbeInterpretacionRequest(
            String prompt
    ) {
    }

    public record QbeInterpretacionResponse(
            QbeConsultaRequest consulta,
            String explicacion,
            String entidadDetectada,
            List<String> sugerencias,
            /** IA (la tradujo un modelo de lenguaje) o LOCAL (el intérprete por palabras clave). */
            String motor,
            /** false si la frase no se pudo relacionar con ninguna entidad: no se consulta nada. */
            boolean entendido
    ) {
    }

    // =========================================================================
    // DTOs para Nivel 3: Tablero Analítico y Business Intelligence (BI)
    // =========================================================================

    public record BiKpiItem(
            String clave,
            String etiqueta,
            BigDecimal valor,
            String unidad,
            String tendencia, // POSITIVA, NEUTRA, ATENCION
            String estado // EXCELENTE, NORMAL, ALERTA
    ) {
    }

    public record BiSerieDato(
            String etiqueta,
            BigDecimal valor,
            String color,
            String detalle
    ) {
    }

    public record BiArticuloDemandaItem(
            Long articuloId,
            String codigo,
            String descripcion,
            String claseAbc,
            BigDecimal cantidadDemanda,
            BigDecimal valorEstimado
    ) {
    }

    public record BiDashboardResponse(
            List<BiKpiItem> kpis,
            List<BiSerieDato> inventarioPorClaseAbc,
            List<BiSerieDato> stockPorAlmacen,
            List<BiSerieDato> demandaVsMpsPorPeriodo,
            List<FaltanteCriticoItem> topFaltantesCriticos,
            List<BiArticuloDemandaItem> topArticulosDemanda
    ) {
    }

    // =========================================================================
    // DTOs para Nivel 4: Asistente de Reportes por Voz & IA
    // =========================================================================

    public record AsistenteIaConsultaRequest(
            String pregunta
    ) {
    }

    public record AsistenteIaConsultaResponse(
            boolean habilitadoPorPlan,
            String intencion,
            String preguntaOriginal,
            String mensajeTexto,
            String mensajeVoz,
            String tipoVisualizacion, // TABLA, KPI, LISTA, TEXTO
            java.util.Map<String, Object> metadata,
            List<java.util.Map<String, Object>> datos
    ) {
    }

    // =========================================================================
    // DTOs para SpE-25: Catálogo de Reportes Generales con Filtros y Paginación
    // =========================================================================

    public record FiltroDefinicion(
            String clave,
            String etiqueta,
            String tipo, // TEXTO, OPCION, NUMERO, FECHA, BOOLEANO, CORRIDA, ALMACEN, ARTICULO
            List<String> opciones,
            boolean requerido
    ) {
    }

    public record CatalogoReporteItem(
            String codigo,
            String nombre,
            String categoria,
            String descripcion,
            List<FiltroDefinicion> filtros,
            List<String> formatosExportacion
    ) {
    }

    public record ReportePaginadoResponse<T>(
            String codigoReporte,
            String titulo,
            long totalRegistros,
            int paginaActual,
            int totalPaginas,
            int tamanioPagina,
            List<T> datos
    ) {
    }

    public record KardexMovimientoItem(
            Long idMovimiento,
            String fecha,
            String tipoMovimiento,
            String codigoArticulo,
            String nombreArticulo,
            String nombreAlmacen,
            BigDecimal cantidad,
            String motivo,
            String usuarioNombre
    ) {
    }

    public record ArticuloAbcReporteItem(
            Long idArticulo,
            String codigo,
            String descripcion,
            String unidad,
            String tipo,
            String origen,
            String clasificacionAbc,
            BigDecimal costoUnitario,
            BigDecimal stockSeguridad,
            BigDecimal loteMinimo,
            BigDecimal stockActual,
            BigDecimal valorTotalEstimado
    ) {
    }

    public record MpsCumplimientoItem(
            Long idMps,
            Integer semana,
            Integer anio,
            String codigoArticulo,
            String nombreArticulo,
            BigDecimal pronostico,
            BigDecimal pedidosFirmes,
            BigDecimal mpsFinal,
            BigDecimal disponibleParaPrometer
    ) {
    }

    public record PedidoClienteReporteItem(
            Long idPedido,
            String codigoPedido,
            String cliente,
            String fechaEmision,
            String fechaComprometida,
            String estado,
            int totalLineas,
            BigDecimal cantidadTotal
    ) {
    }

    // =========================================================================
    // DTOs para SpE-26: Guardar y Reutilizar Consultas Dinámicas QBE
    // =========================================================================

    public record GuardarConsultaQbeRequest(
            String nombre,
            String descripcion,
            String entidad,
            String configuracionJson
    ) {
    }

    public record ConsultaQbeGuardadaItem(
            Long id,
            String nombre,
            String descripcion,
            String entidad,
            String configuracionJson,
            String usuarioEmail,
            Instant fechaCreacion
    ) {
    }

    // =========================================================================
    // DTOs para Gráficas Analíticas y Soporte a la Toma de Decisiones
    // =========================================================================

    public record ItemEvolucionSemanal(
            int semana,
            int anio,
            String fechaInicio,
            BigDecimal inventarioProyectado,
            BigDecimal stockSeguridad,
            BigDecimal necesidadesBrutas,
            BigDecimal recepciones,
            int totalQuiebres
    ) {
    }

    public record AnaliticaInventarioEvolucionDto(
            Long corridaId,
            String codigoCorrida,
            String articuloCodigo,
            String articuloDescripcion,
            List<ItemEvolucionSemanal> periodos
    ) {
    }

    public record CategoriaAbcResumen(
            String clase,
            long totalArticulos,
            BigDecimal valorTotal,
            BigDecimal porcentajeCapital
    ) {
    }

    public record TopArticuloCapital(
            String codigo,
            String descripcion,
            String clase,
            BigDecimal existencia,
            BigDecimal costoUnitario,
            BigDecimal valorTotal,
            BigDecimal porcentajeAcumulado
    ) {
    }

    public record AnaliticaParetoAbcDto(
            BigDecimal capitalTotalInventario,
            String moneda,
            long articulosSinCosto,
            long totalArticulos,
            List<CategoriaAbcResumen> categorias,
            List<TopArticuloCapital> topArticulos
    ) {
    }

    public record SemanaMpsResumen(
            int semana,
            int anio,
            BigDecimal pronosticoTotal,
            BigDecimal pedidosFirmesTotal,
            BigDecimal mpsFinalTotal,
            BigDecimal atpTotal,
            boolean sobrecarga
    ) {
    }

    public record AnaliticaMpsCumplimientoDto(
            int anio,
            BigDecimal totalDemandaPronosticada,
            BigDecimal totalPedidosFirmes,
            BigDecimal totalMpsProgramado,
            List<SemanaMpsResumen> semanas
    ) {
    }

    public record PeriodoFlujoKardex(
            String periodo,
            BigDecimal entradas,
            BigDecimal salidas,
            BigDecimal balanceNeto,
            BigDecimal ajustesMermas
    ) {
    }

    public record AnaliticaKardexFlujoDto(
            BigDecimal totalEntradas,
            BigDecimal totalSalidas,
            BigDecimal saldoNetoFlujo,
            List<PeriodoFlujoKardex> seriesFlujo
    ) {
    }

    public record EstadoPedidoResumen(
            String estado,
            long cantidadPedidos,
            BigDecimal totalUnidades
    ) {
    }

    public record AnaliticaCarteraPedidosDto(
            long totalPedidos,
            long pedidosATiempo,
            long pedidosEnRiesgo,
            long pedidosAtrasados,
            long pedidosCompletados,
            BigDecimal tasaCumplimiento,
            BigDecimal unidadesTotalesComprometidas,
            List<EstadoPedidoResumen> distribucionPorEstado
    ) {
    }
}



