package bo.edu.uagrm.nexomrp.respaldos;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public final class RespaldoDtos {

    private RespaldoDtos() {
    }

    public record ModuloResponse(String codigo, String nombre, String descripcion) {
    }

    /** Sin módulos (o vacío) se respaldan todos. */
    public record GenerarRequest(List<ModuloRespaldo> modulos) {
    }

    /**
     * @param modo {@code COMPLETA} reemplaza todos los datos por los del respaldo (requiere un respaldo
     *             de todos los módulos); {@code MODULOS} devuelve los registros de los módulos elegidos a
     *             su estado guardado y conserva lo creado después (la configuración queda igual al respaldo).
     */
    public record RestaurarRequest(
            @NotBlank @Pattern(regexp = "COMPLETA|MODULOS", message = "El modo debe ser COMPLETA o MODULOS")
            String modo,
            List<ModuloRespaldo> modulos) {
    }

    public record RespaldoResponse(
            Long id,
            String tipo,
            Instant creadoEn,
            List<String> modulos,
            long tamanoBytes,
            int registros,
            String creadoPor,
            String checksum,
            String estado) {

        static RespaldoResponse from(RespaldoEmpresa r) {
            return new RespaldoResponse(r.getId(), r.getTipo(), r.getCreadoEn(), Arrays.asList(r.getModulos().split(",")),
                    r.getTamanoBytes(), r.getRegistros(), r.getCreadoPor(), r.getChecksum(), r.getEstado());
        }
    }

    public record RestauracionResponse(
            String modo,
            List<String> modulos,
            Map<String, Integer> filasPorModulo,
            int totalFilas,
            long duracionMs) {
    }

    /**
     * @param disponible {@code false} si el plan de la empresa no incluye respaldos automáticos.
     */
    public record ProgramacionResponse(
            boolean disponible,
            boolean activo,
            String frecuencia,
            int hora,
            int retener,
            Instant ultimoRespaldo) {
    }

    public record ProgramacionRequest(
            boolean activo,
            @NotBlank @Pattern(regexp = "DIARIA|SEMANAL", message = "La frecuencia debe ser DIARIA o SEMANAL")
            String frecuencia,
            @Min(0) @Max(23) int hora,
            @Min(1) @Max(60) int retener) {
    }
}
