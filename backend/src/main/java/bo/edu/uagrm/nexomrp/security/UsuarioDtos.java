package bo.edu.uagrm.nexomrp.security;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

import bo.edu.uagrm.nexomrp.inventory.Almacen;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public final class UsuarioDtos {

    private UsuarioDtos() {
    }

    public record CreateUsuarioRequest(
        @NotBlank @Size(max = 100) String nombre,
        @NotBlank @Size(max = 100) String apellido,
        @NotBlank @Email @Size(max = 150) String email,
        @Size(max = 30) String telefono,
        @NotBlank @Size(min = 8, max = 100) String password,
        @NotBlank @Size(min = 8, max = 100) String passwordConfirmation,
        Set<Long> rolIds,
        Set<Long> almacenIds
    ) {
    }

    public record UpdateUsuarioRequest(
        @NotBlank @Size(max = 100) String nombre,
        @NotBlank @Size(max = 100) String apellido,
        @NotBlank @Email @Size(max = 150) String email,
        @Size(max = 30) String telefono,
        @Size(min = 8, max = 100) String password,
        @Size(min = 8, max = 100) String passwordConfirmation,
        Boolean activo,
        Set<Long> rolIds,
        Set<Long> almacenIds
    ) {
    }

    public record UpdateRolesRequest(@NotEmpty Set<Long> rolIds) {
    }

    public record UsuarioResponse(
        Long id,
        String nombre,
        String apellido,
        String email,
        String telefono,
        boolean activo,
        Set<String> roles,
        Set<Long> almacenIds,
        Instant creadoEn
    ) {
        public static UsuarioResponse from(Usuario usuario) {
            Set<String> roleNames = usuario.getRoles().stream()
                .map(Rol::getNombre)
                .collect(Collectors.toSet());
            return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getEmail(),
                usuario.getTelefono(),
                usuario.isActivo(),
                roleNames,
                usuario.getAlmacenes().stream().map(Almacen::getId).collect(Collectors.toSet()),
                usuario.getCreadoEn()
            );
        }
    }
}
