package bo.edu.uagrm.nexomrp.settings;

import java.time.Instant;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public final class TenantUiConfigDtos {

    private TenantUiConfigDtos() {
    }

    public record UpdateRequest(
            @NotBlank @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String colorPrimario,
            @NotBlank @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String colorSecundario,
            @NotBlank @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String colorAcento,
            @NotBlank @Pattern(regexp = "CLARO|OSCURO") String modoTema,
            @NotBlank @Pattern(regexp = "es|en") String idiomaDefecto,
            @NotBlank @Pattern(regexp = "LATERAL|SUPERIOR") String posicionMenu,
            boolean menuColapsado,
            @NotNull Map<@NotBlank String, @NotNull @Valid MenuPreference> itemsMenu) {
    }

    public record MenuPreference(@NotNull Boolean visible, @NotNull @Min(0) Integer orden) {
    }

    public record ConfigResponse(
            String colorPrimario,
            String colorSecundario,
            String colorAcento,
            String modoTema,
            String idiomaDefecto,
            String posicionMenu,
            boolean menuColapsado,
            Map<String, Object> itemsMenu,
            boolean logoDisponible,
            String logoUrl,
            Instant actualizadoEn,
            String actualizadoPor,
            /* Razón social de la empresa: la app móvil y la web la muestran junto al logo. */
            String nombreEmpresa) {
    }

    public record PublicConfigResponse(
            String colorPrimario,
            String colorSecundario,
            String colorAcento,
            String modoTema,
            String idiomaDefecto,
            boolean logoDisponible,
            String logoUrl) {
    }
}