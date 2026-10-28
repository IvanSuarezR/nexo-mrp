package bo.edu.uagrm.nexomrp.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class RolBaseServiceSuperAdminTest {

    private static final String EMAIL = "superadmin@nexomrp.com";
    private static final String PASSWORD = "NuevaClave123!";

    private RolRepository rolRepository;
    private PermisoRepository permisoRepository;
    private UsuarioRepository usuarioRepository;
    private PasswordEncoder passwordEncoder;
    private RolBaseService service;
    private Rol rolSuperAdmin;

    @BeforeEach
    void setUp() {
        rolRepository = mock(RolRepository.class);
        permisoRepository = mock(PermisoRepository.class);
        usuarioRepository = mock(UsuarioRepository.class);
        passwordEncoder = new BCryptPasswordEncoder(4);
        service = new RolBaseService(rolRepository, permisoRepository, usuarioRepository);
        rolSuperAdmin = new Rol(RolBaseService.SUPER_ADMIN);
        rolSuperAdmin.setId(1L);
        when(rolRepository.findByNombreIgnoreCase(RolBaseService.SUPER_ADMIN))
                .thenReturn(Optional.of(rolSuperAdmin));
    }

    @Test
    @DisplayName("La credencial semilla bloqueada se reactiva y sincroniza con SUPER_ADMIN_PASSWORD")
    void credencialSemillaBloqueada_seSincroniza() {
        Usuario semilla = superAdminExistente("!", false, true);
        when(usuarioRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(semilla));

        service.asegurarSuperAdmin(EMAIL, PASSWORD, passwordEncoder);

        assertThat(semilla.isActivo()).isTrue();
        assertThat(semilla.isCredencialInicial()).isTrue();
        assertThat(semilla.getEmpresaId()).isNull();
        assertThat(passwordEncoder.matches(PASSWORD, semilla.getPasswordHash())).isTrue();
        assertThat(semilla.getRoles()).extracting(Rol::getNombre).contains(RolBaseService.SUPER_ADMIN);
        verify(usuarioRepository).save(semilla);
    }

    @Test
    @DisplayName("Una contraseña ya cambiada por el usuario no se sobrescribe")
    void credencialCambiada_noSeSobrescribe() {
        Usuario existente = superAdminExistente(passwordEncoder.encode("ClaveDelUsuario123!"), true, false);
        String hashOriginal = existente.getPasswordHash();
        when(usuarioRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(existente));

        service.asegurarSuperAdmin(EMAIL, PASSWORD, passwordEncoder);

        assertThat(existente.getPasswordHash()).isEqualTo(hashOriginal);
        assertThat(existente.isActivo()).isTrue();
        verify(usuarioRepository).save(existente);
    }

    @Test
    @DisplayName("Un SUPER_ADMIN nuevo nace con credencial inicial gestionada por configuración")
    void superAdminNuevo_naceConCredencialInicial() {
        when(usuarioRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());

        service.asegurarSuperAdmin(EMAIL, PASSWORD, passwordEncoder);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario creado = captor.getValue();
        assertThat(creado.isCredencialInicial()).isTrue();
        assertThat(creado.isActivo()).isTrue();
        assertThat(creado.getEmpresaId()).isNull();
        assertThat(passwordEncoder.matches(PASSWORD, creado.getPasswordHash())).isTrue();
    }

    private Usuario superAdminExistente(String hash, boolean activo, boolean credencialInicial) {
        Usuario usuario = new Usuario("Super", "Admin", EMAIL, hash);
        usuario.setTipoUsuario(RolBaseService.SUPER_ADMIN);
        usuario.setActivo(activo);
        usuario.setCredencialInicial(credencialInicial);
        usuario.setRoles(new HashSet<>());
        return usuario;
    }
}
