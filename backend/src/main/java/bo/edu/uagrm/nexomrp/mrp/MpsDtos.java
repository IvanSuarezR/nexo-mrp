package bo.edu.uagrm.nexomrp.mrp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * DTOs del Plan Maestro de Producción (HU-17).
 *
 * <p>El MPS es una grilla de filas {@code (artículo × período semanal)} sobre la tabla autoritativa
 * {@code plan_maestro_produccion} de {@code V11__sprint2_5_saas.sql} / {@code db2.5.txt}. La demanda
 * que consume el motor MRP es {@code cantidadMpsFinal}.</p>
 */
public final class MpsDtos {

    private MpsDtos() {
    }

    /** Cuerpo para crear (POST) y editar (PUT) una fila del MPS. */
    public record MpsRequest(
        @NotNull(message = "El artículo es obligatorio") Long idArticulo,
        @NotNull(message = "El año es obligatorio")
        @Min(value = 2026, message = "El año mínimo soportado es 2026") Integer anio,
        @NotNull(message = "La semana es obligatoria")
        @Min(value = 1, message = "La semana debe estar entre 1 y 53")
        @Max(value = 53, message = "La semana debe estar entre 1 y 53") Integer semanaPeriodo,
        @PositiveOrZero(message = "La cantidad pronosticada no puede ser negativa")
        @Digits(integer = 10, fraction = 4, message = "La cantidad admite hasta 4 decimales")
        BigDecimal cantidadPronosticada,
        @PositiveOrZero(message = "Los pedidos firmes no pueden ser negativos")
        @Digits(integer = 10, fraction = 4, message = "La cantidad admite hasta 4 decimales")
        BigDecimal cantidadPedidosFirmes,
        @PositiveOrZero(message = "La cantidad final del MPS no puede ser negativa")
        @Digits(integer = 10, fraction = 4, message = "La cantidad admite hasta 4 decimales")
        BigDecimal cantidadMpsFinal,
        @PositiveOrZero(message = "El disponible para prometer no puede ser negativo")
        @Digits(integer = 10, fraction = 4, message = "La cantidad admite hasta 4 decimales")
        BigDecimal disponibleParaPrometer
    ) {
    }

    public record MpsResponse(
        Long id,
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        String unidadMedida,
        Integer anio,
        Integer semanaPeriodo,
        BigDecimal cantidadPronosticada,
        BigDecimal cantidadPedidosFirmes,
        BigDecimal cantidadMpsFinal,
        BigDecimal disponibleParaPrometer
    ) {
        public static MpsResponse from(PlanMaestroProduccion p) {
            return new MpsResponse(
                p.getId(),
                p.getArticulo().getId(),
                p.getArticulo().getCodigo(),
                p.getArticulo().getDescripcion(),
                p.getArticulo().getUnidadMedida() != null
                    ? p.getArticulo().getUnidadMedida().getSimbolo() : null,
                p.getAnio(),
                p.getSemanaPeriodo(),
                p.getCantidadPronosticada(),
                p.getCantidadPedidosFirmes(),
                p.getCantidadMpsFinal(),
                p.getDisponibleParaPrometer()
            );
        }
    }

    /**
     * Rango de fechas (ISO, inclusive) sobre el que se consolidan los pedidos firmes. Si se omiten
     * ambos extremos, el servicio usa el horizonte configurado en {@code parametro_sistema}
     * (12 semanas por defecto) a partir de la semana actual.
     */
    public record ConsolidarRequest(LocalDate desde, LocalDate hasta) {
    }

    /** Resultado de la consolidación: filas del MPS afectadas. */
    public record ConsolidacionResponse(int filas, List<MpsResponse> mps) {
    }

    /**
     * Disponible para prometer (ATP) de un período con recepción del MPS. {@code atp} puede ser
     * negativo si los pedidos firmes superan la recepción (sobreventa).
     */
    public record AtpPeriodo(
        Integer anio,
        Integer semanaPeriodo,
        BigDecimal mps,
        BigDecimal pedidosFirmes,
        BigDecimal atp
    ) {
    }

    /** ATP de un producto terminado: stock inicial y ATP por período con recepción del MPS. */
    public record AtpResponse(
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        String unidadMedida,
        BigDecimal stockInicial,
        List<AtpPeriodo> periodos
    ) {
    }
}
