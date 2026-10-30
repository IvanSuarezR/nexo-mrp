package bo.edu.uagrm.nexomrp.auth;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;

import bo.edu.uagrm.nexomrp.auth.AuthDtos.CurrentUserResponse;
import bo.edu.uagrm.nexomrp.auth.AuthDtos.LoginRequest;
import bo.edu.uagrm.nexomrp.auth.AuthDtos.LoginResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    CurrentUserResponse currentUser(Principal principal) {
        return authService.currentUser(principal.getName());
    }

    @PutMapping("/me")
    CurrentUserResponse updateCurrentUser(@Valid @RequestBody AuthDtos.UpdateProfileRequest request,
            Principal principal) {
        return authService.updateCurrentUser(principal.getName(), request);
    }

    /** Apariencia propia (claro, oscuro, del sistema o la de la empresa); la puede cambiar cualquiera. */
    @PutMapping("/me/preferencias")
    CurrentUserResponse actualizarPreferencias(@Valid @RequestBody AuthDtos.PreferenciasRequest request,
            Principal principal) {
        return authService.actualizarPreferencias(principal.getName(), request);
    }

    /** Pública: la pantalla de recuperación explica qué pasa según haya correo o no. */
    @GetMapping("/recuperacion")
    AuthDtos.RecuperacionEstadoResponse estadoRecuperacion() {
        return authService.estadoRecuperacion();
    }

    @PostMapping("/refresh")
    LoginResponse refresh(Principal principal) {
        return authService.refresh(principal.getName());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@AuthenticationPrincipal Jwt jwt) {
        authService.logout(jwt);
    }
    @PostMapping("/recuperar-password")
    @ResponseStatus(HttpStatus.OK)
    public java.util.Map<String, String> solicitarRecuperacion(
            @Valid @RequestBody AuthDtos.RequestPasswordRecovery request) {
        authService.solicitarRecuperacion(request);
        return java.util.Map.of("message", "Si la cuenta existe, recibirás instrucciones para restablecer la contraseña.");
    }

    @PostMapping("/confirmar-recuperacion")
    @ResponseStatus(HttpStatus.OK)
    public java.util.Map<String, String> confirmarRecuperacion(
            @Valid @RequestBody AuthDtos.ConfirmPasswordRecovery request) {
        authService.confirmarRecuperacion(request);
        return java.util.Map.of("message", "La contraseña fue actualizada. Inicia sesión nuevamente.");
    }
}
