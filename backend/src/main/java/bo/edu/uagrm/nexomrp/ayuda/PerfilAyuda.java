package bo.edu.uagrm.nexomrp.ayuda;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/**
 * Lo que la persona puede hacer, con el mismo criterio que la API: el nivel, los permisos del token y
 * los módulos que el plan de su empresa tiene hoy.
 *
 * <p>Los roles llegan como {@code ROLE_*} y los permisos como {@code PERMISO_*}; se comparan sin el
 * prefijo y en mayúsculas, así un rol escrito distinto no hace creer que falta un permiso. El Admin
 * tiene todos los permisos de los módulos de su plan.
 */
public record PerfilAyuda(Nivel nivel, Set<String> roles, Set<String> permisos, Set<String> modulos) {

    public enum Nivel { SUPER_ADMIN, ADMIN, USUARIO }

    /** Por qué una tarea no está disponible. */
    public enum Bloqueo { NIVEL, PERMISO, PLAN }

    public static PerfilAyuda de(Authentication autenticacion, Collection<String> modulosEmpresa) {
        Set<String> autoridades = autenticacion == null
                ? Set.of()
                : autenticacion.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .map(a -> a.toUpperCase(Locale.ROOT))
                        .collect(Collectors.toSet());
        Set<String> roles = autoridades.stream()
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .collect(Collectors.toSet());
        Set<String> permisos = autoridades.stream()
                .filter(a -> a.startsWith("PERMISO_"))
                .map(a -> a.substring("PERMISO_".length()))
                .collect(Collectors.toSet());
        Nivel nivel = roles.contains("SUPER_ADMIN") ? Nivel.SUPER_ADMIN
                : roles.contains("ADMINISTRADOR") ? Nivel.ADMIN : Nivel.USUARIO;
        Set<String> modulos = modulosEmpresa == null ? Set.of()
                : modulosEmpresa.stream().map(m -> m.toUpperCase(Locale.ROOT)).collect(Collectors.toSet());
        return new PerfilAyuda(nivel, roles, permisos, modulos);
    }

    public boolean esSuperAdmin() {
        return nivel == Nivel.SUPER_ADMIN;
    }

    public boolean esAdmin() {
        return nivel == Nivel.ADMIN;
    }

    /** null si la tarea está disponible; si no, el primer motivo que lo impide. */
    public Bloqueo bloqueo(TemaAyuda tema) {
        boolean nivelValido = switch (tema.alcance() == null ? "empresa" : tema.alcance()) {
            case "todos" -> true;
            case "plataforma" -> esSuperAdmin();
            case "gestion" -> esSuperAdmin() || esAdmin();
            case "admin" -> esAdmin();
            default -> !esSuperAdmin();
        };
        if (!nivelValido) {
            return Bloqueo.NIVEL;
        }
        if (!esSuperAdmin() && tema.modulo() != null && !modulos.contains(tema.modulo().toUpperCase(Locale.ROOT))) {
            return Bloqueo.PLAN;
        }
        if (!esAdmin() && tema.permisos() != null
                && !tema.permisos().stream().allMatch(p -> permisos.contains(p.toUpperCase(Locale.ROOT)))) {
            return Bloqueo.PERMISO;
        }
        return null;
    }

    public boolean puede(TemaAyuda tema) {
        return bloqueo(tema) == null;
    }

    /**
     * La tarea es del otro lado: de la plataforma para alguien de una empresa, o del trabajo dentro de las
     * empresas para el Super Admin. Quien pregunta casi siempre habla de su propio lado.
     */
    public boolean esDeOtroAmbito(TemaAyuda tema) {
        String alcance = tema.alcance() == null ? "empresa" : tema.alcance();
        return esSuperAdmin() ? "empresa".equals(alcance) || "admin".equals(alcance) : "plataforma".equals(alcance);
    }

    public String etiquetaNivel() {
        return switch (nivel) {
            case SUPER_ADMIN -> "Super Admin de la plataforma";
            case ADMIN -> "Admin de la empresa";
            default -> "usuario de la empresa";
        };
    }
}
