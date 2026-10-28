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
            Integer tamano
    ) {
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
            List<String> sugerencias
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
}

