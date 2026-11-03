package bo.edu.uagrm.nexomrp.settings;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.service.SaasService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class SettingsController {

    private final SettingsService settingsService;
    private final SaasService saasService;

    public SettingsController(SettingsService settingsService, SaasService saasService) {
        this.settingsService = settingsService;
        this.saasService = saasService;
    }

    // --- Parámetros de Sistema ---
    @GetMapping("/configuracion")
    @PreAuthorize("hasAuthority('PERMISO_PARAMETROS_SISTEMA_CONSULTAR')")
    public SettingsDtos.ParametroSistemaResponse getConfiguracion() {
        return settingsService.getConfiguracion();
    }

    @PutMapping("/configuracion")
    @PreAuthorize("hasAuthority('PERMISO_PARAMETROS_SISTEMA_EDITAR')")
    public SettingsDtos.ParametroSistemaResponse updateConfiguracion(
            @Valid @RequestBody SettingsDtos.UpdateParametroSistemaRequest request) {
        return settingsService.updateConfiguracion(request);
    }

    // --- Calendario de Fábrica ---
    /** {@code diasLaborables} es null si la empresa no llenó el cuestionario de registro. */
    @GetMapping("/configuracion/calendario/semana-laboral")
    @PreAuthorize("hasAuthority('PERMISO_PARAMETROS_SISTEMA_CONSULTAR')")
    public SettingsDtos.SemanaLaboralResponse getSemanaLaboral() {
        return new SettingsDtos.SemanaLaboralResponse(
                saasService.diasLaborablesPorSemana(TenantContext.requireTenantId()).orElse(null));
    }

    @GetMapping("/configuracion/calendario")
    @PreAuthorize("hasAuthority('PERMISO_PARAMETROS_SISTEMA_CONSULTAR')")
    public List<SettingsDtos.CalendarioResponse> listCalendario(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return settingsService.listCalendario(desde, hasta);
    }

    @PostMapping("/configuracion/calendario")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_PARAMETROS_SISTEMA_CREAR')")
    public SettingsDtos.CalendarioResponse createDiaCalendario(
            @Valid @RequestBody SettingsDtos.CreateCalendarioRequest request) {
        return settingsService.createDiaCalendario(request);
    }

    @PutMapping("/configuracion/calendario/{id}")
    @PreAuthorize("hasAuthority('PERMISO_PARAMETROS_SISTEMA_EDITAR')")
    public SettingsDtos.CalendarioResponse updateDiaCalendario(
            @PathVariable Long id,
            @Valid @RequestBody SettingsDtos.UpdateCalendarioRequest request) {
        return settingsService.updateDiaCalendario(id, request);
    }

    @DeleteMapping("/configuracion/calendario/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('PERMISO_PARAMETROS_SISTEMA_EDITAR')")
    public void deleteDiaCalendario(@PathVariable Long id) {
        settingsService.deleteDiaCalendario(id);
    }

    // --- Unidades de Medida ---
    @GetMapping("/unidades-medida")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CONSULTAR')")
    public List<SettingsDtos.UnidadMedidaResponse> listUnidadesMedida() {
        return settingsService.listUnidadesMedida();
    }

    @PostMapping("/unidades-medida")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CREAR')")
    public SettingsDtos.UnidadMedidaResponse createUnidadMedida(
            @Valid @RequestBody SettingsDtos.CreateUnidadMedidaRequest request) {
        return settingsService.createUnidadMedida(request);
    }

    @PutMapping("/unidades-medida/{id}")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_EDITAR')")
    public SettingsDtos.UnidadMedidaResponse updateUnidadMedida(
            @PathVariable Long id,
            @Valid @RequestBody SettingsDtos.UpdateUnidadMedidaRequest request) {
        return settingsService.updateUnidadMedida(id, request);
    }
}
