package bo.edu.uagrm.nexomrp.security;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public final class RolDtos {

    private RolDtos() {
    }

    public record PermisoResponse(Long id, String modulo, String accion, String authority) {
        static PermisoResponse from(Permiso permiso) {
            return new PermisoResponse(
                    permiso.getId(),
                    permiso.getModulo(),
                    permiso.getAccion(),
                    permiso.getAuthorityName());
        }
    }

    public record RolResponse(Long id, String nombre, List<PermisoResponse> permisos) {
        static RolResponse from(Rol rol) {
            List<PermisoResponse> permisos = rol.getPermisos().stream()
                    .map(PermisoResponse::from)
                    .sorted(Comparator.comparing(PermisoResponse::modulo)
                            .thenComparing(PermisoResponse::accion))
                    .toList();
            return new RolResponse(rol.getId(), rol.getNombre(), permisos);
        }
    }

    public record UpsertRolRequest(
            @NotBlank @Size(max = 50) String nombre,
            @NotEmpty Set<Long> permisoIds) {
    }
}
