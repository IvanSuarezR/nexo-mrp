package bo.edu.uagrm.nexomrp.settings;

import java.time.LocalDate;
import java.time.Instant;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class SettingsDtos {

    private SettingsDtos() {
    }

    public record ParametroSistemaResponse(
        Long id,
        Integer horizonteSemanas,
        String unidadTiempoDefecto,
        String moneda,
        Instant creadoEn,
        Instant actualizadoEn
    ) {
        public static ParametroSistemaResponse from(ParametroSistema p) {
            return new ParametroSistemaResponse(
                p.getId(),
                p.getHorizonteSemanas(),
                p.getUnidadTiempoDefecto(),
                p.getMoneda(),
                p.getCreadoEn(),
                p.getActualizadoEn()
            );
        }
    }

    public record UpdateParametroSistemaRequest(
        @NotNull @Min(1) Integer horizonteSemanas,
        @NotBlank @Size(max = 20) String unidadTiempoDefecto,
        @NotBlank @Size(max = 10) String moneda
    ) {
    }

    public record SemanaLaboralResponse(Integer diasLaborables) {
    }

    public record CalendarioResponse(
        Long id,
        LocalDate fecha,
        boolean esLaborable,
        String motivoNoLaborable
    ) {
        public static CalendarioResponse from(CalendarioFabrica c) {
            return new CalendarioResponse(
                c.getId(),
                c.getFecha(),
                c.isEsLaborable(),
                c.getMotivoNoLaborable()
            );
        }
    }

    public record CreateCalendarioRequest(
        @NotNull LocalDate fecha,
        @NotNull Boolean esLaborable,
        @Size(max = 150) String motivoNoLaborable
    ) {
    }

    public record UpdateCalendarioRequest(
        @NotNull Boolean esLaborable,
        @Size(max = 150) String motivoNoLaborable
    ) {
    }

    public record UnidadMedidaResponse(
        Long id,
        String nombre,
        String simbolo
    ) {
        public static UnidadMedidaResponse from(UnidadMedida u) {
            return new UnidadMedidaResponse(
                u.getId(),
                u.getNombre(),
                u.getSimbolo()
            );
        }
    }

    public record CreateUnidadMedidaRequest(
        @NotBlank @Size(max = 50) String nombre,
        @NotBlank @Size(max = 10) String simbolo
    ) {
    }

    public record UpdateUnidadMedidaRequest(
        @NotBlank @Size(max = 50) String nombre,
        @NotBlank @Size(max = 10) String simbolo
    ) {
    }
}
