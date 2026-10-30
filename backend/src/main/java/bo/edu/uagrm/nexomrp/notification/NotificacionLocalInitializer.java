package bo.edu.uagrm.nexomrp.notification;

import java.util.HashSet;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.RolRepository;

/** Mantiene el perfil H2 local alineado, ya que allí Flyway está desactivado. */
@Component
@Profile("local")
public class NotificacionLocalInitializer implements ApplicationRunner {
    private final PermisoRepository permisoRepository;
    private final RolRepository rolRepository;

    public NotificacionLocalInitializer(PermisoRepository permisoRepository, RolRepository rolRepository) {
        this.permisoRepository = permisoRepository;
        this.rolRepository = rolRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        TenantContext.runAs(1L, this::actualizarPermisos);
    }

    private void actualizarPermisos() {
        List<Permiso> permisos = List.of(
                permiso("CONSULTAR"),
                permiso("EDITAR"));

        rolRepository.findAllWithPermisos().stream()
                .filter(rol -> "ADMINISTRADOR".equals(rol.getNombre()) || "PLANIFICADOR".equals(rol.getNombre()))
                .forEach(rol -> {
                    var asignados = new HashSet<>(rol.getPermisos());
                    asignados.addAll(permisos);
                    rol.setPermisos(asignados);
                    rolRepository.save(rol);
                });
    }

    private Permiso permiso(String accion) {
        return permisoRepository.findByModuloAndAccion("NOTIFICACIONES", accion)
                .orElseGet(() -> permisoRepository.save(new Permiso("NOTIFICACIONES", accion)));
    }
}
