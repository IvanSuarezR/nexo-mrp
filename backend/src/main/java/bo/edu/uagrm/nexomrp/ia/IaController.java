package bo.edu.uagrm.nexomrp.ia;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** IA de planificación (HU-34 a HU-36). El plan debe incluir el módulo REPORTES_IA (Avanzado). */
@RestController
@RequestMapping("/api/ia")
public class IaController {

    private final IaService service;

    public IaController(IaService service) {
        this.service = service;
    }

    @GetMapping("/pronostico")
    @PreAuthorize("hasAuthority('PERMISO_MPS_CONSULTAR')")
    public IaService.PronosticoResponse pronostico(@RequestParam(required = false) Long articuloId,
            @RequestParam(defaultValue = "8") int semanas) {
        return service.pronosticar(articuloId, semanas);
    }

    /** Sp3-38: lleva el pronóstico al plan maestro como propuesta. */
    @PostMapping("/pronostico/aplicar")
    @PreAuthorize("hasAuthority('PERMISO_MPS_EDITAR')")
    public java.util.Map<String, Integer> aplicar(@RequestBody IaService.AplicarRequest request) {
        return java.util.Map.of("semanas", service.aplicar(request));
    }

    @GetMapping("/parametros")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CONSULTAR')")
    public List<IaService.SugerenciaResponse> sugerencias() {
        return service.sugerenciasPendientes();
    }

    @PostMapping("/parametros/calcular")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_EDITAR')")
    public List<IaService.SugerenciaResponse> calcular() {
        return service.calcularSugerencias();
    }

    @PostMapping("/parametros/{id}/aceptar")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_EDITAR')")
    public IaService.SugerenciaResponse aceptar(@PathVariable Long id, Authentication auth) {
        return service.aceptar(id, auth.getName());
    }

    @PostMapping("/parametros/{id}/descartar")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_EDITAR')")
    public IaService.SugerenciaResponse descartar(@PathVariable Long id, Authentication auth) {
        return service.descartar(id, auth.getName());
    }

    @GetMapping("/anomalias")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public List<IaService.AnomaliaResponse> anomalias() {
        return service.anomalias();
    }

    @PostMapping("/anomalias/detectar")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public IaService.DeteccionResponse detectar() {
        return service.detectar();
    }

    @PostMapping("/anomalias/{id}/revisada")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public IaService.AnomaliaResponse revisada(@PathVariable Long id) {
        return service.marcarRevisada(id);
    }
}
