package bo.edu.uagrm.nexomrp.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush;
import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush.MensajePush;
import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush.Resultado;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

/** HU-46: el Super Admin también recibe avisos en el teléfono, los de la plataforma. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AvisosPlataformaIntegrationTest {

    private static final String PLATAFORMA = "plataforma-avisos@nexo.test";
    private static final String TOKEN = "token-de-firebase-del-telefono-del-super-admin-0001";
    private static final AtomicLong SECUENCIA = new AtomicLong(9700);

    @MockitoBean EnviadorPush enviador;
    @Autowired MockMvc mockMvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired DispositivoPushRepository dispositivos;
    @Autowired PlanSuscripcionRepository planes;

    @BeforeEach
    void setUp() {
        when(enviador.activo()).thenReturn(true);
        when(enviador.enviar(any(), any())).thenReturn(Resultado.ENVIADO);
        dispositivos.deleteAll();
        usuarios.findByEmailIgnoreCase(PLATAFORMA).orElseGet(() -> {
            Usuario cuenta = new Usuario("Paola", "Plataforma", PLATAFORMA, "hash");
            cuenta.setTipoUsuario("SUPER_ADMIN");
            cuenta.setEmpresaId(null);
            return usuarios.save(cuenta);
        });
    }

    @AfterEach
    void limpiar() {
        dispositivos.deleteAll();
    }

    private static RequestPostProcessor superAdmin() {
        return user(PLATAFORMA).roles("SUPER_ADMIN");
    }

    private void registrarTelefono() throws Exception {
        mockMvc.perform(post("/api/saas/superadmin/dispositivos").with(superAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + TOKEN + "\",\"plataforma\":\"ANDROID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servicioActivo").value(true))
                .andExpect(jsonPath("$.dispositivos").value(1));
    }

    @Test
    void elSuperAdminRegistraSuTelefonoSinEmpresaYRecibeElAvisoDePrueba() throws Exception {
        registrarTelefono();
        assertThat(dispositivos.findByToken(TOKEN)).get()
                .satisfies(d -> assertThat(d.getIdEmpresa()).isNull());

        mockMvc.perform(post("/api/saas/superadmin/dispositivos/prueba").with(superAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enviados").value(1));
    }

    @Test
    void unaEmpresaNuevaLeLlegaAlTelefonoDelSuperAdmin() throws Exception {
        registrarTelefono();
        long n = SECUENCIA.incrementAndGet();
        Long gratis = planes.findByNombreIgnoreCase("GRATIS").orElseThrow().getId();
        mockMvc.perform(post("/api/saas/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nit":"NIT-AVISO-%d","razonSocial":"Carpintería Avisos %d","planId":%d,
                                 "adminNombre":"Rita","adminApellido":"Ortiz","adminEmail":"rita-%d@avisos.test",
                                 "adminPassword":"Password123!","ciudad":"Santa Cruz"}
                                """.formatted(n, n, gratis, n)))
                .andExpect(status().isCreated());

        ArgumentCaptor<MensajePush> mensaje = ArgumentCaptor.forClass(MensajePush.class);
        verify(enviador, timeout(3000)).enviar(eq(TOKEN), mensaje.capture());
        assertThat(mensaje.getValue().titulo()).isEqualTo("Empresa nueva: Carpintería Avisos " + n);
        assertThat(mensaje.getValue().cuerpo()).contains("plan Gratis");
        assertThat(mensaje.getValue().ruta()).isEqualTo(AvisosPlataforma.RUTA_EMPRESAS);
    }

    @Test
    void unaCuentaDeEmpresaNoUsaElRegistroDeLaPlataforma() throws Exception {
        mockMvc.perform(post("/api/saas/superadmin/dispositivos").with(user("rosa@empresa.test").roles("ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + TOKEN + "\",\"plataforma\":\"ANDROID\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void elPlanSeLeeComoEnLaConsola() {
        assertThat(AvisosPlataforma.plan("BASICO")).isEqualTo("Básico");
        assertThat(AvisosPlataforma.plan("AVANZADO")).isEqualTo("Avanzado");
        assertThat(AvisosPlataforma.plan("PREMIUM")).isEqualTo("Premium");
    }
}
