package bo.edu.uagrm.nexomrp.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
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
    private ApplicationEventPublisher eventPublisher;

    private TenantUiConfigService service;

    @BeforeEach
    void setUp() {
        service = new TenantUiConfigService(
            configRepository, empresaRepository, usuarioRepository, eventPublisher);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void getCurrentUsesOnlyTenantFromSecurityContext() {
        Empresa empresa = empresa(41L);
        TenantContext.setTenantId(41L);
        when(empresaRepository.findById(41L)).thenReturn(Optional.of(empresa));
        when(configRepository.findByIdEmpresa(41L)).thenReturn(Optional.empty());

        TenantUiConfigDtos.ConfigResponse response = service.getCurrent();

        assertEquals("#2563EB", response.colorPrimario());
        assertEquals("es", response.idiomaDefecto());
        verify(configRepository).findByIdEmpresa(41L);
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    void getCurrentDoesNotReadAnotherTenantConfiguration() {
        Empresa empresa = empresa(41L);
        TenantContext.setTenantId(41L);
        when(empresaRepository.findById(41L)).thenReturn(Optional.of(empresa));
        when(configRepository.findByIdEmpresa(41L)).thenReturn(Optional.empty());

        service.getCurrent();

        verify(configRepository).findByIdEmpresa(41L);
    }

    @Test
    void validatesContrastUsingTheAutomaticallySelectedForeground() {
        assertEquals("#000000", TenantUiConfigService.contrastText("#FFFF00"));
        assertEquals(19.56, TenantUiConfigService.contrastRatio("#FFFF00", "#000000"), 0.01);
        assertEquals(1.0, TenantUiConfigService.contrastRatio("#FFFFFF", "#FFFFFF"), 0.01);
        assertEquals(false, TenantUiConfigService.contrastRatio("#FFFFFF", "#FFFFFF") >= 4.5);
        assertEquals("#FFFFFF", TenantUiConfigService.contrastText("#175A37"));
        assertEquals(true, TenantUiConfigService.hasReadableForeground("#175A37"));
        assertEquals(false, TenantUiConfigService.hasReadableForeground("not-a-color"));
    }

    @Test
    void normalizesCollapsedStateForTopNavigation() {
        assertEquals(false, TenantUiConfigService.normalizedMenuCollapsed("SUPERIOR", true));
        assertEquals(true, TenantUiConfigService.normalizedMenuCollapsed("LATERAL", true));
    }

    @Test
    void unknownPublicHostGetsNeutralBrandingWithoutDemoFallback() {
        when(empresaRepository.findByDominioSlug("unknown")).thenReturn(Optional.empty());

        TenantUiConfigDtos.PublicConfigResponse response = service.getPublicByHost("unknown.example.test");

        assertEquals("#475569", response.colorPrimario());
        assertEquals("#334155", response.colorSecundario());
        assertEquals("#E2E8F0", response.colorAcento());
        assertEquals(false, response.logoDisponible());
        assertEquals(null, response.logoUrl());
        verify(empresaRepository).findByDominioSlug("unknown");
        when(empresaRepository.findByDominioSlug("localhost")).thenReturn(Optional.empty());
        TenantUiConfigDtos.PublicConfigResponse localResponse = service.getPublicByHost("localhost:4200");
        assertEquals("#475569", localResponse.colorPrimario());
        verify(empresaRepository).findByDominioSlug("localhost");
        verifyNoInteractions(configRepository);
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

    @Test
    void rejectsMaliciousSvgContent() {
        String[] maliciousSvgs = {
            "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>",
            "<svg xmlns=\"http://www.w3.org/2000/svg\" onload=\"alert(1)\"/>",
            "<svg xmlns=\"http://www.w3.org/2000/svg\"><foreignObject><div/></foreignObject></svg>",
            "<!DOCTYPE svg [<!ENTITY ext SYSTEM \"file:///etc/passwd\">]><svg>&ext;</svg>",
            "<svg xmlns=\"http://www.w3.org/2000/svg\"><image href=\"https://example.test/x.png\"/></svg>",
            "<svg xmlns=\"http://www.w3.org/2000/svg\"><image src=\"https://example.test/x.png\"/></svg>",
            "<svg xmlns=\"http://www.w3.org/2000/svg\"><a href=\"javascript:alert(1)\"/></svg>",
            "<svg xmlns=\"http://www.w3.org/2000/svg\"><image href=\"data:image/svg+xml,abc\"/></svg>",
        };

        for (String svg : maliciousSvgs) {
            assertThrows(BadRequestException.class,
                    () -> TenantUiConfigService.detectLogoType(svg.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    svg);
        }
    }

    @Test
    void acceptsSafeSvgWithInternalReferences() {
        String safeSvg = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 20 20">
                  <defs><path id="mark" d="M1 1h10v10z"/></defs>
                  <use href="#mark"/>
                </svg>
                """;

        assertDoesNotThrow(() ->
                TenantUiConfigService.detectLogoType(safeSvg.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private Empresa empresa(Long id) {
        Empresa empresa = new Empresa("EMP-" + id, "Empresa " + id, "empresa-" + id, "MANUFACTURA", "10203040" + id);
        empresa.setId(id);
        return empresa;
    }

    private Jwt jwt() {
        return Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("admin@example.test")
                .claim("empresaId", 41L)
                .build();
    }
}