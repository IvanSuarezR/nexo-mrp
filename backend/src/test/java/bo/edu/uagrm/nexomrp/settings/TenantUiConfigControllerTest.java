package bo.edu.uagrm.nexomrp.settings;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;

import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.ConfigResponse;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TenantUiConfigControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TenantUiConfigService configService;

    @Test
    void authenticatedTenantCanReadConfig() throws Exception {
        when(configService.getCurrent()).thenReturn(response());

        mockMvc.perform(get("/api/tenant/ui-config")
                .with(SecurityMockMvcRequestPostProcessors.jwt()
                    .jwt(jwt -> jwt.subject("planner@example.test").claim("empresaId", 1L))
                    .authorities(() -> "ROLE_PLANIFICADOR")))
                .andExpect(status().isOk());

        verify(configService).getCurrent();
    }

    @Test
    void nonAdminCannotUpdateConfig() throws Exception {
        mockMvc.perform(put("/api/tenant/ui-config")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(jwt -> jwt.subject("planner@example.test").claim("empresaId", 1L))
                                .authorities(() -> "ROLE_PLANIFICADOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdate()))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorCanUpdateConfig() throws Exception {
        when(configService.updateCurrent(any(), any(), any())).thenReturn(response());

        mockMvc.perform(put("/api/tenant/ui-config")
                .with(SecurityMockMvcRequestPostProcessors.jwt()
                    .jwt(jwt -> jwt.subject("admin@example.test").claim("empresaId", 1L))
                    .authorities(() -> "ROLE_ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdate()))
                .andExpect(status().isOk());

        verify(configService).updateCurrent(any(), any(), any());
    }

    private ConfigResponse response() {
        return new ConfigResponse("#2563EB", "#0F172A", "#F59E0B", "CLARO", "es",
                "LATERAL", false, Map.of(), false, null, null, null, "Empresa de prueba");
    }

    private String validUpdate() {
        return """
                {
                  "colorPrimario": "#2563EB",
                  "colorSecundario": "#0F172A",
                  "colorAcento": "#F59E0B",
                  "modoTema": "CLARO",
                  "idiomaDefecto": "es",
                  "posicionMenu": "LATERAL",
                  "menuColapsado": false,
                  "itemsMenu": {}
                }
                """;
    }
}