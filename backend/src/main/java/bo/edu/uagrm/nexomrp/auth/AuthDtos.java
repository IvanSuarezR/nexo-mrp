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
    }

    public record CurrentUserResponse(Long id, String fullName, String email, Set<String> roles) {
        public static CurrentUserResponse from(Usuario user) {
            Set<String> roleNames = user.getRoles().stream()
                    .map(Rol::getNombre)
                    .collect(Collectors.toSet());
            return new CurrentUserResponse(user.getId(), user.getFullName(), user.getEmail(), roleNames);
        }
    }

    public record LoginResponse(String accessToken, String tokenType, Instant expiresAt, CurrentUserResponse user) {
    }
}
