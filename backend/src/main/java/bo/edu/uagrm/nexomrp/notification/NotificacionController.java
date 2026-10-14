package bo.edu.uagrm.nexomrp.notification;

import java.security.Principal;
import java.time.Instant;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionController {
    private final NotificacionService service;

    public NotificacionController(NotificacionService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_CONSULTAR')")
    public List<NotificacionDtos.NotificacionResponse> listar(Principal principal,
            @RequestParam(required = false) TipoNotificacion tipo,
            @RequestParam(required = false) SeveridadNotificacion severidad,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant hasta,
            @RequestParam(defaultValue = "false") boolean soloNoLeidas) {
        return service.listar(principal.getName(), tipo, severidad, desde, hasta, soloNoLeidas);
    }

    @GetMapping("/resumen")
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_CONSULTAR')")
    public NotificacionDtos.ResumenResponse resumen(Principal principal) {
        return service.resumen(principal.getName());
    }

    @PatchMapping("/{id}/leer")
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_CONSULTAR')")
    public NotificacionDtos.NotificacionResponse marcarLeida(@PathVariable Long id, Principal principal) {
        return service.marcarLeida(principal.getName(), id);
    }

    @PatchMapping("/leer-todas")
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_CONSULTAR')")
    public NotificacionDtos.ResumenResponse marcarTodasLeidas(Principal principal) {
        return service.marcarTodasLeidas(principal.getName());
    }

    @GetMapping("/preferencias")
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_CONSULTAR')")
    public List<NotificacionDtos.PreferenciaResponse> preferencias(Principal principal) {
        return service.obtenerPreferencias(principal.getName());
    }

    @PutMapping("/preferencias")
    @PreAuthorize("hasAuthority('PERMISO_NOTIFICACIONES_EDITAR')")
    public List<NotificacionDtos.PreferenciaResponse> actualizarPreferencias(
            Principal principal, @Valid @RequestBody NotificacionDtos.ActualizarPreferenciasRequest request) {
        return service.actualizarPreferencias(principal.getName(), request);
    }
}
