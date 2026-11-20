package bo.edu.uagrm.nexomrp.mrp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class MrpDtos {

    private MrpDtos() {
    }

    public record CambiarEstadoOrdenRequest(@jakarta.validation.constraints.NotNull EstadoOrdenMrp estado) {
    }

    public record EjecutarMrpRequest(
            String codigo,
            String tipo,
            String observaciones
    ) {
    }

    public record MrpCorridaResponse(
            Long id,
            Long empresaId,
            String codigo,
            Instant fechaEjecucion,
            String tipo,
            String estado,
            String observaciones,
            int totalArticulosProcesados,
            int totalOrdenesGeneradas
    ) {
        public static MrpCorridaResponse from(MrpCorrida c, int totalArticulos, int totalOrdenes) {
            return new MrpCorridaResponse(
                    c.getId(),
                    c.getEmpresaId(),
                    c.getCodigo(),
                    c.getFechaEjecucion(),
                    c.getTipo().name(),
                    c.getEstado().name(),
                    c.getObservaciones(),
                    totalArticulos,
                    totalOrdenes
            );
        }
    }

    public record MrpMatrizFilaResponse(
            Long id,
            Long corridaId,
            Long articuloId,
            String articuloCodigo,
            String articuloDescripcion,
            String unidadMedida,
            Integer periodoSemana,
            Integer anio,
            BigDecimal necesidadesBrutas,
            BigDecimal recepcionesProgramadas,
            BigDecimal inventarioProyectado,
            BigDecimal necesidadesNetas,
            BigDecimal recepcionOrdenesPlanificadas,
            BigDecimal liberacionOrdenes
    ) {
        public static MrpMatrizFilaResponse from(MrpMatrizPeriodo m) {
            return new MrpMatrizFilaResponse(
                    m.getId(),
                    m.getCorrida().getId(),
                    m.getArticulo().getId(),
                    m.getArticulo().getCodigo(),
                    m.getArticulo().getDescripcion(),
                    m.getArticulo().getUnidadMedida() != null ? m.getArticulo().getUnidadMedida().getSimbolo() : "",
                    m.getPeriodoSemana(),
                    m.getAnio(),
                    m.getNecesidadesBrutas(),
                    m.getRecepcionesProgramadas(),
                    m.getInventarioProyectado(),
                    m.getNecesidadesNetas(),
                    m.getRecepcionOrdenesPlanificadas(),
                    m.getLiberacionOrdenes()
            );
        }
    }

    public record OrdenPlanificadaResponse(
            Long id,
            Long corridaId,
            Long articuloId,
            String articuloCodigo,
            String articuloDescripcion,
            String tipoOrden,
            BigDecimal cantidad,
            LocalDate fechaRequerida,
            LocalDate fechaLiberacion,
            Integer semanaPeriodo,
            String estado
    ) {
        public static OrdenPlanificadaResponse from(OrdenPlanificadaMrp o) {
            return new OrdenPlanificadaResponse(
                    o.getId(),
                    o.getCorrida().getId(),
                    o.getArticulo().getId(),
                    o.getArticulo().getCodigo(),
                    o.getArticulo().getDescripcion(),
                    o.getTipoOrden().name(),
                    o.getCantidad(),
                    o.getFechaRequerida(),
                    o.getFechaLiberacion(),
                    o.getSemanaPeriodo(),
                    o.getEstado().name()
            );
        }
    }

    public record MensajeExcepcionResponse(
            Long id,
            Long corridaId,
            Long articuloId,
            String articuloCodigo,
            String tipoExcepcion,
            String descripcion,
            Instant fechaGeneracion,
            boolean resuelto
    ) {
        public static MensajeExcepcionResponse from(MensajeExcepcionMrp e) {
            return new MensajeExcepcionResponse(
                    e.getId(),
                    e.getCorrida() != null ? e.getCorrida().getId() : null,
                    e.getArticulo().getId(),
                    e.getArticulo().getCodigo(),
                    e.getTipoExcepcion(),
                    e.getDescripcion(),
                    e.getFechaGeneracion(),
                    e.isResuelto()
            );
        }
    }

    /** Fila de rastreo de origen (pegging, HU-23). */
    public record PeggingFilaResponse(
            Long id,
            Long ordenPlanificadaId,
            Long corridaId,
            Long articuloId,
            String articuloCodigo,
            String articuloDescripcion,
            Long articuloPadreId,
            String articuloPadreCodigo,
            Long pedidoOrigenId,
            String pedidoOrigen,
            BigDecimal cantidadAsignada,
            Integer semanaPeriodo
    ) {
        public static PeggingFilaResponse from(MrpPegging p, String pedidoOrigen) {
            OrdenPlanificadaMrp orden = p.getOrdenPlanificada();
            return new PeggingFilaResponse(
                    p.getId(),
                    orden.getId(),
                    orden.getCorrida() != null ? orden.getCorrida().getId() : null,
                    orden.getArticulo().getId(),
                    orden.getArticulo().getCodigo(),
                    orden.getArticulo().getDescripcion(),
                    p.getArticuloPadre() != null ? p.getArticuloPadre().getId() : null,
                    p.getArticuloPadre() != null ? p.getArticuloPadre().getCodigo() : null,
                    p.getPedidoOrigenId(),
                    pedidoOrigen,
                    p.getCantidadAsignada(),
                    orden.getSemanaPeriodo()
            );
        }
    }

    /** HU-24: resumen de una corrida para compararla. Costos a precio de proveedor o costo de la BOM. */
    public record ResumenCorrida(Long id, String codigo, String tipo, java.time.Instant fechaEjecucion, int ordenes,
            long ordenesCompra, long ordenesProduccion, BigDecimal cantidadTotal, int alertas, long liberacionesVencidas,
            BigDecimal costoCompras, BigDecimal costoTotal) {
    }

    public record DiferenciaArticulo(Long articuloId, String codigo, String descripcion, String tipoOrden,
            BigDecimal cantidadSimulacion, BigDecimal cantidadOficial, BigDecimal diferencia, BigDecimal diferenciaCosto) {
    }

    public record ComparacionResponse(ResumenCorrida corrida, ResumenCorrida contra,
            java.util.List<DiferenciaArticulo> diferencias) {
    }
}
