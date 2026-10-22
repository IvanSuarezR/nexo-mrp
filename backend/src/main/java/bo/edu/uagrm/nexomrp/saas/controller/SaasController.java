package bo.edu.uagrm.nexomrp.saas.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.auth.AuthDtos.LoginResponse;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.MiSuscripcionResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.PlanSuscripcionResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.RegistroEmpresaRequest;
import bo.edu.uagrm.nexomrp.saas.service.SaasService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/saas")
public class SaasController {

    private final SaasService saasService;

    public SaasController(SaasService saasService) {
        this.saasService = saasService;
    }

    @GetMapping("/planes")
    public List<PlanSuscripcionResponse> obtenerPlanes() {
        return saasService.obtenerPlanesDisponibles();
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResponse registrarEmpresa(@Valid @RequestBody RegistroEmpresaRequest request) {
        return saasService.registrarEmpresa(request);
    }

    @GetMapping("/mi-suscripcion")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public MiSuscripcionResponse obtenerMiSuscripcion() {
        Long tenantId = TenantContext.getTenantId();
        return saasService.obtenerMiSuscripcion(tenantId);
    }
}
