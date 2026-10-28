package bo.edu.uagrm.nexomrp.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class InitialAdminCredentialSynchronizerTest {

    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final MockEnvironment environment = new MockEnvironment()
            .withProperty("SUPER_ADMIN_EMAIL", "SuperAdmin@NexoMRP.com");

    @Test
    void fallaSiElCorreoInicialCoincideConElSuperadminSinDistinguirMayusculas() {
        assertThatThrownBy(() -> new InitialAdminCredentialSynchronizer(
                usuarioRepository,
                passwordEncoder,
                " superadmin@nexomrp.com ",
                "una-clave-configurada",
                environment))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.initial-admin.email")
                .hasMessageContaining("SUPER_ADMIN");
    }

    @Test
    void noModificaUnaCuentaQueYaEsSuperadmin() {
        String hashOriginal = passwordEncoder.encode("ClaveOriginalSegura123!");
        Usuario superAdmin = new Usuario("Super", "Admin", "otro-superadmin@example.test", hashOriginal);
        superAdmin.setTipoUsuario(RolBaseService.SUPER_ADMIN);
        superAdmin.setCredencialInicial(true);
        when(usuarioRepository.findByEmailIgnoreCase("otro-superadmin@example.test"))
                .thenReturn(Optional.of(superAdmin));

        InitialAdminCredentialSynchronizer synchronizer = new InitialAdminCredentialSynchronizer(
                usuarioRepository,
                passwordEncoder,
                "otro-superadmin@example.test",
                "ClaveNuevaSegura123!",
                environment);
        synchronizer.run(mock(ApplicationArguments.class));

        assertThat(superAdmin.getPasswordHash()).isEqualTo(hashOriginal);
        verify(usuarioRepository, never()).save(superAdmin);
    }
}
