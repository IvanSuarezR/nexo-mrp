package bo.edu.uagrm.nexomrp.saas.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.AjustesPlataforma;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.AjustesResponse;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.CrearEmpresaRequest;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.EditarEmpresaRequest;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.GuardarPlanRequest;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.ModuloPlanResponse;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.MovimientoPago;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.PlanAdminResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.TenantDetalleResponse;
import bo.edu.uagrm.nexomrp.saas.service.AjustesPlataformaService;
import bo.edu.uagrm.nexomrp.saas.service.PlanAdminService;
import bo.edu.uagrm.nexomrp.saas.service.SaasService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/** Lo configurable de la plataforma: planes, ajustes, pagos y altas de empresas. Solo el Super Admin. */
@RestController
@RequestMapping("/api/saas/superadmin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class PlataformaController {

    private final PlanAdminService planes;
    private final AjustesPlataformaService ajustes;
    private final SaasService saasService;

    public PlataformaController(PlanAdminService planes, AjustesPlataformaService ajustes, SaasService saasService) {
        this.planes = planes;
        this.ajustes = ajustes;
        this.saasService = saasService;
    }

    @GetMapping("/planes")
    public List<PlanAdminResponse> planes() {
        return planes.listar();
    }

    @GetMapping("/planes/modulos")
    public List<ModuloPlanResponse> modulos() {
        return planes.modulos();
    }

    @PostMapping("/planes")
    @ResponseStatus(HttpStatus.CREATED)
    public PlanAdminResponse crearPlan(@Valid @RequestBody GuardarPlanRequest request) {
        return planes.crear(request);
    }

    @PutMapping("/planes/{id}")
    public PlanAdminResponse actualizarPlan(@PathVariable Long id, @Valid @RequestBody GuardarPlanRequest request) {
        return planes.actualizar(id, request);
    }

    @GetMapping("/ajustes")
    public AjustesResponse ajustes() {
        return ajustes.leer();
    }

    @PutMapping("/ajustes")
    public AjustesResponse guardarAjustes(@Valid @RequestBody AjustesPlataforma request, Principal principal) {
        return ajustes.guardar(request, principal.getName());
    }

    @GetMapping("/pagos")
    public List<MovimientoPago> pagos() {
        return saasService.movimientosDePago();
    }

    @PostMapping("/empresas")
    @ResponseStatus(HttpStatus.CREATED)
    public TenantDetalleResponse crearEmpresa(@Valid @RequestBody CrearEmpresaRequest request, HttpServletRequest http) {
        return saasService.crearEmpresaDesdePlataforma(request, ipOrigen(http));
    }

    @PutMapping("/empresas/{idEmpresa}")
    public TenantDetalleResponse editarEmpresa(@PathVariable Long idEmpresa,
            @Valid @RequestBody EditarEmpresaRequest request) {
        return saasService.editarEmpresa(idEmpresa, request);
    }

    private static String ipOrigen(HttpServletRequest request) {
        String reenviada = request.getHeader("X-Forwarded-For");
        return reenviada != null && !reenviada.isBlank() ? reenviada.split(",")[0].trim() : request.getRemoteAddr();
    }
}
