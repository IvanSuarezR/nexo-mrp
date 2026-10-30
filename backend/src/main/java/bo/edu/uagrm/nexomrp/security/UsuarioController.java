package bo.edu.uagrm.nexomrp.security;

import java.net.URI;
import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import bo.edu.uagrm.nexomrp.auth.AuthDtos;
import bo.edu.uagrm.nexomrp.auth.PasswordRecoveryService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users")
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final PasswordRecoveryService passwordRecoveryService;

    public UsuarioController(UsuarioService usuarioService, PasswordRecoveryService passwordRecoveryService) {
        this.usuarioService = usuarioService;
        this.passwordRecoveryService = passwordRecoveryService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
    public List<UsuarioDtos.UsuarioResponse> listUsers() {
        return usuarioService.findAll();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
    public UsuarioDtos.UsuarioResponse getUser(@PathVariable Long id) {
        return usuarioService.findById(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
    public ResponseEntity<UsuarioDtos.UsuarioResponse> createUser(@Valid @RequestBody UsuarioDtos.CreateUsuarioRequest request) {
        UsuarioDtos.UsuarioResponse created = usuarioService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.id())
            .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
    public UsuarioDtos.UsuarioResponse updateUser(@PathVariable Long id,
            @Valid @RequestBody UsuarioDtos.UpdateUsuarioRequest request, Principal principal) {
        return usuarioService.update(id, request, principal.getName());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
    public ResponseEntity<Void> disableUser(@PathVariable Long id, Principal principal) {
        usuarioService.disable(id, principal.getName());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
    public UsuarioDtos.UsuarioResponse updateRoles(@PathVariable Long id,
            @Valid @RequestBody UsuarioDtos.UpdateRolesRequest request) {
        return usuarioService.updateRoles(id, request.rolIds());
    }

    /**
     * Enlace de un solo uso (30 minutos) para que la persona defina una contraseña nueva. Es la forma
     * de recuperar el acceso cuando el servidor no envía correos: el Admin lo entrega por un medio
     * seguro. Solo para cuentas que el usuario actual administra.
     */
    @PostMapping("/{id}/enlace-recuperacion")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
    public AuthDtos.EnlaceRecuperacionResponse enlaceRecuperacion(@PathVariable Long id,
            @RequestHeader(value = "Origin", required = false) String origen) {
        Long cuenta = usuarioService.cuentaGestionable(id);
        return passwordRecoveryService.generarEnlace(cuenta, passwordRecoveryService.urlRecuperacion(origen));
    }
}
