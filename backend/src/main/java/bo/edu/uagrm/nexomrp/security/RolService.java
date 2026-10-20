package bo.edu.uagrm.nexomrp.security;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.empresa.Empresa;
import bo.edu.uagrm.nexomrp.empresa.EmpresaRepository;
import bo.edu.uagrm.nexomrp.security.TenantContext;

@Service
public class RolService {

    private final RolRepository rolRepository;
    private final PermisoRepository permisoRepository;
    private final EmpresaRepository empresaRepository;
    private final TenantContext tenantContext;

    private static final Set<String> ROLES_SISTEMA = Set.of(
            "ADMINISTRADOR", "PLANIFICADOR", "COMPRADOR", "ALMACENERO", "JEFE_PRODUCCION");

    public RolService(RolRepository rolRepository, PermisoRepository permisoRepository,
            EmpresaRepository empresaRepository, TenantContext tenantContext) {
        this.rolRepository = rolRepository;
        this.permisoRepository = permisoRepository;
        this.empresaRepository = empresaRepository;
        this.tenantContext = tenantContext;
    }

    @Transactional(readOnly = true)
    public List<RolDtos.RolResponse> findAll() {
        return rolRepository.findAllWithPermisos().stream()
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

    @Transactional
    public RolDtos.RolResponse create(RolDtos.UpsertRolRequest request) {
        String nombre = normalizeName(request.nombre());
        if (rolRepository.findByNombreIgnoreCase(nombre).isPresent()) {
            throw new ConflictException("Ya existe un rol con el nombre " + nombre + ".");
        }

        Rol rol = new Rol(nombre);
        rol.setPermisos(resolvePermissions(request.permisoIds()));
        if (tenantContext.getCurrentEmpresaId() != null) {
            Empresa empresa = empresaRepository.findById(tenantContext.getCurrentEmpresaId())
                    .orElseThrow(() -> new NotFoundException("Empresa no encontrada con ID: " + tenantContext.getCurrentEmpresaId()));
            rol.setIdEmpresa(empresa);
        }
        return RolDtos.RolResponse.from(rolRepository.save(rol));
    }

    @Transactional
    public RolDtos.RolResponse update(Long id, RolDtos.UpsertRolRequest request) {
        Rol rol = rolRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Rol no encontrado con ID: " + id));
        String currentName = rol.getNombre();
        String requestedName = normalizeName(request.nombre());

        if (ROLES_SISTEMA.contains(currentName) && !currentName.equals(requestedName)) {
            throw new ConflictException("El nombre del rol del sistema " + currentName + " está protegido.");
        }
        if (rolRepository.existsByNombreIgnoreCaseAndIdNot(requestedName, id)) {
            throw new ConflictException("Ya existe un rol con el nombre " + requestedName + ".");
        }

        rol.setNombre(requestedName);
        if ("ADMINISTRADOR".equals(currentName)) {
            // Nunca se permite reducir el acceso del rol que recupera y administra el sistema.
            rol.setPermisos(new HashSet<>(permisoRepository.findAll()));
        } else {
            rol.setPermisos(resolvePermissions(request.permisoIds()));
        }
        return RolDtos.RolResponse.from(rolRepository.save(rol));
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
