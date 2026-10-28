package bo.edu.uagrm.nexomrp.mrp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.context.annotation.Profile;

import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;

class MrpLocalInitializerTest {

    @Test
    void createsMrpPermissionsAndAssignsThemOnlyToTargetRolesIdempotently() {
        PermisoRepository permisoRepository = mock(PermisoRepository.class);
        RolRepository rolRepository = mock(RolRepository.class);

        Map<String, Permiso> permisos = new HashMap<>();
        when(permisoRepository.findByModuloAndAccion(any(), any()))
                .thenAnswer(invocation -> Optional.ofNullable(
                        permisos.get(invocation.getArgument(0) + "_" + invocation.getArgument(1))));
        when(permisoRepository.save(any(Permiso.class))).thenAnswer(invocation -> {
            Permiso permiso = invocation.getArgument(0);
            permiso.setId((long) permisos.size() + 1);
            permisos.put(permiso.getModulo() + "_" + permiso.getAccion(), permiso);
            return permiso;
        });

        Rol planificador = rol("PLANIFICADOR");
        Rol administrador = rol("ADMINISTRADOR");
        Rol comprador = rol("COMPRADOR");
        when(rolRepository.findAllWithPermisos()).thenReturn(List.of(planificador, administrador, comprador));

        MrpLocalInitializer initializer = new MrpLocalInitializer(permisoRepository, rolRepository);
        ApplicationArguments args = mock(ApplicationArguments.class);
        initializer.run(args);
        initializer.run(args);

        assertThat(MrpLocalInitializer.class.getAnnotation(Profile.class).value()).containsExactly("local");
        assertThat(permisos).containsOnlyKeys("MRP_CONSULTAR", "MRP_EJECUTAR");
        assertThat(codigos(planificador)).containsExactlyInAnyOrder("MRP_CONSULTAR", "MRP_EJECUTAR");
        assertThat(codigos(administrador)).containsExactlyInAnyOrder("MRP_CONSULTAR", "MRP_EJECUTAR");
        assertThat(comprador.getPermisos()).isEmpty();

        verify(permisoRepository, times(2)).save(any(Permiso.class));
        verify(rolRepository, times(1)).save(planificador);
        verify(rolRepository, times(1)).save(administrador);
        verify(rolRepository, times(0)).save(comprador);
    }

    private Rol rol(String nombre) {
        Rol rol = new Rol(nombre);
        rol.setPermisos(new HashSet<>());
        return rol;
    }

    private List<String> codigos(Rol rol) {
        return rol.getPermisos().stream()
                .map(permiso -> permiso.getModulo() + "_" + permiso.getAccion())
                .toList();
    }
}
