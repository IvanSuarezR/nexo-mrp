package bo.edu.uagrm.nexomrp.saas.controller;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.auth.AuthDtos.EnlaceRecuperacionResponse;
import bo.edu.uagrm.nexomrp.auth.PasswordRecoveryService;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.CambiarEstadoMiembroRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.ModificarSuscripcionRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.TenantDetalleResponse;
import bo.edu.uagrm.nexomrp.saas.service.SaasService;
import bo.edu.uagrm.nexomrp.security.UsuarioDtos.UsuarioResponse;
import bo.edu.uagrm.nexomrp.security.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * Consola del Super Admin sobre cada empresa cliente: su ficha y suscripción, sus miembros y las
 * acciones para administrar a sus Admin. No expone datos operativos (artículos, inventario, pedidos).
 * Cada acción queda en la bitácora de la plataforma.
 */
@RestController
@RequestMapping("/api/saas/superadmin/tenants/{idEmpresa}")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminEmpresaController {

    private static final Logger LOGGER = LoggerFactory.getLogger(SuperAdminEmpresaController.class);

    private final SaasService saasService;
    private final UsuarioService usuarioService;
    private final PasswordRecoveryService passwordRecoveryService;

    public SuperAdminEmpresaController(SaasService saasService, UsuarioService usuarioService,
            PasswordRecoveryService passwordRecoveryService) {
        this.saasService = saasService;
        this.usuarioService = usuarioService;
        this.passwordRecoveryService = passwordRecoveryService;
    }

    @GetMapping
    public TenantDetalleResponse detalle(@PathVariable Long idEmpresa) {
        return saasService.obtenerDetalleTenant(idEmpresa);
    }

    @PutMapping("/suscripcion")
    public TenantDetalleResponse modificarSuscripcion(@PathVariable Long idEmpresa,
            @Valid @RequestBody ModificarSuscripcionRequest request, HttpServletRequest httpRequest) {
        return saasService.modificarSuscripcion(idEmpresa, request, ipOrigen(httpRequest));
    }

    @GetMapping("/miembros")
    public List<UsuarioResponse> miembros(@PathVariable Long idEmpresa) {
        saasService.obtenerDetalleTenant(idEmpresa);
        return usuarioService.miembrosDeEmpresa(idEmpresa);
    }

    @PatchMapping("/miembros/{idUsuario}/estado")
    public UsuarioResponse cambiarEstadoMiembro(@PathVariable Long idEmpresa, @PathVariable Long idUsuario,
            @Valid @RequestBody CambiarEstadoMiembroRequest request) {
        UsuarioResponse cuenta = usuarioService.cambiarEstadoMiembro(idEmpresa, idUsuario, request.activo());
        LOGGER.info("Cuenta {} de la empresa {} {} por la plataforma. Motivo: {}", idUsuario, idEmpresa,
                request.activo() ? "activada" : "desactivada", request.motivo().trim());
        return cuenta;
    }

    /** Enlace de un solo uso para que un miembro (por ejemplo, el Admin) recupere el acceso. */
    @PostMapping("/miembros/{idUsuario}/enlace-recuperacion")
    public EnlaceRecuperacionResponse enlaceRecuperacion(@PathVariable Long idEmpresa,
            @PathVariable Long idUsuario, @RequestHeader(value = "Origin", required = false) String origen) {
        Long cuenta = usuarioService.cuentaDeEmpresa(idEmpresa, idUsuario);
        return passwordRecoveryService.generarEnlace(cuenta, passwordRecoveryService.urlRecuperacion(origen));
    }

    private static String ipOrigen(HttpServletRequest request) {
        String reenviada = request.getHeader("X-Forwarded-For");
        if (reenviada != null && !reenviada.isBlank()) {
            return reenviada.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
