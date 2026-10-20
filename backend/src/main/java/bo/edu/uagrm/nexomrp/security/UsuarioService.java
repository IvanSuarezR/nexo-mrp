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
import bo.edu.uagrm.nexomrp.empresa.Empresa;
import bo.edu.uagrm.nexomrp.empresa.EmpresaRepository;
import bo.edu.uagrm.nexomrp.security.TenantContext;

@Service
@Transactional
public class UsuarioService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final EmpresaRepository empresaRepository;
    private final TenantContext tenantContext;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, RolRepository rolRepository,
            EmpresaRepository empresaRepository, TenantContext tenantContext, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
        this.empresaRepository = empresaRepository;
        this.tenantContext = tenantContext;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UsuarioDtos.UsuarioResponse> findAll() {
        return usuarioRepository.findAllWithRoles()
            .stream()
            .map(UsuarioDtos.UsuarioResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioDtos.UsuarioResponse findById(Long id) {
        return UsuarioDtos.UsuarioResponse.from(getUsuarioWithRolesOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Usuario findByEmail(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new NotFoundException("Usuario no encontrado con correo: " + email));
    }

    @Transactional(readOnly = true)
    public Usuario findWithRolesAndPermisosByEmail(String email) {
        return usuarioRepository.findWithRolesAndPermisosByEmailIgnoreCase(email)
            .orElseThrow(() -> new NotFoundException("Usuario no encontrado con correo: " + email));
    }

    public UsuarioDtos.UsuarioResponse create(UsuarioDtos.CreateUsuarioRequest request) {
        validatePasswordsMatch(request.password(), request.passwordConfirmation());
        String emailClean = request.email().trim().toLowerCase();
        if (usuarioRepository.existsByEmailIgnoreCase(emailClean)) {
            throw new ConflictException("Ya existe un usuario con el correo " + request.email());
        }

        Usuario usuario = new Usuario(
            request.nombre().trim(),
            request.apellido().trim(),
            emailClean,
            passwordEncoder.encode(request.password())
        );
        if (tenantContext.getCurrentEmpresaId() != null) {
            Empresa empresa = empresaRepository.findById(tenantContext.getCurrentEmpresaId())
                    .orElseThrow(() -> new NotFoundException("Empresa no encontrada con ID: " + tenantContext.getCurrentEmpresaId()));
            usuario.setIdEmpresa(empresa);
            usuario.setTipoUsuario("TENANT_USER");
        } else {
            usuario.setTipoUsuario("SUPER_ADMIN");
        }
        usuario.setTelefono(cleanOptional(request.telefono()));

        assignRolesByIds(usuario, request.rolIds());

        return UsuarioDtos.UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    public UsuarioDtos.UsuarioResponse update(Long id, UsuarioDtos.UpdateUsuarioRequest request, String currentEmail) {
        Usuario usuario = getUsuarioWithRolesOrThrow(id);
        boolean isSelf = usuario.getEmail().equalsIgnoreCase(currentEmail);

        if (isSelf && Boolean.FALSE.equals(request.activo())) {
            throw new ConflictException("No puede desactivar su propio usuario.");
        }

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
            usuario.setPasswordHash(passwordEncoder.encode(request.password()));
            usuario.setCredencialInicial(false);
            usuario.setIntentosFallidos(0);
            usuario.setBloqueadoHasta(null);
        }

        if (request.activo() != null) {
            usuario.setActivo(request.activo());
        }

        if (request.rolIds() != null) {
            assignRolesByIds(usuario, request.rolIds());
        }

        boolean esAdminActivo = usuario.isActivo() && esAdmin(usuario.getRoles());
        if (eraAdminActivo && !esAdminActivo && usuarioRepository.countOtrosAdminsActivos(id) == 0) {
            throw new ConflictException("Debe existir al menos un administrador activo.");
        }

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
            usuario.setPasswordHash(passwordEncoder.encode(request.password()));
            usuario.setCredencialInicial(false);
            usuario.setIntentosFallidos(0);
            usuario.setBloqueadoHasta(null);
        }

        return bo.edu.uagrm.nexomrp.auth.AuthDtos.CurrentUserResponse.from(usuarioRepository.save(usuario));
    }

    public void disable(Long id, String currentEmail) {
        Usuario usuario = getUsuarioWithRolesOrThrow(id);

        if (usuario.getEmail().equalsIgnoreCase(currentEmail)) {
            throw new ConflictException("No puede desactivar su propio usuario.");
        }
        if (usuario.isActivo() && esAdmin(usuario.getRoles())
                && usuarioRepository.countOtrosAdminsActivos(id) == 0) {
            throw new ConflictException("Debe existir al menos un administrador activo.");
        }

        usuario.setActivo(false);
        usuarioRepository.save(usuario);
    }

    public UsuarioDtos.UsuarioResponse updateRoles(Long id, Set<Long> rolIds) {
        Usuario usuario = getUsuarioWithRolesOrThrow(id);
        boolean eraAdminActivo = usuario.isActivo() && esAdmin(usuario.getRoles());

        assignRolesByIds(usuario, rolIds);

        boolean esAdminActivo = usuario.isActivo() && esAdmin(usuario.getRoles());
        if (eraAdminActivo && !esAdminActivo && usuarioRepository.countOtrosAdminsActivos(id) == 0) {
            throw new ConflictException("Debe existir al menos un administrador activo.");
        }

        return UsuarioDtos.UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    private boolean esAdmin(Set<Rol> roles) {
        return roles.stream().anyMatch(rol -> "ADMINISTRADOR".equals(rol.getNombre()));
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
        usuario.setRoles(roles);
    }

    private Usuario getUsuarioWithRolesOrThrow(Long id) {
        return usuarioRepository.findWithRolesById(id)
            .orElseThrow(() -> new NotFoundException("Usuario no encontrado con ID: " + id));
    }
}
