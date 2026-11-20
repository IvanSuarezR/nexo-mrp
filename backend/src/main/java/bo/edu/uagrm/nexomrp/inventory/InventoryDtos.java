package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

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
            boolean activo) {
        public static AlmacenResponse from(Almacen a) {
            return new AlmacenResponse(a.getId(), a.getNombre(), a.isActivo());
        }
    }

    public record CreateAlmacenRequest(
            @NotBlank @Size(max = 100) String nombre) {
    }

    public record UpdateAlmacenRequest(
            @NotBlank @Size(max = 100) String nombre,
            Boolean activo) {
    }

    public record UbicacionResponse(
            Long id,
            Long idAlmacen,
            String nombreAlmacen,
            String nombre) {
        public static UbicacionResponse from(Ubicacion u) {
            return new UbicacionResponse(
                    u.getId(),
                    u.getAlmacen() != null ? u.getAlmacen().getId() : null,
                    u.getAlmacen() != null ? u.getAlmacen().getNombre() : null,
                    u.getNombre());
        }
    }

    public record CreateUbicacionRequest(
            @NotBlank @Size(max = 50) String nombre) {
    }

    public record UpdateUbicacionRequest(
            @NotBlank @Size(max = 50) String nombre) {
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
            BigDecimal cantidadReservada,
            boolean manejaLotes) {
        public StockResponse(Long id, Long idArticulo, String codigoArticulo, String descripcionArticulo,
                String unidadMedida, Long idAlmacen, String nombreAlmacen,
                BigDecimal cantidadDisponible, BigDecimal cantidadReservada) {
            this(id, idArticulo, codigoArticulo, descripcionArticulo, unidadMedida, idAlmacen, nombreAlmacen,
                    cantidadDisponible, cantidadReservada, false);
        }

        public static StockResponse from(Stock s) {
            return new StockResponse(
                    s.getId(),
                    s.getArticulo() != null ? s.getArticulo().getId() : null,
                    s.getArticulo() != null ? s.getArticulo().getCodigo() : null,
                    s.getArticulo() != null ? s.getArticulo().getDescripcion() : null,
                    s.getArticulo() != null && s.getArticulo().getUnidadMedida() != null
                            ? s.getArticulo().getUnidadMedida().getSimbolo()
                            : null,
                    s.getAlmacen() != null ? s.getAlmacen().getId() : null,
                    s.getAlmacen() != null ? s.getAlmacen().getNombre() : null,
                    s.getCantidadDisponible(),
                    s.getCantidadReservada(),
                    s.getArticulo() != null && s.getArticulo().isManejaLotes());
        }
    }

    public record CreateMovimientoRequest(
            @NotNull Long idArticulo,
            @NotNull Long idAlmacen,
            Long idUbicacion,
            @NotNull TipoMovimiento tipo,
            @NotNull @DecimalMin(value = "0.0001") BigDecimal cantidad,
            @NotBlank @Size(max = 255) String motivo,
            Long idLote,
            String subtipo) {
        public CreateMovimientoRequest(Long idArticulo, Long idAlmacen, Long idUbicacion,
                TipoMovimiento tipo, BigDecimal cantidad, String motivo) {
            this(idArticulo, idAlmacen, idUbicacion, tipo, cantidad, motivo, null, "ORDINARIO");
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
            Long idLote,
            String numeroLote,
            String subtipo,
            UUID referenciaGrupo) {
        public static MovimientoResponse from(MovimientoInventario m, BigDecimal saldo) {
            return new MovimientoResponse(
                    m.getId(),
                    m.getArticulo() != null ? m.getArticulo().getId() : null,
                    m.getArticulo() != null ? m.getArticulo().getCodigo() : null,
                    m.getArticulo() != null ? m.getArticulo().getDescripcion() : null,
                    m.getArticulo() != null && m.getArticulo().getUnidadMedida() != null
                            ? m.getArticulo().getUnidadMedida().getSimbolo()
                            : null,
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
                    m.getLote() != null ? m.getLote().getId() : null,
                    m.getLote() != null ? m.getLote().getNumeroLote() : null,
                    m.getSubtipo(),
                    m.getReferenciaGrupo());
        }
    }

    // --- Lotes (HU-14) ---
    public record LoteResponse(
            Long id,
            Long idArticulo,
            String codigoArticulo,
            String descripcionArticulo,
            String numeroLote,
            LocalDate fechaFabricacion,
            LocalDate fechaVencimiento,
            EstadoLote estado,
            BigDecimal costoUnitarioAdquisicion,
            Long idProveedor,
            String razonSocialProveedor,
            String notas,
            String creadoPor,
            Instant creadoEn,
            BigDecimal stockTotal) {
        public static LoteResponse from(Lote l, BigDecimal stockTotal) {
            return new LoteResponse(
                    l.getId(),
                    l.getArticulo() != null ? l.getArticulo().getId() : null,
                    l.getArticulo() != null ? l.getArticulo().getCodigo() : null,
                    l.getArticulo() != null ? l.getArticulo().getDescripcion() : null,
                    l.getNumeroLote(),
                    l.getFechaFabricacion(),
                    l.getFechaVencimiento(),
                    l.getEstado(),
                    l.getCostoUnitarioAdquisicion(),
                    l.getProveedor() != null ? l.getProveedor().getId() : null,
                    l.getProveedor() != null ? l.getProveedor().getRazonSocial() : null,
                    l.getNotas(),
                    l.getCreadoPor(),
                    l.getCreadoEn(),
                    stockTotal != null ? stockTotal : BigDecimal.ZERO);
        }
    }

    public record CreateLoteRequest(
            @NotNull Long idArticulo,
            @NotBlank @Size(max = 50) String numeroLote,
            LocalDate fechaFabricacion,
            LocalDate fechaVencimiento,
            @DecimalMin("0.0") BigDecimal costoUnitarioAdquisicion,
            Long idProveedor,
            String notas) {
    }

    public record UpdateLoteEstadoRequest(
            @NotNull EstadoLote nuevoEstado,
            @NotBlank String motivo) {
    }

    public record StockLoteResponse(
            Long idStockLote,
            Long idLote,
            String numeroLote,
            Long idAlmacen,
            String nombreAlmacen,
            BigDecimal cantidadDisponible,
            LocalDate fechaVencimiento,
            EstadoLote estadoLote) {
        public static StockLoteResponse from(StockLote sl) {
            return new StockLoteResponse(
                    sl.getId(),
                    sl.getLote() != null ? sl.getLote().getId() : null,
                    sl.getLote() != null ? sl.getLote().getNumeroLote() : null,
                    sl.getAlmacen() != null ? sl.getAlmacen().getId() : null,
                    sl.getAlmacen() != null ? sl.getAlmacen().getNombre() : null,
                    sl.getCantidadDisponible(),
                    sl.getLote() != null ? sl.getLote().getFechaVencimiento() : null,
                    sl.getLote() != null ? sl.getLote().getEstado() : null);
        }
    }

    public record SalidaFefoRequest(
            @NotNull Long idArticulo,
            @NotNull Long idAlmacen,
            Long idUbicacion,
            @NotNull @DecimalMin("0.0001") BigDecimal cantidadTotal,
            @NotBlank @Size(max = 255) String motivo) {
    }

    public record AsignacionLoteDto(
            Long idLote,
            String numeroLote,
            LocalDate fechaVencimiento,
            EstadoLote estadoLote,
            BigDecimal cantidadAsignada) {

        public AsignacionLoteDto(Long idLote, String numeroLote, LocalDate fechaVencimiento, BigDecimal cantidadAsignada) {
            this(idLote, numeroLote, fechaVencimiento, EstadoLote.ACTIVO, cantidadAsignada);
        }
    }

    public record DetalleAsignacionLoteDto(
            Long idLote,
            String numeroLote,
            LocalDate fechaVencimiento,
            EstadoLote estadoLote,
            BigDecimal saldoDisponibleLote,
            BigDecimal cantidadAExtraer) {
    }

    public record SalidaFefoPreviewResponse(
            Long idArticulo,
            Long idAlmacen,
            BigDecimal cantidadSolicitada,
            BigDecimal cantidadTotalAsignada,
            BigDecimal cantidadDisponibleAlmacen,
            boolean suficiente,
            List<DetalleAsignacionLoteDto> asignaciones) {
    }

    public record SalidaFefoResponse(
            UUID referenciaGrupo,
            Long idArticulo,
            Long idAlmacen,
            BigDecimal cantidadTotalDespachada,
            List<AsignacionLoteDto> lotesConsumidos,
            List<Long> movimientosGenerados) {
    }

    public record RegularizacionRequest(
            @NotNull Long idArticulo,
            @NotNull Long idAlmacen,
            @NotNull Long idLoteOrigen,
            @NotNull Long idLoteDestino,
            @NotNull @DecimalMin("0.0001") BigDecimal cantidad,
            @NotBlank @Size(max = 255) String motivo) {
    }

    public record RegularizacionResponse(
            UUID referenciaGrupo,
            Long idArticulo,
            Long idAlmacen,
            Long idLoteOrigen,
            String numeroLoteOrigen,
            Long idLoteDestino,
            String numeroLoteDestino,
            BigDecimal cantidad,
            String estadoOperacion) {
        public static RegularizacionResponse from(RegistroRegularizacionLote r) {
            return new RegularizacionResponse(
                r.getReferenciaGrupo(),
                r.getArticulo() != null ? r.getArticulo().getId() : null,
                r.getAlmacen() != null ? r.getAlmacen().getId() : null,
                r.getLoteOrigen() != null ? r.getLoteOrigen().getId() : null,
                r.getLoteOrigen() != null ? r.getLoteOrigen().getNumeroLote() : null,
                r.getLoteDestino() != null ? r.getLoteDestino().getId() : null,
                r.getLoteDestino() != null ? r.getLoteDestino().getNumeroLote() : null,
                r.getCantidad(),
                r.getEstadoOperacion()
            );
        }
    }
}
