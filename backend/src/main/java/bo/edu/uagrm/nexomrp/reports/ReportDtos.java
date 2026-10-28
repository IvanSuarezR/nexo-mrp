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
}
