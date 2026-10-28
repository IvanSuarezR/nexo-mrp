package bo.edu.uagrm.nexomrp.security;

import java.util.HashSet;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Garantiza que los roles base del sistema y su catálogo de permisos existan.
 * El nombre del rol coincide con lo que esperan {@code JwtTokenService} (claim {@code roles})
 * y {@code SecurityConfig} ({@code hasRole} / {@code hasAuthority}).
 */
@Service
public class RolBaseService {

    public static final String ADMINISTRADOR = "ADMINISTRADOR";
    public static final String SUPER_ADMIN = "SUPER_ADMIN";

    public static final List<String> ROLES_BASE = List.of(
            ADMINISTRADOR, SUPER_ADMIN, "PLANIFICADOR", "COMPRADOR", "ALMACENERO", "JEFE_PRODUCCION");

    public static final List<String[]> PERMISOS_CATALOGO = List.of(
            // Seguridad / Usuarios
            new String[]{"SEGURIDAD", "CONSULTAR"},
            new String[]{"SEGURIDAD", "CREAR"},
            new String[]{"SEGURIDAD", "EDITAR"},
            new String[]{"SEGURIDAD", "DESACTIVAR"},
            new String[]{"USUARIOS", "LEER"},
            new String[]{"USUARIOS", "CREAR"},
            new String[]{"USUARIOS", "EDITAR"},
            new String[]{"USUARIOS", "ELIMINAR"},
            new String[]{"USUARIOS", "CONSULTAR"},
            new String[]{"USUARIOS", "DESACTIVAR"},

            // Parámetros del sistema
            new String[]{"PARAMETROS_SISTEMA", "CONSULTAR"},
            new String[]{"PARAMETROS_SISTEMA", "CREAR"},
            new String[]{"PARAMETROS_SISTEMA", "EDITAR"},
            new String[]{"PARAMETROS", "LEER"},
            new String[]{"PARAMETROS", "EDITAR"},
            new String[]{"PARAMETROS", "CONSULTAR"},

            // Artículos
            new String[]{"ARTICULOS", "CONSULTAR"},
            new String[]{"ARTICULOS", "CREAR"},
            new String[]{"ARTICULOS", "EDITAR"},
            new String[]{"ARTICULOS", "DESACTIVAR"},
            new String[]{"ARTICULOS", "LEER"},
            new String[]{"ARTICULOS", "ELIMINAR"},

            // BOM (Estructuras de Producto)
            new String[]{"BOM", "CONSULTAR"},
            new String[]{"BOM", "CREAR"},
            new String[]{"BOM", "EDITAR"},
            new String[]{"BOM", "DESACTIVAR"},
            new String[]{"BOM", "LEER"},

            // Almacenes
            new String[]{"ALMACENES", "CONSULTAR"},
            new String[]{"ALMACENES", "CREAR"},
            new String[]{"ALMACENES", "EDITAR"},
            new String[]{"ALMACENES", "DESACTIVAR"},

            // Inventario
            new String[]{"INVENTARIO", "CONSULTAR"},
            new String[]{"INVENTARIO", "CREAR"},
            new String[]{"INVENTARIO", "EDITAR"},
            new String[]{"INVENTARIO", "DESACTIVAR"},
            new String[]{"INVENTARIO", "LEER"},
            new String[]{"INVENTARIO", "MOVIMIENTOS"},

            // MRP
            new String[]{"MRP", "CONSULTAR"},
            new String[]{"MRP", "EJECUTAR"},

            // Reportes
            new String[]{"REPORTES", "CONSULTAR"},
            new String[]{"REPORTES", "EXPORTAR"},
            new String[]{"REPORTES", "LEER"},

            // Notificaciones
            new String[]{"NOTIFICACIONES", "CONSULTAR"},
            new String[]{"NOTIFICACIONES", "EDITAR"},

            // Pedidos
            new String[]{"PEDIDOS", "CONSULTAR"},
            new String[]{"PEDIDOS", "CREAR"},
            new String[]{"PEDIDOS", "EDITAR"},
            new String[]{"PEDIDOS", "CANCELAR"},

            // MPS
            new String[]{"MPS", "CONSULTAR"},
            new String[]{"MPS", "CREAR"},
            new String[]{"MPS", "EDITAR"},
            new String[]{"MPS", "ELIMINAR"},

            // Proveedores
            new String[]{"PROVEEDORES", "CONSULTAR"},
            new String[]{"PROVEEDORES", "CREAR"},
            new String[]{"PROVEEDORES", "EDITAR"},
            new String[]{"PROVEEDORES", "DESACTIVAR"},

            // Suscripción
            new String[]{"SUSCRIPCION", "LEER"},
            new String[]{"SUSCRIPCION", "CONSULTAR"}
    );

