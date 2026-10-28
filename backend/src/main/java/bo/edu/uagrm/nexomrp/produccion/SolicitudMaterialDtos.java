package bo.edu.uagrm.nexomrp.produccion;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class SolicitudMaterialDtos {

    private SolicitudMaterialDtos() {
    }

    public record CrearSolicitudRequest(
        @NotNull Long idArticuloFabricar,
        @NotNull @DecimalMin("0.0001") @Digits(integer = 10, fraction = 4) BigDecimal cantidadPlanificada,
        Long idOrdenPlanificada,
        @Size(max = 100) List<@Valid ComponenteRequest> componentes
    ) {
    }

    public record ComponenteRequest(
        @NotNull Long idArticulo,
        @NotNull @DecimalMin("0.0001") @Digits(integer = 15, fraction = 4) BigDecimal cantidad
    ) {
    }

    public record RegistrarEntregaRequest(
        @NotNull Long idAlmacen,
        @NotBlank @Size(max = 80) String claveIdempotencia,
        @NotEmpty @Size(max = 100) List<@Valid LineaEntregaRequest> detalles
    ) {
    }

    public record LineaEntregaRequest(
        @NotNull Long idDetalle,
        @NotNull @DecimalMin("0.0001") @Digits(integer = 10, fraction = 4) BigDecimal cantidad
    ) {
    }

    public record SolicitudResumenResponse(
        Long id,
        Long idArticuloFabricar,
        String codigoArticuloFabricar,
        String descripcionArticuloFabricar,
        BigDecimal cantidadPlanificada,
        Long idOrdenPlanificada,
        EstadoSolicitudMaterial estado,
        Instant creadaEn
    ) {
        static SolicitudResumenResponse from(SolicitudMaterial solicitud) {
            var articulo = solicitud.getArticuloFabricar();
            return new SolicitudResumenResponse(
                    solicitud.getId(),
                    articulo.getId(),
                    articulo.getCodigo(),
                    articulo.getDescripcion(),
                    solicitud.getCantidadPlanificada(),
                    solicitud.getOrdenPlanificada() != null ? solicitud.getOrdenPlanificada().getId() : null,
                    solicitud.getEstado(),
                    solicitud.getCreadaEn());
        }
    }

    public record SolicitudResponse(
        Long id,
        Long idArticuloFabricar,
        String codigoArticuloFabricar,
        String descripcionArticuloFabricar,
        BigDecimal cantidadPlanificada,
        Long idOrdenPlanificada,
        EstadoSolicitudMaterial estado,
        Instant creadaEn,
        List<LineaSolicitudResponse> detalles
    ) {
        static SolicitudResponse from(SolicitudMaterial solicitud) {
            var articulo = solicitud.getArticuloFabricar();
            return new SolicitudResponse(
                    solicitud.getId(),
                    articulo.getId(),
                    articulo.getCodigo(),
                    articulo.getDescripcion(),
                    solicitud.getCantidadPlanificada(),
                    solicitud.getOrdenPlanificada() != null ? solicitud.getOrdenPlanificada().getId() : null,
                    solicitud.getEstado(),
                    solicitud.getCreadaEn(),
                    solicitud.getDetalles().stream().map(LineaSolicitudResponse::from).toList());
        }
    }

    public record LineaSolicitudResponse(
        Long id,
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        String unidadMedida,
        BigDecimal cantidadSolicitada,
        BigDecimal cantidadEntregada,
        BigDecimal cantidadPendiente
    ) {
        static LineaSolicitudResponse from(SolicitudMaterialDetalle detalle) {
            var articulo = detalle.getArticulo();
            return new LineaSolicitudResponse(
                    detalle.getId(),
                    articulo.getId(),
                    articulo.getCodigo(),
                    articulo.getDescripcion(),
                    articulo.getUnidadMedida() != null ? articulo.getUnidadMedida().getSimbolo() : null,
                    detalle.getCantidadSolicitada(),
                    detalle.getCantidadEntregada(),
                    detalle.getCantidadSolicitada().subtract(detalle.getCantidadEntregada()));
        }
    }

    public record EntregaResponse(
        Long id,
        Long idSolicitud,
        Long idAlmacen,
        String nombreAlmacen,
        Long idUsuario,
        String emailUsuario,
        String claveIdempotencia,
        Instant entregadaEn,
        List<LineaEntregaResponse> detalles
    ) {
        static EntregaResponse from(EntregaMaterial entrega) {
            return new EntregaResponse(
                    entrega.getId(),
                    entrega.getSolicitud().getId(),
                    entrega.getAlmacen().getId(),
                    entrega.getAlmacen().getNombre(),
                    entrega.getUsuario().getId(),
                    entrega.getUsuario().getEmail(),
                    entrega.getClaveIdempotencia(),
                    entrega.getEntregadaEn(),
                    entrega.getDetalles().stream().map(LineaEntregaResponse::from).toList());
        }
    }

    public record LineaEntregaResponse(
        Long idDetalleSolicitud,
        Long idArticulo,
        String codigoArticulo,
        BigDecimal cantidad,
        Long idMovimiento
    ) {
        static LineaEntregaResponse from(EntregaMaterialDetalle detalle) {
            var lineaSolicitud = detalle.getDetalleSolicitud();
            return new LineaEntregaResponse(
                    lineaSolicitud.getId(),
                    lineaSolicitud.getArticulo().getId(),
                    lineaSolicitud.getArticulo().getCodigo(),
                    detalle.getCantidad(),
                    detalle.getMovimiento().getId());
        }
    }
}
