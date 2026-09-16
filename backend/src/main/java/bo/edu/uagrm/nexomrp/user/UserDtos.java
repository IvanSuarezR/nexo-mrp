package bo.edu.uagrm.nexomrp.user;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class UserDtos {

    private UserDtos() {
    }

    public record CreateUserRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 180) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotNull UserRole role) {
    }

    public record UpdateUserRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotNull UserRole role,
            @NotNull Boolean enabled) {
    }

    public record UserResponse(
            UUID id,
            String fullName,
            String email,
            UserRole role,
            boolean enabled,
            Instant createdAt,
            Instant updatedAt) {

        public static UserResponse from(UserAccount user) {
            return new UserResponse(
                    user.getId(), user.getFullName(), user.getEmail(), user.getRole(), user.isEnabled(),
                    user.getCreatedAt(), user.getUpdatedAt());
        }
    }
}

