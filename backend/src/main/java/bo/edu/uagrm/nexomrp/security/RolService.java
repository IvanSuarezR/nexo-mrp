package bo.edu.uagrm.nexomrp.security;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

/**
 * Gestión de roles con aislamiento de tenant.
 * <ul>
 *   <li>Roles de sistema (id_empresa = null): solo lectura para tenants.</li>
 *   <li>Roles personalizados (id_empresa != null): visibles y editables solo por
 *       la empresa propietaria.</li>
 * </ul>
 */
@Service
public class RolService {

    /** Nombres reservados que ningún tenant puede usar ni editar. */
    private static final Set<String> ROLES_PROTEGIDOS = Set.of(
            "ADMINISTRADOR", "PLANIFICADOR", "COMPRADOR",
            "ALMACENERO", "JEFE_PRODUCCION", "SUPER_ADMIN");

    private final RolRepository rolRepository;
    private final PermisoRepository permisoRepository;
    private final UsuarioRepository usuarioRepository;

    public RolService(
            RolRepository rolRepository,
            PermisoRepository permisoRepository,
            UsuarioRepository usuarioRepository) {
        this.rolRepository = rolRepository;
        this.permisoRepository = permisoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    // -------------------------------------------------------------------------
    // Lectura
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<RolDtos.RolResponse> findAll() {
        Long tenantId = TenantContext.getTenantId();
        List<Rol> roles;
        if (TenantContext.isSuperAdmin()) {
            // HU-49: los roles personalizados de cada empresa son configuración operativa del cliente;
            // el Super Admin solo ve el rol de las cuentas de plataforma.
            roles = rolRepository.findAllWithPermisos().stream()
                    .filter(r -> RolBaseService.SUPER_ADMIN.equalsIgnoreCase(r.getNombre()))
                    .toList();
        } else if (tenantId != null) {
            roles = rolRepository.findSistemaYEmpresa(tenantId);
        } else {
            // Sin contexto de tenant: devolver solo roles de sistema
            roles = rolRepository.findAllWithPermisos().stream()
                    .filter(Rol::esDeSistema)
                    .toList();
        }
        return roles.stream()
                .filter(r -> TenantContext.isSuperAdmin() || !RolBaseService.SUPER_ADMIN.equalsIgnoreCase(r.getNombre()))
                .map(RolDtos.RolResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RolDtos.PermisoResponse> findAllPermissions() {
        return permisoRepository.findAll().stream()
                .map(RolDtos.PermisoResponse::from)
                .sorted(Comparator.comparing(RolDtos.PermisoResponse::modulo)
                        .thenComparing(RolDtos.PermisoResponse::accion))
                .toList();
    }

    // -------------------------------------------------------------------------
    // Escritura
    // -------------------------------------------------------------------------

    /**
     * Crea un rol personalizado para la empresa del tenant actual.
     * Anti-escalada: el nombre no puede ser un rol protegido, y los permisos
     * solicitados deben ser un subconjunto de los del llamante (excepto
     * ADMINISTRADOR que posee todos).
     */
    @Transactional
    public RolDtos.RolResponse create(RolDtos.UpsertRolRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new BadRequestException("Se requiere contexto de empresa para crear roles.");
        }

        String nombre = normalizeName(request.nombre());
        if (ROLES_PROTEGIDOS.contains(nombre)) {
            throw new ConflictException("El nombre '" + nombre + "' está reservado para roles del sistema.");
        }
        if (rolRepository.findByNombreIgnoreCaseAndEmpresaId(nombre, tenantId).isPresent()) {
            throw new ConflictException("Ya existe un rol con el nombre " + nombre + ".");
        }

        Set<Permiso> permisos = resolvePermissions(request.permisoIds());
        validarNoEscalada(permisos);

        Rol rol = new Rol(nombre);
        rol.setEmpresaId(tenantId);
        rol.setEsPersonalizado(true);
        rol.setPermisos(permisos);
        return RolDtos.RolResponse.from(rolRepository.save(rol));
    }

    /**
     * Actualiza un rol personalizado de la empresa del tenant actual.
     * Roles de sistema (id_empresa = null) y roles de otras empresas devuelven 404.
     */
    @Transactional
    public RolDtos.RolResponse update(Long id, RolDtos.UpsertRolRequest request) {
        Long tenantId = TenantContext.getTenantId();
        Rol rol = obtenerRolDeTenantOLanzar(id, tenantId);

        String requestedName = normalizeName(request.nombre());
        if (ROLES_PROTEGIDOS.contains(requestedName)) {
            throw new ConflictException("El nombre '" + requestedName + "' está reservado para roles del sistema.");
        }
        if (rolRepository.existsByNombreIgnoreCaseAndEmpresaIdAndIdNot(requestedName, tenantId, id)) {
            throw new ConflictException("Ya existe un rol con el nombre " + requestedName + ".");
        }

        Set<Permiso> permisos = resolvePermissions(request.permisoIds());
        validarNoEscalada(permisos);

        rol.setNombre(requestedName);
        rol.setPermisos(permisos);
        return RolDtos.RolResponse.from(rolRepository.save(rol));
    }

    /**
     * Elimina un rol personalizado de la empresa del tenant actual. Roles de sistema y de otras empresas
     * devuelven 404; un rol que alguien todavía usa no se borra, para no dejar a esa persona sin permisos.
     */
    @Transactional
    public void delete(Long id) {
        Rol rol = obtenerRolDeTenantOLanzar(id, TenantContext.getTenantId());
        long usuarios = usuarioRepository.countByRolesId(id);
        if (usuarios > 0) {
            throw new ConflictException("El rol " + rol.getNombre() + " sigue asignado a " + usuarios
                    + (usuarios == 1 ? " persona" : " personas") + ": cámbiales el rol en Usuarios y vuelve a intentarlo.");
        }
        rolRepository.delete(rol);
    }

    // -------------------------------------------------------------------------
    // Privados
    // -------------------------------------------------------------------------

    /**
     * Devuelve el rol solo si pertenece al tenant indicado.
     * Rol de sistema (null) o rol ajeno → NotFoundException (evita oracle de IDs).
     */
    private Rol obtenerRolDeTenantOLanzar(Long id, Long tenantId) {
        Rol rol = rolRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Rol no encontrado con ID: " + id));
        if (rol.getEmpresaId() == null || !rol.getEmpresaId().equals(tenantId)) {
            throw new NotFoundException("Rol no encontrado con ID: " + id);
        }
        return rol;
    }

    /**
     * Garantiza que el llamante no otorgue permisos que no posee.
     * ADMINISTRADOR tiene todos los permisos del catálogo (JWT), por lo que nunca
     * puede escalar. Para otros roles, se verifica permiso a permiso.
     */
    private void validarNoEscalada(Set<Permiso> permisosASigrar) {
        if (permisosASigrar.isEmpty()) return;

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return;

        boolean esAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
        if (esAdmin) return; // ADMINISTRADOR posee todos los permisos del catálogo

        Set<String> misAuthorities = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        for (Permiso p : permisosASigrar) {
            String permCode = "PERMISO_" + p.getModulo() + "_" + p.getAccion();
            if (!misAuthorities.contains(permCode)) {
                throw new ConflictException(
                        "No puedes otorgar el permiso " + p.getModulo() + "_" + p.getAccion()
                        + " porque no lo posees.");
            }
        }
    }

    private Set<Permiso> resolvePermissions(Set<Long> permisoIds) {
        Set<Long> requestedIds = new HashSet<>(permisoIds);
        List<Permiso> permissions = permisoRepository.findAllById(requestedIds);
        if (permissions.size() != requestedIds.size()) {
            throw new NotFoundException("Uno o más permisos especificados no existen.");
        }
        return new HashSet<>(permissions);
    }

    private String normalizeName(String value) {
        String normalized = value.trim().toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (normalized.isBlank()) {
            throw new ConflictException("El nombre del rol debe contener letras o números.");
        }
        return normalized;
    }
}
