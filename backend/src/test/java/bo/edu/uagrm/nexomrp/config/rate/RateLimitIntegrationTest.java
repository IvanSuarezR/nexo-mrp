package bo.edu.uagrm.nexomrp.config.rate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = {
        "app.rate-limit.enabled=true",
        "app.rate-limit.max-requests=2",
        "app.password-recovery.rate-limit.max-requests=2",
        "app.password-recovery.rate-limit.window=PT1M",
        "app.rate-limit.window=PT1M"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RateLimitIntegrationTest {

    private static final String IP = "203.0.113.77";
    private static final String IP_CUPO = "203.0.113.88";
    private static final String OTRA_IP = "198.51.100.24";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Los endpoints públicos limitan por IP y responden 429 al exceder el máximo")
    void endpointsPublicos_limitanPorIp() throws Exception {
        List<String> endpoints = List.of(
                "/api/auth/login",
                "/api/auth/recuperar-password",
                "/api/auth/confirmar-recuperacion",
                "/api/saas/registro",
                "/api/saas/pagos/crear-intent",
                "/api/saas/pagos/info-qr");

        for (String endpoint : endpoints) {
            assertThat(solicitar(endpoint, IP).getResponse().getStatus()).isEqualTo(400);
            assertThat(solicitar(endpoint, IP).getResponse().getStatus()).isEqualTo(400);

            MvcResult bloqueada = solicitar(endpoint, IP);
            assertThat(bloqueada.getResponse().getStatus()).isEqualTo(429);
            assertThat(bloqueada.getResponse().getHeader("Retry-After")).isNotBlank();
            assertThat(bloqueada.getResponse().getContentAsString())
                    .contains("Demasiadas solicitudes");
        }
    }

    @Test
    @DisplayName("Una IP distinta conserva su propio cupo")
    void otraIp_conservaSuPropioCupo() throws Exception {
        solicitar("/api/auth/login", IP_CUPO);
        solicitar("/api/auth/login", IP_CUPO);
        assertThat(solicitar("/api/auth/login", IP_CUPO).getResponse().getStatus()).isEqualTo(429);
        assertThat(solicitar("/api/auth/login", OTRA_IP).getResponse().getStatus()).isEqualTo(400);
    }

    private MvcResult solicitar(String endpoint, String ip) throws Exception {
        MockHttpServletRequestBuilder builder = switch (endpoint) {
            case "/api/saas/pagos/info-qr" -> get(endpoint);
            case "/api/auth/login", "/api/auth/recuperar-password", "/api/auth/confirmar-recuperacion",
                    "/api/saas/registro", "/api/saas/pagos/crear-intent" ->
                    post(endpoint)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}");
            default -> throw new IllegalArgumentException("Endpoint no soportado: " + endpoint);
        };
        return mockMvc.perform(builder.with(request -> {
            request.setRemoteAddr(ip);
            return request;
        })).andReturn();
    }
}
