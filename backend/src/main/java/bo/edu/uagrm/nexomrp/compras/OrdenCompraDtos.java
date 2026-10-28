package bo.edu.uagrm.nexomrp.compras;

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

public final class OrdenCompraDtos {

    private OrdenCompraDtos() {
    }

    public record CrearOrdenRequest(
        @NotBlank @Size(max = 50) String codigo,
        @NotNull Long idProveedor,
        @NotEmpty @Size(max = 100) List<@Valid LineaOrdenRequest> detalles
    ) {
    }

    public record LineaOrdenRequest(
        @NotNull Long idArticulo,
        @NotNull @DecimalMin(value = "0.0001") @Digits(integer = 15, fraction = 4) BigDecimal cantidad
    ) {
    }

    public record RegistrarRecepcionRequest(
        @NotNull Long idAlmacen,
        @NotBlank @Size(max = 80) String claveIdempotencia,
        @NotEmpty @Size(max = 100) List<@Valid LineaRecepcionRequest> detalles
    ) {
    }

    public record LineaRecepcionRequest(
        @NotNull Long idDetalle,
        @NotNull @DecimalMin(value = "0.0001") @Digits(integer = 15, fraction = 4) BigDecimal cantidad
    ) {
    }

    public record OrdenResumenResponse(
        Long id,
        String codigo,
        String razonSocialProveedor,
        EstadoOrdenCompra estado,
        Instant creadaEn
    ) {
        static OrdenResumenResponse from(OrdenCompra orden) {
            return new OrdenResumenResponse(
                orden.getId(), orden.getCodigo(), orden.getProveedor().getRazonSocial(),
                orden.getEstado(), orden.getCreadaEn());
        }
    }

    public record OrdenResponse(
        Long id,
        String codigo,
        Long idProveedor,
        String razonSocialProveedor,
        EstadoOrdenCompra estado,
        Instant creadaEn,
        List<LineaOrdenResponse> detalles
    ) {
        static OrdenResponse from(OrdenCompra orden) {
            return new OrdenResponse(
                orden.getId(),
                orden.getCodigo(),
                orden.getProveedor().getId(),
                orden.getProveedor().getRazonSocial(),
                orden.getEstado(),
                orden.getCreadaEn(),
                orden.getDetalles().stream().map(LineaOrdenResponse::from).toList());
        }
    }

    public record LineaOrdenResponse(
        Long id,
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        String unidadMedida,
        BigDecimal cantidadOrdenada,
        BigDecimal cantidadRecibida,
        BigDecimal cantidadPendiente
    ) {
        static LineaOrdenResponse from(OrdenCompraDetalle detalle) {
            return new LineaOrdenResponse(
                detalle.getId(),
                detalle.getArticulo().getId(),
                detalle.getArticulo().getCodigo(),
                detalle.getArticulo().getDescripcion(),
                detalle.getArticulo().getUnidadMedida() != null
                    ? detalle.getArticulo().getUnidadMedida().getSimbolo() : null,
                detalle.getCantidadOrdenada(),
                detalle.getCantidadRecibida(),
                detalle.getCantidadOrdenada().subtract(detalle.getCantidadRecibida()));
        }
    }

    public record RecepcionResponse(
        Long id,
        Long idOrdenCompra,
        Long idAlmacen,
        String nombreAlmacen,
        String emailUsuario,
        String claveIdempotencia,
        Instant recibidaEn,
        List<LineaRecepcionResponse> detalles
    ) {
        static RecepcionResponse from(RecepcionCompra recepcion) {
            return new RecepcionResponse(
                recepcion.getId(),
                recepcion.getOrdenCompra().getId(),
                recepcion.getAlmacen().getId(),
                recepcion.getAlmacen().getNombre(),
                recepcion.getUsuario().getEmail(),
                recepcion.getClaveIdempotencia(),
                recepcion.getRecibidaEn(),
                recepcion.getDetalles().stream().map(LineaRecepcionResponse::from).toList());
        }
    }

    public record LineaRecepcionResponse(
        Long idDetalleOrden,
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        BigDecimal cantidad
    ) {
        static LineaRecepcionResponse from(RecepcionCompraDetalle detalle) {
            var articulo = detalle.getDetalleOrden().getArticulo();
            return new LineaRecepcionResponse(
                detalle.getDetalleOrden().getId(),
                articulo.getId(),
                articulo.getCodigo(),
                articulo.getDescripcion(),
                detalle.getCantidad());
        }
    }
}
