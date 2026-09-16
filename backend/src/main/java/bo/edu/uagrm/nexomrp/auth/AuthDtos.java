package bo.edu.uagrm.nexomrp.auth;

import java.time.Instant;
import java.util.UUID;

import bo.edu.uagrm.nexomrp.user.UserAccount;
import bo.edu.uagrm.nexomrp.user.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record CurrentUserResponse(UUID id, String fullName, String email, UserRole role) {
        public static CurrentUserResponse from(UserAccount user) {
            return new CurrentUserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole());
        }
    }

    public record LoginResponse(String accessToken, String tokenType, Instant expiresAt, CurrentUserResponse user) {
    }
}

