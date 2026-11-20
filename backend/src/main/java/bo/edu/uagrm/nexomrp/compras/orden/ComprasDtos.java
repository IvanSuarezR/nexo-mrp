package bo.edu.uagrm.nexomrp.compras.orden;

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

public final class ComprasDtos {

    private ComprasDtos() {
    }

    public record LineaResponse(Long id, Long articuloId, String articuloCodigo, String articuloDescripcion,
            String unidad, BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal importe,
            BigDecimal cantidadRecibida, BigDecimal cantidadPendiente, LocalDate fechaRequerida,
            Long ordenPlanificadaId, boolean controlaLote) {

        static LineaResponse from(OrdenCompraLinea l) {
            return new LineaResponse(l.getId(), l.getArticulo().getId(), l.getArticulo().getCodigo(),
                    l.getArticulo().getDescripcion(),
                    l.getArticulo().getUnidadMedida() != null ? l.getArticulo().getUnidadMedida().getSimbolo() : null,
                    l.getCantidad(), l.getPrecioUnitario(), l.importe(), l.getCantidadRecibida(), l.pendiente(),
                    l.getFechaRequerida(), l.getOrdenPlanificadaId(), l.getArticulo().isControlaLote());
        }
    }

    public record OrdenCompraResponse(Long id, String codigo, Long proveedorId, String proveedor,
            String proveedorEmail, EstadoOrdenCompra estado, LocalDate fechaEmision, LocalDate fechaEntrega,
            BigDecimal total, String moneda, String observaciones, String motivo, String creadoPor,
            String enviadoPor, Instant fechaEnvio, String aprobadoPor, Instant fechaAprobacion,
            boolean atrasada, boolean desdeMrp, List<LineaResponse> lineas) {

        static OrdenCompraResponse from(OrdenCompra o, String moneda, LocalDate hoy) {
            boolean abierta = o.getEstado() == EstadoOrdenCompra.APROBADA || o.getEstado() == EstadoOrdenCompra.PARCIAL;
            return new OrdenCompraResponse(o.getId(), o.getCodigo(), o.getProveedor().getId(),
                    o.getProveedor().getRazonSocial(), o.getProveedor().getEmail(), o.getEstado(),
                    o.getFechaEmision(), o.getFechaEntrega(), o.total(), moneda, o.getObservaciones(), o.getMotivo(),
                    o.getCreadoPor(), o.getEnviadoPor(), o.getFechaEnvio(), o.getAprobadoPor(), o.getFechaAprobacion(),
                    abierta && o.getFechaEntrega().isBefore(hoy),
                    o.getLineas().stream().anyMatch(l -> l.getOrdenPlanificadaId() != null),
                    o.getLineas().stream().map(LineaResponse::from).toList());
        }
    }

    public record RecepcionResponse(Long id, String codigo, LocalDate fecha, String almacen, String recibidoPor,
            String observaciones, List<RecepcionLineaResponse> lineas) {

        static RecepcionResponse from(RecepcionCompra r) {
            return new RecepcionResponse(r.getId(), r.getCodigo(), r.getFecha(), r.getAlmacen().getNombre(),
                    r.getRecibidoPor(), r.getObservaciones(), r.getLineas().stream()
                            .map(l -> new RecepcionLineaResponse(l.getLineaOrden().getArticulo().getCodigo(),
                                    l.getLineaOrden().getArticulo().getDescripcion(), l.getCantidad(), l.getLote(),
                                    l.getFechaVencimiento()))
                            .toList());
        }
    }

    public record RecepcionLineaResponse(String articuloCodigo, String articuloDescripcion, BigDecimal cantidad,
            String lote, LocalDate fechaVencimiento) {
    }

    public record DetalleResponse(OrdenCompraResponse orden, List<RecepcionResponse> recepciones) {
    }

    public record LineaRequest(
            @NotNull Long articuloId,
            @NotNull @DecimalMin(value = "0.0001", message = "La cantidad debe ser mayor que cero.") BigDecimal cantidad,
            @DecimalMin(value = "0", message = "El precio no puede ser negativo.") BigDecimal precioUnitario) {
    }

    public record OrdenRequest(
            @NotNull(message = "Elige el proveedor.") Long proveedorId,
            @NotNull(message = "Indica la fecha de entrega.") LocalDate fechaEntrega,
            @Size(max = 500) String observaciones,
            @NotEmpty(message = "Agrega al menos un artículo.") List<@Valid LineaRequest> lineas) {
    }

    public record MotivoRequest(@NotBlank(message = "Escribe el motivo.") @Size(max = 500) String motivo) {
    }

    /** Orden planificada de compra de la última corrida oficial, con el proveedor que se le asignaría. */
    public record CandidataCompra(Long ordenPlanificadaId, Long articuloId, String articuloCodigo,
            String articuloDescripcion, String unidad, BigDecimal cantidad, LocalDate fechaLiberacion,
            LocalDate fechaRequerida, Integer semana, Long proveedorId, String proveedor, BigDecimal precioUnitario) {
    }

    public record DesdeMrpRequest(@NotEmpty(message = "Elige al menos una orden planificada.") List<Long> ordenesPlanificadas) {
    }

    public record ConversionResponse(List<OrdenCompraResponse> creadas, List<String> omitidas) {
    }

    public record RecepcionLineaRequest(
            @NotNull Long lineaId,
            @NotNull @DecimalMin(value = "0.0001", message = "La cantidad recibida debe ser mayor que cero.") BigDecimal cantidad,
            @Size(max = 60) String lote,
            LocalDate fechaVencimiento) {
    }

    public record RecepcionRequest(
            @NotNull(message = "Elige el almacén que recibe.") Long almacenId,
            LocalDate fecha,
            @Size(max = 500) String observaciones,
            @NotEmpty(message = "Indica al menos un artículo recibido.") List<@Valid RecepcionLineaRequest> lineas) {
    }

    public record Opcion(Long id, String nombre) {
    }

    public record ArticuloCompra(Long id, String codigo, String descripcion, String unidad) {
    }

    public record PrecioProveedor(Long articuloId, BigDecimal precioUnitario, Integer tiempoEntregaDias,
            boolean predeterminado) {
    }

    public record OpcionesResponse(List<Opcion> proveedores, List<Opcion> almacenes, List<ArticuloCompra> articulos,
            String moneda) {
    }

    /**
     * HU-29: cumplimiento de un proveedor. {@code puntaje} va de 0 a 100: la mitad por entregar a tiempo y la mitad por
     * entregar lo pedido. Sin recepciones, sin puntaje.
     */
    public record EvaluacionProveedor(Long proveedorId, String proveedor, int ordenesEvaluadas, int recepciones,
            BigDecimal cumplimientoFecha, BigDecimal cumplimientoCantidad, BigDecimal puntaje, String calificacion,
            BigDecimal diasAtrasoPromedio) {
    }
}
