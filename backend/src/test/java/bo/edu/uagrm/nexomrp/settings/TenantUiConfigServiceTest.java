package bo.edu.uagrm.nexomrp.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.empresa.Empresa;
import bo.edu.uagrm.nexomrp.empresa.EmpresaRepository;
import bo.edu.uagrm.nexomrp.security.TenantContext;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class TenantUiConfigServiceTest {

    @Mock
    private TenantUiConfigRepository configRepository;

    @Mock
    private EmpresaRepository empresaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private TenantContext tenantContext;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private TenantUiConfigService service;

    @BeforeEach
    void setUp() {
        service = new TenantUiConfigService(
            configRepository, empresaRepository, usuarioRepository, tenantContext, eventPublisher);
    }

    @Test
    void getCurrentUsesOnlyTenantFromSecurityContext() {
        Empresa empresa = empresa(41L);
        when(tenantContext.getCurrentEmpresaId()).thenReturn(41L);
        when(empresaRepository.findById(41L)).thenReturn(Optional.of(empresa));
        when(configRepository.findByEmpresaId(41L)).thenReturn(Optional.empty());

        TenantUiConfigDtos.ConfigResponse response = service.getCurrent(null);

        assertEquals("#2563EB", response.colorPrimario());
        assertEquals("es", response.idiomaDefecto());
        verify(configRepository).findByEmpresaId(41L);
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    void getCurrentDoesNotReadAnotherTenantConfiguration() {
        Empresa empresa = empresa(41L);
        when(tenantContext.getCurrentEmpresaId()).thenReturn(41L);
        when(empresaRepository.findById(41L)).thenReturn(Optional.of(empresa));
        when(configRepository.findByEmpresaId(41L)).thenReturn(Optional.empty());

        service.getCurrent(null);

        verify(configRepository).findByEmpresaId(41L);
    }

    @Test
    void uploadRejectsInvalidFileSignature() {
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", "not-an-image".getBytes());

        assertThrows(BadRequestException.class, () -> service.uploadLogo(file, jwt(), "127.0.0.1"));
    }

    @Test
    void uploadRejectsOversizedFile() {
        MockMultipartFile file = new MockMultipartFile("file", "logo.png", "image/png", new byte[2 * 1024 * 1024 + 1]);

        assertThrows(BadRequestException.class, () -> service.uploadLogo(file, jwt(), "127.0.0.1"));
        verifyNoInteractions(empresaRepository, configRepository);
    }

    private Empresa empresa(Long id) {
        Empresa empresa = new Empresa("EMP-" + id, "Empresa " + id, "empresa-" + id);
        empresa.setId(id);
        return empresa;
    }

    private Jwt jwt() {
        return Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("admin@example.test")
                .claim("idEmpresa", 41L)
                .build();
    }
}