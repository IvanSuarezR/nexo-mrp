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
            Set<String> modulos) {

        public CurrentUserResponse(
                Long id, String fullName, String email, String nombre, String apellido,
                String telefono, boolean activo, Instant creadoEn, Set<String> roles) {
            this(id, fullName, email, nombre, apellido, telefono, activo, creadoEn, roles, Set.of());
        }

        public static CurrentUserResponse from(Usuario user) {
            return from(user, Set.of());
        }

        public static CurrentUserResponse from(Usuario user, Set<String> modulos) {
            Set<String> roleNames = user.getRoles().stream()
                    .map(Rol::getNombre)
                    .collect(Collectors.toSet());
            return new CurrentUserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getNombre(),
                    user.getApellido(), user.getTelefono(), user.isActivo(), user.getCreadoEn(), roleNames,
                    modulos != null ? modulos : Set.of());
        }
    }

    public record UpdateProfileRequest(
            @NotBlank @jakarta.validation.constraints.Size(max = 100) String nombre,
            @NotBlank @jakarta.validation.constraints.Size(max = 100) String apellido,
            @jakarta.validation.constraints.Size(max = 30) String telefono,
            @jakarta.validation.constraints.Size(max = 100) String currentPassword,
            @jakarta.validation.constraints.Size(min = 8, max = 100) String password,
            @jakarta.validation.constraints.Size(min = 8, max = 100) String passwordConfirmation) {
    }

    public record UpdateProfileResponse(
            CurrentUserResponse user,
            String accessToken,
            String tokenType,
            Instant expiresAt) {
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
        @Override
        public String toString() { return "RequestPasswordRecovery[email=[REDACTED]]"; }
    }

    public record ConfirmPasswordRecovery(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Email
            @jakarta.validation.constraints.Size(max = 150) String email,
            String codigo,
            String nuevaPassword) {
        @Override
        public String toString() {
            return "ConfirmPasswordRecovery[email=[REDACTED], codigo=[REDACTED], nuevaPassword=[REDACTED]]";
        }
    }
}
