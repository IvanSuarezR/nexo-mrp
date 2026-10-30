package bo.edu.uagrm.nexomrp.auth;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
        @Override
        public String toString() {
            return "LoginRequest[email=" + email + ", password=[REDACTED]]";
        }
    }

    public record CurrentUserResponse(
            Long id,
            String fullName,
            String email,
            String nombre,
            String apellido,
            String telefono,
            boolean activo,
            Instant creadoEn,
            Set<String> roles,
            Set<String> modulos,
            bo.edu.uagrm.nexomrp.security.NivelUsuario nivel,
            String tema) {

        public static CurrentUserResponse from(Usuario user) {
            return from(user, Set.of());
        }

        public static CurrentUserResponse from(Usuario user, Set<String> modulos) {
            Set<String> roleNames = user.getRoles().stream()
                    .map(Rol::getNombre)
                    .collect(Collectors.toSet());
            return new CurrentUserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getNombre(),
                    user.getApellido(), user.getTelefono(), user.isActivo(), user.getCreadoEn(), roleNames,
                    modulos != null ? modulos : Set.of(), bo.edu.uagrm.nexomrp.security.NivelUsuario.de(user),
                    user.getTemaPreferido());
        }
    }

    /** Preferencias propias de cada persona; hoy, la apariencia (claro, oscuro, del sistema o de la empresa). */
    public record PreferenciasRequest(
            @NotBlank @jakarta.validation.constraints.Pattern(regexp = "EMPRESA|CLARO|OSCURO|SISTEMA",
                    message = "El tema debe ser EMPRESA, CLARO, OSCURO o SISTEMA.") String tema) {
    }

    /** Si el servidor puede enviar correos de recuperación; sin correo, el Admin genera el enlace. */
    public record RecuperacionEstadoResponse(boolean correoHabilitado) {
    }

    /** Enlace de un solo uso para que la persona defina una contraseña nueva. */
    public record EnlaceRecuperacionResponse(String enlace, Instant venceEn) {
        @Override
        public String toString() {
            return "EnlaceRecuperacionResponse[enlace=[REDACTED], venceEn=" + venceEn + "]";
        }
    }

    public record UpdateProfileRequest(
            @NotBlank @jakarta.validation.constraints.Size(max = 100) String nombre,
            @NotBlank @jakarta.validation.constraints.Size(max = 100) String apellido,
            @jakarta.validation.constraints.Size(max = 30) String telefono,
            @jakarta.validation.constraints.Size(min = 8, max = 100) String password,
            @jakarta.validation.constraints.Size(min = 8, max = 100) String passwordConfirmation) {
    }

    public record LoginResponse(String accessToken, String tokenType, Instant expiresAt, CurrentUserResponse user) {
        @Override
        public String toString() {
            return "LoginResponse[accessToken=[REDACTED], tokenType=" + tokenType
                    + ", expiresAt=" + expiresAt + ", user=" + user + "]";
        }
    }
    public record RequestPasswordRecovery(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Email
            @jakarta.validation.constraints.Size(max = 150) String email) {
    }

    public record ConfirmPasswordRecovery(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 128) String token,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(min = 8, max = 100)
            String nuevaPassword) {
        @Override
        public String toString() {
            return "ConfirmPasswordRecovery[token=[REDACTED], nuevaPassword=[REDACTED]]";
        }
    }
}
