package bo.edu.uagrm.nexomrp.saas.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.auth.AuthDtos.LoginResponse;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.PlataformaPublica;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.MiSuscripcionResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.CrearPaymentIntentRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.CambiarEstadoTenantRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.InfoPagoQrResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.PaymentIntentResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.PlanSuscripcionResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.RechazarPagoRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.RegistroEmpresaRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.StripeConfigResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.TenantResumenDto;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.UpgradePlanRequest;
import bo.edu.uagrm.nexomrp.saas.service.AjustesPlataformaService;
import bo.edu.uagrm.nexomrp.saas.service.SaasService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/saas")
public class SaasController {

    private final SaasService saasService;
    private final AjustesPlataformaService ajustes;

    public SaasController(SaasService saasService, AjustesPlataformaService ajustes) {
        this.saasService = saasService;
        this.ajustes = ajustes;
    }

    /** Aviso de la plataforma, si el registro está abierto y el correo de soporte: lo ve cualquiera. */
    @GetMapping("/plataforma")
    public PlataformaPublica plataforma() {
        return ajustes.publica();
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
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
    public MiSuscripcionResponse obtenerMiSuscripcion() {
        Long tenantId = TenantContext.getTenantId();
        return saasService.obtenerMiSuscripcion(tenantId);
    }

    @GetMapping("/mis-modulos")
    public List<String> obtenerMisModulos() {
        Long tenantId = TenantContext.getTenantId();
        return saasService.obtenerModulosPorEmpresa(tenantId);
    }

    @GetMapping("/mi-onboarding")
    public bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.CuestionarioOnboardingResponse obtenerMiOnboarding() {
        Long tenantId = TenantContext.getTenantId();
        return saasService.obtenerCuestionarioOnboarding(tenantId).orElse(null);
    }

    @PostMapping("/pagos/crear-intent")
    public PaymentIntentResponse crearPaymentIntent(@Valid @RequestBody CrearPaymentIntentRequest request) {
        return saasService.crearPaymentIntent(request);
    }

    @GetMapping("/pagos/config")
    public StripeConfigResponse obtenerConfiguracionPago() {
        return saasService.obtenerConfiguracionPago();
    }

    @GetMapping("/pagos/info-qr")
    public InfoPagoQrResponse obtenerInfoPagoQr(
            @RequestParam Long planId,
            @RequestParam String periodo,
            @RequestParam(required = false) String nit) {
        return saasService.obtenerInfoPagoQr(planId, periodo, nit);
    }

    @PostMapping("/upgrade")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
    public MiSuscripcionResponse actualizarPlan(@Valid @RequestBody UpgradePlanRequest request) {
        return saasService.actualizarPlan(request);
    }

    @GetMapping("/superadmin/tenants")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public List<TenantResumenDto> listarTenantsSuperAdmin() {
        return saasService.listarTenantsSuperAdmin();
    }

    @PatchMapping("/superadmin/tenants/{idEmpresa}/estado")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarEstadoTenant(
            @PathVariable Long idEmpresa,
            @Valid @RequestBody CambiarEstadoTenantRequest request) {
        saasService.cambiarEstadoTenant(idEmpresa, request);
    }

    @PatchMapping("/superadmin/tenants/{idEmpresa}/aprobar-pago")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void aprobarPago(@PathVariable Long idEmpresa, HttpServletRequest request) {
        saasService.aprobarPago(idEmpresa, ipOrigen(request));
    }

    @PatchMapping("/superadmin/tenants/{idEmpresa}/rechazar-pago")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rechazarPago(
            @PathVariable Long idEmpresa,
            @Valid @RequestBody RechazarPagoRequest body,
            HttpServletRequest request) {
        saasService.rechazarPago(idEmpresa, body.motivo(), ipOrigen(request));
    }

    private String ipOrigen(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
