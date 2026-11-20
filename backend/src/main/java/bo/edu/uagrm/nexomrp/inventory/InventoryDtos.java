package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class InventoryDtos {

    private InventoryDtos() {
    }

    public record AlmacenResponse(
        Long id,
        String nombre,
        boolean activo
    ) {
        public static AlmacenResponse from(Almacen a) {
            return new AlmacenResponse(a.getId(), a.getNombre(), a.isActivo());
        }
    }

    public record CreateAlmacenRequest(
        @NotBlank @Size(max = 100) String nombre
    ) {
    }

    public record UpdateAlmacenRequest(
        @NotBlank @Size(max = 100) String nombre,
        Boolean activo
    ) {
    }

    public record UbicacionResponse(
        Long id,
        Long idAlmacen,
        String nombreAlmacen,
        String nombre
    ) {
        public static UbicacionResponse from(Ubicacion u) {
            return new UbicacionResponse(
                u.getId(),
                u.getAlmacen() != null ? u.getAlmacen().getId() : null,
                u.getAlmacen() != null ? u.getAlmacen().getNombre() : null,
                u.getNombre()
            );
        }
    }

    public record CreateUbicacionRequest(
        @NotBlank @Size(max = 50) String nombre
    ) {
    }

    public record UpdateUbicacionRequest(
        @NotBlank @Size(max = 50) String nombre
    ) {
    }

    public record StockResponse(
        Long id,
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        String unidadMedida,
        Long idAlmacen,
        String nombreAlmacen,
        BigDecimal cantidadDisponible,
        BigDecimal cantidadReservada
    ) {
        public static StockResponse from(Stock s) {
            return new StockResponse(
                s.getId(),
                s.getArticulo() != null ? s.getArticulo().getId() : null,
                s.getArticulo() != null ? s.getArticulo().getCodigo() : null,
                s.getArticulo() != null ? s.getArticulo().getDescripcion() : null,
                s.getArticulo() != null && s.getArticulo().getUnidadMedida() != null
                    ? s.getArticulo().getUnidadMedida().getSimbolo() : null,
                s.getAlmacen() != null ? s.getAlmacen().getId() : null,
                s.getAlmacen() != null ? s.getAlmacen().getNombre() : null,
                s.getCantidadDisponible(),
                s.getCantidadReservada()
            );
        }
    }

    public record CreateMovimientoRequest(
        @NotNull Long idArticulo,
        @NotNull Long idAlmacen,
        Long idUbicacion,
        @NotNull TipoMovimiento tipo,
        @NotNull @DecimalMin(value = "0.0001") BigDecimal cantidad,
        @NotBlank @Size(max = 255) String motivo,
        @Size(max = 60) String lote,
        java.time.LocalDate fechaVencimiento
    ) {
        /** Sin lote: los artículos que no controlan lote, o una salida que toma el que vence primero. */
        public CreateMovimientoRequest(Long idArticulo, Long idAlmacen, Long idUbicacion, TipoMovimiento tipo,
                BigDecimal cantidad, String motivo) {
            this(idArticulo, idAlmacen, idUbicacion, tipo, cantidad, motivo, null, null);
        }
    }

    public record MovimientoResponse(
        Long id,
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        String unidadMedida,
        Long idAlmacen,
        String nombreAlmacen,
        Long idUbicacion,
        String nombreUbicacion,
        Long idUsuario,
        String emailUsuario,
        TipoMovimiento tipo,
        BigDecimal cantidad,
        Instant fecha,
        String motivo,
        BigDecimal saldoResultante,
        OrigenMovimiento origen,
        String referencia,
        String lote,
        java.time.LocalDate fechaVencimiento
    ) {
        public static MovimientoResponse from(MovimientoInventario m, BigDecimal saldo) {
            return new MovimientoResponse(
                m.getId(),
                m.getArticulo() != null ? m.getArticulo().getId() : null,
                m.getArticulo() != null ? m.getArticulo().getCodigo() : null,
                m.getArticulo() != null ? m.getArticulo().getDescripcion() : null,
                m.getArticulo() != null && m.getArticulo().getUnidadMedida() != null
                    ? m.getArticulo().getUnidadMedida().getSimbolo() : null,
                m.getAlmacen() != null ? m.getAlmacen().getId() : null,
                m.getAlmacen() != null ? m.getAlmacen().getNombre() : null,
                m.getUbicacion() != null ? m.getUbicacion().getId() : null,
                m.getUbicacion() != null ? m.getUbicacion().getNombre() : null,
                m.getUsuario() != null ? m.getUsuario().getId() : null,
                m.getUsuario() != null ? m.getUsuario().getEmail() : null,
                m.getTipo(),
                m.getCantidad(),
                m.getFecha(),
                m.getMotivo(),
                saldo,
                m.getOrigen(),
                m.getReferencia(),
                m.getLote(),
                m.getFechaVencimiento()
            );
        }
    }

    /** HU-14: saldo de un lote. {@code diasParaVencer} negativo: ya venció. */
    public record LoteResponse(Long id, Long idArticulo, String codigoArticulo, String descripcionArticulo,
            String unidadMedida, Long idAlmacen, String nombreAlmacen, String lote,
            java.time.LocalDate fechaVencimiento, BigDecimal cantidad, Long diasParaVencer) {

        public static LoteResponse from(LoteStock l, java.time.LocalDate hoy) {
            return new LoteResponse(l.getId(), l.getArticulo().getId(), l.getArticulo().getCodigo(),
                    l.getArticulo().getDescripcion(),
                    l.getArticulo().getUnidadMedida() != null ? l.getArticulo().getUnidadMedida().getSimbolo() : null,
                    l.getAlmacen().getId(), l.getAlmacen().getNombre(), l.getLote(), l.getFechaVencimiento(),
                    l.getCantidad(), l.getFechaVencimiento() == null ? null
                            : java.time.temporal.ChronoUnit.DAYS.between(hoy, l.getFechaVencimiento()));
        }
    }
}
