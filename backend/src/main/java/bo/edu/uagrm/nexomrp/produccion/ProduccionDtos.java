package bo.edu.uagrm.nexomrp.produccion;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ProduccionDtos {

    /** Cómo se lee una orden sin almacén de componentes fijo. */
    public static final String CUALQUIER_ALMACEN = "Cualquier almacén con stock";

    private ProduccionDtos() {
    }

    public record OrdenProduccionResponse(
            Long id, String codigo, Long articuloId, String articuloCodigo, String articuloDescripcion,
            String unidad, BigDecimal cantidadPlanificada, BigDecimal cantidadProducida, BigDecimal cantidadPendiente,
            EstadoOrdenProduccion estado, LocalDate fechaInicio, LocalDate fechaEntrega,
            Long almacenComponentesId, String almacenComponentes, Long almacenDestinoId, String almacenDestino,
            Long ordenPlanificadaId, String observaciones, String motivoAnulacion,
            String creadoPor, String liberadoPor, Instant fechaLiberacion, String cerradoPor, Instant fechaCierre,
            Instant creadoEn, boolean atrasada) {

        static OrdenProduccionResponse from(OrdenProduccion o, LocalDate hoy) {
            boolean abierta = o.getEstado() != EstadoOrdenProduccion.CERRADA
                    && o.getEstado() != EstadoOrdenProduccion.ANULADA;
            return new OrdenProduccionResponse(o.getId(), o.getCodigo(), o.getArticulo().getId(),
                    o.getArticulo().getCodigo(), o.getArticulo().getDescripcion(),
                    o.getArticulo().getUnidadMedida() != null ? o.getArticulo().getUnidadMedida().getSimbolo() : null,
                    o.getCantidadPlanificada(), o.getCantidadProducida(), o.pendiente(), o.getEstado(),
                    o.getFechaInicio(), o.getFechaEntrega(),
                    o.getAlmacenComponentes() != null ? o.getAlmacenComponentes().getId() : null,
                    o.getAlmacenComponentes() != null ? o.getAlmacenComponentes().getNombre() : CUALQUIER_ALMACEN,
                    o.getAlmacenDestino().getId(), o.getAlmacenDestino().getNombre(),
                    o.getOrdenPlanificadaId(), o.getObservaciones(), o.getMotivoAnulacion(),
                    o.getCreadoPor(), o.getLiberadoPor(), o.getFechaLiberacion(), o.getCerradoPor(),
                    o.getFechaCierre(), o.getCreadoEn(), abierta && o.getFechaEntrega().isBefore(hoy));
        }
    }

    public record CrearOrdenRequest(
            @NotNull Long articuloId,
            @NotNull @DecimalMin(value = "0.0001", message = "La cantidad debe ser mayor que cero.") BigDecimal cantidad,
            @NotNull LocalDate fechaInicio,
            @NotNull LocalDate fechaEntrega,
            Long almacenComponentesId,
            @NotNull Long almacenDestinoId,
            @Size(max = 500) String observaciones) {
    }

    /** Sp3-02: órdenes planificadas de producción del MRP que se convierten en órdenes reales. */
    public record DesdeMrpRequest(
            @NotEmpty(message = "Elige al menos una orden planificada.") List<Long> ordenesPlanificadas,
            Long almacenComponentesId,
            @NotNull Long almacenDestinoId) {
    }

    /** Orden planificada de producción que todavía se puede convertir. */
    public record CandidataMrp(Long ordenPlanificadaId, Long corridaId, Long articuloId, String articuloCodigo,
            String articuloDescripcion, BigDecimal cantidad, LocalDate fechaLiberacion, LocalDate fechaRequerida,
            Integer semana, String estado, boolean tieneEstructura) {
    }

    public record ConversionResponse(List<OrdenProduccionResponse> creadas, List<String> omitidas) {
    }

    /** HU-31: disponibilidad de cada componente para lo que falta producir. */
    public record DisponibilidadResponse(Long ordenId, String codigo, BigDecimal cantidad, String almacen,
            boolean completa, List<ComponenteDisponibilidad> componentes, String mensaje) {
    }

    public record ComponenteDisponibilidad(Long articuloId, String codigo, String descripcion, String unidad,
            BigDecimal requerido, BigDecimal disponible, BigDecimal faltante) {
    }

    /**
     * HU-32 y HU-33: cierre con lo producido. {@code definitivo} cierra aunque falte producir; si no, queda en proceso
     * hasta completar la cantidad. {@code consumos} trae lo que realmente salió; un componente que no viene usa la
     * cantidad teórica de la lista de materiales.
     */
    public record CierreRequest(
            @NotNull @DecimalMin(value = "0.0001", message = "La cantidad producida debe ser mayor que cero.")
            BigDecimal cantidadProducida,
            boolean definitivo,
            List<@Valid ConsumoRealRequest> consumos,
            @Size(max = 500) String observaciones) {
    }

    public record ConsumoRealRequest(@NotNull Long articuloId,
            @NotNull @DecimalMin(value = "0", message = "El consumo real no puede ser negativo.") BigDecimal cantidadReal) {
    }

    public record AnularRequest(@NotBlank(message = "Escribe el motivo de la anulación.") @Size(max = 500) String motivo) {
    }

    public record ConsumoResponse(Long articuloId, String codigo, String descripcion, String unidad,
            BigDecimal cantidadProducida, BigDecimal cantidadEstandar, BigDecimal cantidadTeorica,
            BigDecimal cantidadReal, BigDecimal mermaTeorica, BigDecimal mermaReal, Instant fecha,
            String registradoPor) {
    }

    public record DetalleResponse(OrdenProduccionResponse orden, List<ConsumoResponse> consumos) {
    }

    /** HU-33: merma real contra la teórica por componente en un período. */
    public record MermaComponenteResponse(Long articuloId, String codigo, String descripcion, String unidad,
            int ordenes, BigDecimal cantidadEstandar, BigDecimal cantidadTeorica, BigDecimal cantidadReal,
            BigDecimal mermaTeorica, BigDecimal mermaReal, BigDecimal desvio) {
    }

    public record ReporteMermasResponse(LocalDate desde, LocalDate hasta, List<MermaComponenteResponse> componentes) {
    }

    /** Lo que necesitan los formularios: almacenes activos y artículos que se pueden fabricar. */
    public record OpcionesResponse(List<Opcion> almacenes, List<ArticuloFabricable> articulos) {
    }

    public record Opcion(Long id, String nombre) {
    }

    public record ArticuloFabricable(Long id, String codigo, String descripcion, String unidad) {
    }
}
