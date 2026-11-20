package bo.edu.uagrm.nexomrp.notification;

import java.security.Principal;
import java.time.Instant;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionController {
    private final NotificacionService service;
    private final PushService pushService;
    private final UsuarioRepository usuarioRepository;

    public NotificacionController(NotificacionService service, PushService pushService,
            UsuarioRepository usuarioRepository) {
        this.service = service;
        this.pushService = pushService;
        this.usuarioRepository = usuarioRepository;
    }

    /**
     * HU-46: el teléfono se registra al iniciar sesión para recibir los avisos de esta cuenta. Cualquier cuenta puede
     * registrarlo, como en cualquier app; qué avisos le llegan lo deciden sus permisos (ver alertas y el tema).
     */
    @PostMapping("/dispositivos")
    @PreAuthorize("isAuthenticated()")
    public PushService.EstadoPush registrarDispositivo(Authentication auth,
            @Valid @RequestBody NotificacionDtos.DispositivoRequest request) {
        return pushService.registrar(resolverUsuarioId(auth), request.token(), request.plataforma());
    }

    /** Al cerrar sesión o apagar los avisos en el teléfono. El token va en el cuerpo, nunca en la dirección. */
    @PostMapping("/dispositivos/quitar")
    @PreAuthorize("isAuthenticated()")
    public PushService.EstadoPush quitarDispositivo(Authentication auth,
            @Valid @RequestBody NotificacionDtos.DispositivoRequest request) {
        return pushService.quitar(resolverUsuarioId(auth), request.token());
    }

    @GetMapping("/dispositivos")
    @PreAuthorize("isAuthenticated()")
    public PushService.EstadoPush estadoDispositivos(Authentication auth) {
        return pushService.estado(resolverUsuarioId(auth));
    }

    @PostMapping("/dispositivos/prueba")
    @PreAuthorize("isAuthenticated()")
    public PushService.PruebaPush probarDispositivos(Authentication auth) {
        return pushService.probar(resolverUsuarioId(auth));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_CONSULTAR')")
    public List<NotificacionDtos.NotificacionResponse> listar(Authentication auth,
            @RequestParam(required = false) TipoNotificacion tipo,
            @RequestParam(required = false) SeveridadNotificacion severidad,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant hasta,
            @RequestParam(defaultValue = "false") boolean soloNoLeidas) {
        return service.listar(resolverUsuarioId(auth), tipo, severidad, desde, hasta, soloNoLeidas);
    }

    @GetMapping("/resumen")
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_CONSULTAR')")
    public NotificacionDtos.ResumenResponse resumen(Authentication auth) {
        return service.resumen(resolverUsuarioId(auth));
    }

    @PatchMapping("/{id}/leer")
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_CONSULTAR')")
    public NotificacionDtos.NotificacionResponse marcarLeida(@PathVariable Long id, Authentication auth) {
        return service.marcarLeida(resolverUsuarioId(auth), id);
    }

    @PatchMapping("/leer-todas")
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_CONSULTAR')")
    public NotificacionDtos.ResumenResponse marcarTodasLeidas(Authentication auth) {
        return service.marcarTodasLeidas(resolverUsuarioId(auth));
    }

    @GetMapping("/preferencias")
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_CONSULTAR')")
    public List<NotificacionDtos.PreferenciaResponse> preferencias(Authentication auth) {
        return service.obtenerPreferencias(resolverUsuarioId(auth));
    }

    @PutMapping("/preferencias")
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_EDITAR')")
    public List<NotificacionDtos.PreferenciaResponse> actualizarPreferencias(
            Authentication auth, @Valid @RequestBody NotificacionDtos.ActualizarPreferenciasRequest request) {
        return service.actualizarPreferencias(resolverUsuarioId(auth), request);
    }

    private Long resolverUsuarioId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            Object userIdClaim = jwt.getClaim("userId");
            if (userIdClaim instanceof Number number) {
                return number.longValue();
            }
        }
        if (auth != null) {
            return usuarioRepository.findByEmailIgnoreCase(auth.getName())
                    .map(Usuario::getId)
                    .orElseThrow(() -> new NotFoundException("Usuario no encontrado: " + auth.getName()));
        }
        throw new IllegalStateException("Petición sin autenticación");
    }
}
