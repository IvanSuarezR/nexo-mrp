package bo.edu.uagrm.nexomrp.demand;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class PedidoClienteDtos {

    private PedidoClienteDtos() {
    }

    /** Línea del pedido: producto terminado y cantidad solicitada. */
    public record LineaRequest(
        @NotNull(message = "El artículo es obligatorio") Long idArticulo,
        @NotNull(message = "La cantidad es obligatoria")
        @Positive(message = "La cantidad debe ser mayor a cero")
        @Digits(integer = 10, fraction = 4, message = "La cantidad admite hasta 4 decimales")
        BigDecimal cantidad
    ) {
    }

    /** Cuerpo para crear (POST) y para editar (PUT) un pedido; al editar se reemplazan todas las líneas. */
    public record PedidoRequest(
        @NotBlank(message = "El nombre del cliente es obligatorio")
        @Size(max = 150, message = "El nombre del cliente admite hasta 150 caracteres")
        String clienteNombre,
        @Size(max = 150, message = "El contacto admite hasta 150 caracteres")
        String clienteContacto,
        @NotNull(message = "La fecha comprometida es obligatoria") LocalDate fechaComprometida,
        @NotEmpty(message = "El pedido debe tener al menos una línea") @Valid List<LineaRequest> lineas
    ) {
    }

    public record LineaResponse(
        Long id,
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        String unidadMedida,
        BigDecimal cantidad
    ) {
        public static LineaResponse from(PedidoClienteDetalle d) {
            return new LineaResponse(
                d.getId(),
                d.getArticulo().getId(),
                d.getArticulo().getCodigo(),
                d.getArticulo().getDescripcion(),
                d.getArticulo().getUnidadMedida() != null ? d.getArticulo().getUnidadMedida().getSimbolo() : null,
                d.getCantidad()
            );
        }
    }

    public record PedidoResponse(
        Long id,
        String clienteNombre,
        String clienteContacto,
        LocalDate fechaRegistro,
        LocalDate fechaComprometida,
        EstadoPedido estado,
        Instant creadoEn,
        List<LineaResponse> lineas
    ) {
        public static PedidoResponse from(PedidoCliente p) {
            return new PedidoResponse(
                p.getId(),
                p.getClienteNombre(),
                p.getClienteContacto(),
                p.getFechaRegistro(),
                p.getFechaComprometida(),
                p.getEstado(),
                p.getCreadoEn(),
                p.getDetalles().stream().map(LineaResponse::from).toList()
            );
        }
    }
}
