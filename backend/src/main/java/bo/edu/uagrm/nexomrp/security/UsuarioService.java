package bo.edu.uagrm.nexomrp.security;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

@Service
@Transactional
public class UsuarioService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;
    private final bo.edu.uagrm.nexomrp.saas.service.LimiteService limiteService;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            RolRepository rolRepository,
            PasswordEncoder passwordEncoder,
            bo.edu.uagrm.nexomrp.saas.service.LimiteService limiteService) {
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
        this.passwordEncoder = passwordEncoder;
        this.limiteService = limiteService;
    }

    /**
     * HU-49: el Admin lista los usuarios de su empresa; el Super Admin, solo las cuentas de plataforma.
     * Los usuarios de una empresa son información operativa de ese cliente.
     */
    @Transactional(readOnly = true)
    public List<UsuarioDtos.UsuarioResponse> findAll() {
        Long tenantId = TenantContext.getTenantId();
        List<Usuario> usuarios;
        if (TenantContext.isSuperAdmin()) {
            usuarios = usuarioRepository.findCuentasPlataforma();
        } else {
            if (tenantId == null) {
                throw new BadRequestException("No se pudo determinar la empresa del usuario autenticado.");
            }
            usuarios = usuarioRepository.findAllByEmpresaIdOrderByNombreAscApellidoAsc(tenantId);
        }
        return usuarios
            .stream()
            .map(UsuarioDtos.UsuarioResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioDtos.UsuarioResponse findById(Long id) {
        return UsuarioDtos.UsuarioResponse.from(getUsuarioWithRolesOrThrow(id));
    }

    /** Empresa de una cuenta por su correo, sin importar el tenant actual (para la bitácora). */
    @Transactional(readOnly = true)
    public java.util.Optional<Long> empresaDeCorreo(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email).map(Usuario::getEmpresaId);
    }

    @Transactional(readOnly = true)
    public Usuario findByEmail(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new NotFoundException("Usuario no encontrado con correo: " + email));
    }

    @Transactional(readOnly = true)
    public Usuario findWithRolesAndPermisosByEmail(String email) {
        Usuario usuario = usuarioRepository.findForAuthenticationByEmail(email)
            .orElseThrow(() -> new NotFoundException("Usuario no encontrado con correo: " + email));
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean usuarioAutenticado = auth != null
                && auth.isAuthenticated()
                && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken);
        Long tenantId = TenantContext.getTenantId();
        if (!TenantContext.isSuperAdmin() && (tenantId != null || usuarioAutenticado)) {
            if (tenantId == null || !tenantId.equals(usuario.getEmpresaId())) {
                throw new NotFoundException("Usuario no encontrado con correo: " + email);
            }
        }
        return usuario;
    }

    public UsuarioDtos.UsuarioResponse create(UsuarioDtos.CreateUsuarioRequest request) {
        validatePasswordsMatch(request.password(), request.passwordConfirmation());
        if (TenantContext.isSuperAdmin()) {
            return crearCuentaPlataforma(request);
        }
        Long empresaId = TenantContext.getTenantId();
        if (empresaId == null) {
            throw new BadRequestException("No se pudo determinar la empresa del usuario autenticado.");
        }
        limiteService.validarAltaUsuario(empresaId);
        String emailClean = request.email().trim().toLowerCase();
        if (usuarioRepository.existsByEmailAndEmpresaId(emailClean, empresaId)
                || usuarioRepository.existsByEmailIgnoreCase(emailClean)) {
            throw new ConflictException("Ya existe un usuario con el correo " + request.email());
        }

        Usuario usuario = new Usuario(
            request.nombre().trim(),
            request.apellido().trim(),
            emailClean,
            passwordEncoder.encode(request.password())
        );
        usuario.setEmpresaId(empresaId);
        usuario.setTelefono(cleanOptional(request.telefono()));

        assignRolesByIds(usuario, request.rolIds());

        return UsuarioDtos.UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    /** Cuenta del equipo dueño del software: sin empresa y con el rol SUPER_ADMIN. */
    private UsuarioDtos.UsuarioResponse crearCuentaPlataforma(UsuarioDtos.CreateUsuarioRequest request) {
        String emailClean = request.email().trim().toLowerCase();
        if (usuarioRepository.existsByEmailIgnoreCase(emailClean)) {
            throw new ConflictException("Ya existe un usuario con el correo " + request.email());
        }
        Rol rolSuperAdmin = rolRepository.findByNombreIgnoreCase(RolBaseService.SUPER_ADMIN)
                .orElseThrow(() -> new NotFoundException("No existe el rol " + RolBaseService.SUPER_ADMIN));
        Usuario usuario = new Usuario(
            request.nombre().trim(),
            request.apellido().trim(),
            emailClean,
            passwordEncoder.encode(request.password())
        );
        usuario.setTipoUsuario(RolBaseService.SUPER_ADMIN);
        usuario.setEmpresaId(null);
        usuario.setTelefono(cleanOptional(request.telefono()));
        usuario.setRoles(new HashSet<>(Set.of(rolSuperAdmin)));
        return UsuarioDtos.UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    public UsuarioDtos.UsuarioResponse update(Long id, UsuarioDtos.UpdateUsuarioRequest request, String currentEmail) {
        Usuario usuario = getUsuarioWithRolesOrThrow(id);
        boolean isSelf = usuario.getEmail().equalsIgnoreCase(currentEmail);

        if (isSelf && Boolean.FALSE.equals(request.activo())) {
            throw new ConflictException("No puede desactivar su propio usuario.");
        }
        return guardarCambios(usuario, request, () -> {
            if (request.rolIds() != null) {
                assignRolesByIds(usuario, request.rolIds());
            }
        });
    }

    /** El Super Admin crea una cuenta en una empresa; cuenta contra el límite de usuarios de su plan. */
    public UsuarioDtos.UsuarioResponse crearMiembro(Long idEmpresa, UsuarioDtos.CreateUsuarioRequest request) {
        validatePasswordsMatch(request.password(), request.passwordConfirmation());
        limiteService.validarAltaUsuario(idEmpresa);
        String emailClean = request.email().trim().toLowerCase();
        if (usuarioRepository.existsByEmailIgnoreCase(emailClean)) {
            throw new ConflictException("Ya existe un usuario con el correo " + request.email());
        }
        Usuario usuario = new Usuario(request.nombre().trim(), request.apellido().trim(), emailClean,
                passwordEncoder.encode(request.password()));
        usuario.setEmpresaId(idEmpresa);
        usuario.setTelefono(cleanOptional(request.telefono()));
        asignarRolesDeEmpresa(usuario, request.rolIds(), idEmpresa);
        return UsuarioDtos.UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    /** El Super Admin corrige los datos, los roles o la contraseña de una cuenta de una empresa. */
    public UsuarioDtos.UsuarioResponse actualizarMiembro(Long idEmpresa, Long idUsuario,
            UsuarioDtos.UpdateUsuarioRequest request) {
        Usuario usuario = usuarioRepository.findByIdAndEmpresaId(idUsuario, idEmpresa)
                .orElseThrow(() -> new NotFoundException("La cuenta no pertenece a esa empresa."));
        return guardarCambios(usuario, request, () -> {
            if (request.rolIds() != null) {
                asignarRolesDeEmpresa(usuario, request.rolIds(), idEmpresa);
            }
        });
    }

    /** Roles que se le pueden dar a una cuenta de la empresa: los de sistema y los que ella creó. */
    @Transactional(readOnly = true)
    public List<bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.RolEmpresaResponse> rolesDeEmpresa(Long idEmpresa) {
        return rolRepository.findSistemaYEmpresa(idEmpresa).stream()
                .filter(rol -> !RolBaseService.SUPER_ADMIN.equalsIgnoreCase(rol.getNombre()))
                .map(rol -> new bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.RolEmpresaResponse(
                        rol.getId(), rol.getNombre(), rol.getEmpresaId() != null))
                .toList();
    }

    private void asignarRolesDeEmpresa(Usuario usuario, Set<Long> rolIds, Long idEmpresa) {
        if (rolIds == null || rolIds.isEmpty()) {
            throw new BadRequestException("Elige al menos un rol.");
        }
        Set<Rol> roles = new HashSet<>(rolRepository.findAllById(rolIds));
        boolean validos = roles.size() == rolIds.size() && roles.stream().allMatch(rol ->
                !RolBaseService.SUPER_ADMIN.equalsIgnoreCase(rol.getNombre())
                        && (rol.getEmpresaId() == null || rol.getEmpresaId().equals(idEmpresa)));
        if (!validos) {
            throw new NotFoundException("Uno o más roles especificados no existen.");
        }
        usuario.setRoles(roles);
    }

    private UsuarioDtos.UsuarioResponse guardarCambios(Usuario usuario, UsuarioDtos.UpdateUsuarioRequest request,
            Runnable asignarRoles) {
        Long id = usuario.getId();
        boolean eraAdminActivo = usuario.isActivo() && esAdmin(usuario.getRoles());
        String emailClean = request.email().trim().toLowerCase();

        boolean emailChanged = !usuario.getEmail().equalsIgnoreCase(emailClean);
        if (emailChanged
                && usuarioRepository.existsByEmailIgnoreCase(emailClean)) {
            throw new ConflictException("Ya existe un usuario con el correo " + request.email());
        }

        usuario.setNombre(request.nombre().trim());
        usuario.setApellido(request.apellido().trim());
        usuario.setEmail(emailClean);
        usuario.setTelefono(cleanOptional(request.telefono()));
        if (emailChanged) {
            usuario.setCredencialInicial(false);
        }

        if (request.password() != null || request.passwordConfirmation() != null) {
            validatePasswordsMatch(request.password(), request.passwordConfirmation());
            usuario.cambiarPasswordHashYRevocarTokens(passwordEncoder.encode(request.password()));
            usuario.setCredencialInicial(false);
            usuario.setIntentosFallidos(0);
            usuario.setBloqueadoHasta(null);
        }

        if (request.activo() != null) {
            usuario.setActivo(request.activo());
        }

        asignarRoles.run();

        boolean esAdminActivo = usuario.isActivo() && esAdmin(usuario.getRoles());
        if (eraAdminActivo && !esAdminActivo
                && usuarioRepository.countOtrosAdminsActivos(id, usuario.getEmpresaId()) == 0) {
            throw new ConflictException("Debe existir al menos un administrador activo.");
        }
        validarQuedaSuperAdminActivo(usuario);

        return UsuarioDtos.UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    public bo.edu.uagrm.nexomrp.auth.AuthDtos.CurrentUserResponse updateOwnProfile(
            String currentEmail, bo.edu.uagrm.nexomrp.auth.AuthDtos.UpdateProfileRequest request) {
        Usuario usuario = findByEmail(currentEmail);
        usuario.setNombre(request.nombre().trim());
        usuario.setApellido(request.apellido().trim());
        usuario.setTelefono(cleanOptional(request.telefono()));

        if (request.password() != null || request.passwordConfirmation() != null) {
            validatePasswordsMatch(request.password(), request.passwordConfirmation());
            usuario.cambiarPasswordHashYRevocarTokens(passwordEncoder.encode(request.password()));
            usuario.setCredencialInicial(false);
            usuario.setIntentosFallidos(0);
            usuario.setBloqueadoHasta(null);
        }

        return bo.edu.uagrm.nexomrp.auth.AuthDtos.CurrentUserResponse.from(usuarioRepository.save(usuario));
    }

    /** Apariencia propia; la valida {@code PreferenciasRequest}. */
    public void actualizarTema(String email, String tema) {
        Usuario usuario = findByEmail(email);
        usuario.setTemaPreferido("EMPRESA".equals(tema) ? null : tema);
        usuarioRepository.save(usuario);
    }

    /**
     * Miembros de una empresa para la consola del Super Admin: quién administra cada cliente, con sus
     * roles y su estado. Solo datos de las cuentas, nada operativo de la empresa.
     */
    @Transactional(readOnly = true)
    public List<UsuarioDtos.UsuarioResponse> miembrosDeEmpresa(Long idEmpresa) {
        return usuarioRepository.findAllWithRolesByIdEmpresa(idEmpresa).stream()
                .map(UsuarioDtos.UsuarioResponse::from)
                .toList();
    }

    /**
     * El Super Admin activa o desactiva una cuenta de una empresa (por ejemplo, ante un acceso
     * indebido). Desactivar anula sus sesiones de inmediato, también en el celular. Una empresa puede
     * quedar sin Admin activo solo si se suspende la cuenta a propósito: por eso se pide el motivo.
     */
    public UsuarioDtos.UsuarioResponse cambiarEstadoMiembro(Long idEmpresa, Long idUsuario, boolean activo) {
        Usuario usuario = usuarioRepository.findByIdAndEmpresaId(idUsuario, idEmpresa)
                .orElseThrow(() -> new NotFoundException("La cuenta no pertenece a esa empresa."));
        usuario.setActivo(activo);
        if (activo) {
            usuario.setIntentosFallidos(0);
            usuario.setBloqueadoHasta(null);
        }
        return UsuarioDtos.UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    /**
     * Cuenta a la que el usuario actual puede generarle un enlace de recuperación: el Admin, a las de
     * su empresa; el Super Admin, a las de plataforma (las de las empresas, desde su consola).
     */
    @Transactional(readOnly = true)
    public Long cuentaGestionable(Long id) {
        return getUsuarioWithRolesOrThrow(id).getId();
    }

    /** Cuenta de una empresa concreta, para la consola del Super Admin. */
    @Transactional(readOnly = true)
    public Long cuentaDeEmpresa(Long idEmpresa, Long idUsuario) {
        return usuarioRepository.findByIdAndEmpresaId(idUsuario, idEmpresa)
                .map(Usuario::getId)
                .orElseThrow(() -> new NotFoundException("La cuenta no pertenece a esa empresa."));
    }

    public void disable(Long id, String currentEmail) {
        Usuario usuario = getUsuarioWithRolesOrThrow(id);

        if (usuario.getEmail().equalsIgnoreCase(currentEmail)) {
            throw new ConflictException("No puede desactivar su propio usuario.");
        }
        if (usuario.isActivo() && esAdmin(usuario.getRoles())
                && usuarioRepository.countOtrosAdminsActivos(id, usuario.getEmpresaId()) == 0) {
            throw new ConflictException("Debe existir al menos un administrador activo.");
        }

        usuario.setActivo(false);
        validarQuedaSuperAdminActivo(usuario);
        usuarioRepository.save(usuario);
    }

    public UsuarioDtos.UsuarioResponse updateRoles(Long id, Set<Long> rolIds) {
        Usuario usuario = getUsuarioWithRolesOrThrow(id);
        boolean eraAdminActivo = usuario.isActivo() && esAdmin(usuario.getRoles());

        assignRolesByIds(usuario, rolIds);

        boolean esAdminActivo = usuario.isActivo() && esAdmin(usuario.getRoles());
        if (eraAdminActivo && !esAdminActivo
                && usuarioRepository.countOtrosAdminsActivos(id, usuario.getEmpresaId()) == 0) {
            throw new ConflictException("Debe existir al menos un administrador activo.");
        }

        return UsuarioDtos.UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    /** La plataforma nunca se queda sin un Super Admin activo que la administre. */
    private void validarQuedaSuperAdminActivo(Usuario usuario) {
        if (RolBaseService.SUPER_ADMIN.equalsIgnoreCase(usuario.getTipoUsuario()) && !usuario.isActivo()
                && usuarioRepository.countOtrosSuperAdminsActivos(usuario.getId()) == 0) {
            throw new ConflictException("Debe existir al menos un Super Admin activo.");
        }
    }

    private boolean esAdmin(Set<Rol> roles) {
        return roles.stream().anyMatch(rol -> "ADMINISTRADOR".equalsIgnoreCase(rol.getNombre()));
    }

    public boolean isLoginBlocked(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email).map(usuario -> {
            Instant blockedUntil = usuario.getBloqueadoHasta();
            if (blockedUntil == null) {
                return false;
            }
            if (blockedUntil.isAfter(Instant.now())) {
                return true;
            }
            usuario.setIntentosFallidos(0);
            usuario.setBloqueadoHasta(null);
            usuarioRepository.save(usuario);
            return false;
        }).orElse(false);
    }

    public void recordFailedLogin(String email) {
        usuarioRepository.findByEmailIgnoreCase(email).ifPresent(usuario -> {
            int attempts = usuario.getIntentosFallidos() + 1;
            usuario.setIntentosFallidos(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                usuario.setBloqueadoHasta(Instant.now().plus(LOCK_DURATION));
            }
            usuarioRepository.save(usuario);
        });
    }

    public void resetFailedLogins(String email) {
        usuarioRepository.findByEmailIgnoreCase(email).ifPresent(usuario -> {
            if (usuario.getIntentosFallidos() != 0 || usuario.getBloqueadoHasta() != null) {
                usuario.setIntentosFallidos(0);
                usuario.setBloqueadoHasta(null);
                usuarioRepository.save(usuario);
            }
        });
    }

    private String cleanOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void validatePasswordsMatch(String password, String confirmation) {
        if (password == null || confirmation == null || !password.equals(confirmation)) {
            throw new BadRequestException("La contraseña y su confirmación deben coincidir.");
        }
    }

    private void assignRolesByIds(Usuario usuario, Set<Long> rolIds) {
        if (rolIds == null || rolIds.isEmpty()) {
            usuario.getRoles().clear();
            return;
        }

        Set<Rol> roles = new HashSet<>(rolRepository.findAllById(rolIds));
        if (roles.size() != rolIds.size()) {
            throw new NotFoundException("Uno o más roles especificados no existen.");
        }
        boolean asignaSuperAdmin = roles.stream()
                .anyMatch(rol -> RolBaseService.SUPER_ADMIN.equalsIgnoreCase(rol.getNombre()));
        if (asignaSuperAdmin && !TenantContext.isSuperAdmin()) {
            throw new NotFoundException("Uno o más roles especificados no existen.");
        }
        // El Super Admin solo opera cuentas de plataforma, que únicamente llevan el rol SUPER_ADMIN.
        if (TenantContext.isSuperAdmin() && (!asignaSuperAdmin || roles.size() != 1)) {
            throw new BadRequestException("Las cuentas de plataforma solo pueden tener el rol SUPER_ADMIN.");
        }
        if (!TenantContext.isSuperAdmin()) {
            Long targetEmpresaId = usuario.getEmpresaId() != null ? usuario.getEmpresaId() : TenantContext.getTenantId();
            boolean rolDeOtraEmpresa = roles.stream().anyMatch(rol -> {
                if (rol.getEmpresaId() == null) {
                    return false;
                }
                return targetEmpresaId == null || !rol.getEmpresaId().equals(targetEmpresaId);
            });
            if (rolDeOtraEmpresa) {
                throw new NotFoundException("Uno o más roles especificados no existen.");
            }
        }
        if (asignaSuperAdmin) {
            usuario.setTipoUsuario(RolBaseService.SUPER_ADMIN);
            usuario.setEmpresaId(null);
        } else if (RolBaseService.SUPER_ADMIN.equalsIgnoreCase(usuario.getTipoUsuario())) {
            throw new ConflictException("No se puede quitar el rol SUPER_ADMIN mediante esta operación.");
        }
        usuario.setRoles(roles);
    }

    private Usuario getUsuarioWithRolesOrThrow(Long id) {
        if (TenantContext.isSuperAdmin()) {
            return usuarioRepository.findGlobalByIdForSuperAdmin(id)
                    .filter(usuario -> RolBaseService.SUPER_ADMIN.equalsIgnoreCase(usuario.getTipoUsuario()))
                    .orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
        }
        Long empresaId = TenantContext.getTenantId();
        if (empresaId == null) {
            throw new NotFoundException("Usuario no encontrado");
        }
        return usuarioRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
    }
}
