package bo.edu.uagrm.nexomrp.saas.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.notification.AvisosPlataforma;
import bo.edu.uagrm.nexomrp.notification.NotificacionDtos;
import bo.edu.uagrm.nexomrp.notification.PushService;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import jakarta.validation.Valid;

/**
 * HU-46: el teléfono del Super Admin, que recibe los avisos de la plataforma (pagos por verificar y empresas nuevas).
 * Las cuentas de una empresa usan {@code /api/notificaciones/dispositivos}.
 */
@RestController
@RequestMapping("/api/saas/superadmin/dispositivos")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class PlataformaDispositivosController {

    private final PushService pushService;
    private final UsuarioRepository usuarioRepository;

    public PlataformaDispositivosController(PushService pushService, UsuarioRepository usuarioRepository) {
        this.pushService = pushService;
        this.usuarioRepository = usuarioRepository;
    }

    @PostMapping
    public PushService.EstadoPush registrar(Authentication auth,
            @Valid @RequestBody NotificacionDtos.DispositivoRequest request) {
        return pushService.registrarPlataforma(usuarioId(auth), request.token(), request.plataforma());
    }

    @PostMapping("/quitar")
    public PushService.EstadoPush quitar(Authentication auth,
            @Valid @RequestBody NotificacionDtos.DispositivoRequest request) {
        return pushService.quitar(usuarioId(auth), request.token());
    }

    @GetMapping
    public PushService.EstadoPush estado(Authentication auth) {
        return pushService.estado(usuarioId(auth));
    }

    @PostMapping("/prueba")
    public PushService.PruebaPush probar(Authentication auth) {
        return pushService.probar(usuarioId(auth),
                "Si lo ves, este teléfono recibe los pagos por verificar y las empresas nuevas.",
                AvisosPlataforma.RUTA_PAGOS);
    }

    private Long usuarioId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt && jwt.getClaim("userId") instanceof Number id) {
            return id.longValue();
        }
        return usuarioRepository.findByEmailIgnoreCase(auth == null ? "" : auth.getName())
                .orElseThrow(() -> new NotFoundException("Cuenta no encontrada."))
                .getId();
    }
}
