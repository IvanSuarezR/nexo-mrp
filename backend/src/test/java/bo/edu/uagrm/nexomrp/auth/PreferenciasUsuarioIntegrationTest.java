package bo.edu.uagrm.nexomrp.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;

/** Cada persona elige su apariencia (claro, oscuro, del sistema o la de la empresa) y la conserva. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PreferenciasUsuarioIntegrationTest {

    private static final AtomicLong SECUENCIA = new AtomicLong(9500);

    @Autowired private MockMvc mockMvc;
    @Autowired private PlanSuscripcionRepository planes;

    private String token;

    @BeforeEach
    void registrar() throws Exception {
        long n = SECUENCIA.incrementAndGet();
        long plan = planes.findByNombreIgnoreCase("GRATIS").orElseThrow().getId();
        String cuerpo = mockMvc.perform(post("/api/saas/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nit":"NIT-TEMA-%d","razonSocial":"Textil %d","planId":%d,"adminNombre":"Eva",
                                 "adminApellido":"Paz","adminEmail":"eva-%d@tema.test","adminPassword":"Password123!"}
                                """.formatted(n, n, plan, n)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        token = JsonPath.read(cuerpo, "$.accessToken");
    }

    @Test
    @DisplayName("Sin elección usa la de la empresa; guarda oscuro y vuelve a la de la empresa")
    void guardaLaApariencia() throws Exception {
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.tema").value("EMPRESA"));

        preferir("OSCURO").andExpect(status().isOk()).andExpect(jsonPath("$.tema").value("OSCURO"));
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.tema").value("OSCURO"));

        preferir("EMPRESA").andExpect(status().isOk()).andExpect(jsonPath("$.tema").value("EMPRESA"));
        preferir("AZUL").andExpect(status().isBadRequest());
    }

    private ResultActions preferir(String tema) throws Exception {
        return mockMvc.perform(put("/api/auth/me/preferencias").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"tema\":\"" + tema + "\"}"));
    }
}