    private final RolRepository rolRepository;
    private final PermisoRepository permisoRepository;
    private final UsuarioRepository usuarioRepository;

    public RolBaseService(
            RolRepository rolRepository,
            PermisoRepository permisoRepository,
            UsuarioRepository usuarioRepository) {
        this.rolRepository = rolRepository;
        this.permisoRepository = permisoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    /** Siembra el catálogo completo de permisos base si no existen en la base de datos. */
    @Transactional
    public void asegurarPermisosBase() {
        for (String[] pair : PERMISOS_CATALOGO) {
            String modulo = pair[0];
            String accion = pair[1];
            if (permisoRepository.findByModuloAndAccion(modulo, accion).isEmpty()) {
                permisoRepository.save(new Permiso(modulo, accion));
            }
        }
    }

    @Transactional
    public void asegurarRolesBase() {
        asegurarPermisosBase();
        ROLES_BASE.forEach(this::asegurarRol);
    }

    @Transactional
    public void asegurarSuperAdmin(String email, String password, PasswordEncoder passwordEncoder) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("El correo y la contraseña del SUPER_ADMIN son obligatorios.");
        }

        String emailNormalizado = email.trim().toLowerCase();
        Rol rolSuperAdmin = rolRepository.findByNombreIgnoreCase(SUPER_ADMIN)
                .orElseGet(() -> rolRepository.save(new Rol(SUPER_ADMIN)));
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(emailNormalizado).orElse(null);
        if (usuario == null) {
            usuario = new Usuario(
                    "Super",
                    "Administrador",
                    emailNormalizado,
                    passwordEncoder.encode(password));
            usuario.setTipoUsuario(SUPER_ADMIN);
            usuario.setEmpresaId(null);
            usuario.setCredencialInicial(true);
            usuario.setRoles(new HashSet<>(List.of(rolSuperAdmin)));
            usuarioRepository.save(usuario);
            return;
        }

        if (!SUPER_ADMIN.equalsIgnoreCase(usuario.getTipoUsuario())) {
            throw new IllegalStateException(
                    "El correo configurado para SUPER_ADMIN ya pertenece a una cuenta que no es superadministradora.");
        }
        usuario.setEmpresaId(null);
        if (usuario.isCredencialInicial()) {
            usuario.setActivo(true);
            if (!coincidePassword(password, usuario.getPasswordHash(), passwordEncoder)) {
                usuario.setPasswordHash(passwordEncoder.encode(password));
            }
        }
        if (usuario.getRoles().stream().noneMatch(rol -> SUPER_ADMIN.equalsIgnoreCase(rol.getNombre()))) {
            usuario.getRoles().add(rolSuperAdmin);
        }
        usuarioRepository.save(usuario);
    }

    private boolean coincidePassword(String rawPassword, String passwordHash, PasswordEncoder passwordEncoder) {
        if (passwordHash == null || passwordHash.length() < 60) {
            return false;
        }
        return passwordEncoder.matches(rawPassword, passwordHash);
    }

    /** Devuelve el rol por nombre; si no existe lo crea y asegura que ADMINISTRADOR tenga todos los permisos. */
    @Transactional
    public Rol asegurarRol(String nombre) {
        asegurarPermisosBase();
        Rol rol = rolRepository.findByNombreIgnoreCase(nombre).orElseGet(() -> rolRepository.save(new Rol(nombre)));
        if (ADMINISTRADOR.equalsIgnoreCase(nombre)) {
            List<Permiso> todos = permisoRepository.findAll();
            if (rol.getPermisos() == null) {
                rol.setPermisos(new HashSet<>(todos));
            } else {
                rol.getPermisos().addAll(todos);
            }
            rol = rolRepository.save(rol);
        } else if ("ALMACENERO".equalsIgnoreCase(nombre)) {
            Permiso permisoConsultaProveedores = permisoRepository
                    .findByModuloAndAccion("PROVEEDORES", "CONSULTAR")
                    .orElseThrow(() -> new IllegalStateException(
                            "No existe el permiso base PROVEEDORES_CONSULTAR."));
            if (rol.getPermisos() == null) {
                rol.setPermisos(new HashSet<>());
            }
            if (rol.getPermisos().add(permisoConsultaProveedores)) {
                rol = rolRepository.save(rol);
            }
        }
        return rol;
    }
}
