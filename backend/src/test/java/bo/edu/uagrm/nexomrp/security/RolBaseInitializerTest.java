package bo.edu.uagrm.nexomrp.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class RolBaseInitializerTest {

    private static final String EMAIL = "superadmin@nexomrp.com";

    private UsuarioRepository usuarioRepository;
    private RolRepository rolRepository;
    private PermisoRepository permisoRepository;
    private PasswordEncoder passwordEncoder;
    private Rol rolSuperAdmin;

    @BeforeEach
    void setUp() {
        usuarioRepository = mock(UsuarioRepository.class);
        rolRepository = mock(RolRepository.class);
        permisoRepository = mock(PermisoRepository.class);
        passwordEncoder = new BCryptPasswordEncoder(4);
        rolSuperAdmin = new Rol(RolBaseService.SUPER_ADMIN);
        rolSuperAdmin.setId(1L);
        when(rolRepository.findByNombreIgnoreCase(RolBaseService.SUPER_ADMIN))
                .thenReturn(Optional.of(rolSuperAdmin));
    }

    @Test
    void variableComposeReactivaElSuperadminConEmpresaNula() {
        String password = "NuevaClaveSegura123!";
        Usuario bloqueado = superAdminBloqueado();
        when(usuarioRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(bloqueado));

        MockEnvironment environment = new MockEnvironment()
                .withProperty("SUPER_ADMIN_EMAIL", EMAIL)
                .withProperty("SUPERADMIN_EMAIL", "alias@example.test")
                .withProperty("SUPER_ADMIN_PASSWORD", password)
                .withProperty("SUPERADMIN_PASSWORD", "otra-clave-no-usada");
        RolBaseService service = service(permisoRepository);

        new RolBaseInitializer(service, passwordEncoder, environment).run(mock(ApplicationArguments.class));

        assertThat(bloqueado.isActivo()).isTrue();
        assertThat(bloqueado.getEmpresaId()).isNull();
        assertThat(passwordEncoder.matches(password, bloqueado.getPasswordHash())).isTrue();
        verify(usuarioRepository).save(bloqueado);
    }

    @Test
    void aliasHistoricoCreaElSuperadminConEmpresaNula() {
        String password = "ClaveSeguraDelAlias123!";
        when(usuarioRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());
        MockEnvironment environment = new MockEnvironment()
                .withProperty("SUPER_ADMIN_PASSWORD", " ")
                .withProperty("SUPERADMIN_PASSWORD", password);
        RolBaseService service = service(permisoRepository);

        new RolBaseInitializer(service, passwordEncoder, environment).run(mock(ApplicationArguments.class));

        org.mockito.ArgumentCaptor<Usuario> captor = org.mockito.ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario creado = captor.getValue();
        assertThat(creado.getEmail()).isEqualTo(EMAIL);
        assertThat(creado.isActivo()).isTrue();
        assertThat(creado.getEmpresaId()).isNull();
        assertThat(passwordEncoder.matches(password, creado.getPasswordHash())).isTrue();
    }

    private RolBaseService service(PermisoRepository permisoRepository) {
        RolBaseService service = spy(new RolBaseService(rolRepository, permisoRepository, usuarioRepository));
        doNothing().when(service).asegurarRolesBase();
        return service;
    }

    private Usuario superAdminBloqueado() {
        Usuario usuario = new Usuario("Super", "Admin", EMAIL, "!");
        usuario.setTipoUsuario(RolBaseService.SUPER_ADMIN);
        usuario.setActivo(false);
        usuario.setCredencialInicial(true);
        usuario.setEmpresaId(99L);
        usuario.setRoles(new HashSet<>());
        return usuario;
    }
}
