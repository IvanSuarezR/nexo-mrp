package bo.edu.uagrm.nexomrp.mrp;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;

@Component
@Profile("local")
public class MrpLocalInitializer implements ApplicationRunner {

    private static final Set<String> ROLES_MRP = Set.of("PLANIFICADOR", "ADMINISTRADOR");

    private final PermisoRepository permisoRepository;
    private final RolRepository rolRepository;

    public MrpLocalInitializer(PermisoRepository permisoRepository, RolRepository rolRepository) {
        this.permisoRepository = permisoRepository;
        this.rolRepository = rolRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Permiso> permisos = List.of(
                permiso("CONSULTAR"),
                permiso("EJECUTAR"));

        rolRepository.findAllWithPermisos().stream()
                .filter(rol -> ROLES_MRP.contains(rol.getNombre()))
                .forEach(rol -> {
                    Set<Permiso> asignados = new HashSet<>(rol.getPermisos());
                    if (asignados.addAll(permisos)) {
                        rol.setPermisos(asignados);
                        rolRepository.save(rol);
                    }
                });
    }

    private Permiso permiso(String accion) {
        return permisoRepository.findByModuloAndAccion("MRP", accion)
                .orElseGet(() -> permisoRepository.save(new Permiso("MRP", accion)));
    }
}
