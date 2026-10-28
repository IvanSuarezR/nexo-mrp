package bo.edu.uagrm.nexomrp.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RolBaseServiceAlmaceneroTest {

    private RolRepository rolRepository;
    private PermisoRepository permisoRepository;
    private RolBaseService service;
    private Rol rolAlmacenero;

    @BeforeEach
    void setUp() {
        rolRepository = mock(RolRepository.class);
        permisoRepository = mock(PermisoRepository.class);
        service = new RolBaseService(rolRepository, permisoRepository, mock(UsuarioRepository.class));
        rolAlmacenero = new Rol("ALMACENERO");
        when(rolRepository.findByNombreIgnoreCase("ALMACENERO"))
                .thenReturn(Optional.of(rolAlmacenero));
        when(permisoRepository.findByModuloAndAccion(anyString(), anyString()))
                .thenAnswer(invocation -> Optional.of(
                        new Permiso(invocation.getArgument(0), invocation.getArgument(1))));
    }

    @Test
    void aseguraSoloLaConsultaDeProveedoresParaAlmacenero() {
        service.asegurarRol("ALMACENERO");

        assertThat(rolAlmacenero.getPermisos())
                .singleElement()
                .satisfies(permiso -> {
                    assertThat(permiso.getModulo()).isEqualTo("PROVEEDORES");
                    assertThat(permiso.getAccion()).isEqualTo("CONSULTAR");
                });
        verify(rolRepository).save(rolAlmacenero);
    }
}
