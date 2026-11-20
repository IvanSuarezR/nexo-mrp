package bo.edu.uagrm.nexomrp.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Set;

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

import bo.edu.uagrm.nexomrp.bom.BomDetalleRepository;
import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacion;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush;
import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush.MensajePush;
import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush.Resultado;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/** HU-46: avisos push. Firebase se reemplaza por un doble; lo demás es el código real. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class NotificacionPushIntegrationTest {

    private static final String TOKEN_ANA = "token-de-firebase-del-telefono-de-ana-0001";
    private static final String TOKEN_LUIS = "token-de-firebase-del-telefono-de-luis-0002";

    @Autowired MockMvc mockMvc;
    @Autowired NotificacionService service;
    @Autowired PushService pushService;
    @Autowired NotificacionRepository notificacionRepository;
    @Autowired PreferenciaNotificacionRepository preferenciaRepository;
    @Autowired DispositivoPushRepository dispositivoRepository;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired RolRepository rolRepository;
    @Autowired PermisoRepository permisoRepository;
    @Autowired UnidadMedidaRepository unidadRepository;
    @Autowired ArticuloRepository articuloRepository;
    @Autowired BomDetalleRepository bomDetalleRepository;
    @Autowired BomRepository bomRepository;
    @Autowired ParametroPlanificacionRepository parametroRepository;
    @Autowired AlmacenRepository almacenRepository;
    @Autowired StockRepository stockRepository;

    @MockitoBean EnviadorPush enviador;

    private Articulo articulo;
    private Usuario ana;
    private Usuario luis;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        when(enviador.activo()).thenReturn(true);
        when(enviador.enviar(any(), any())).thenReturn(Resultado.ENVIADO);
        dispositivoRepository.deleteAll();
        notificacionRepository.deleteAll();
        preferenciaRepository.deleteAll();
        stockRepository.deleteAll();
        parametroRepository.deleteAll();
        bomDetalleRepository.deleteAll();
        bomRepository.deleteAll();
        articuloRepository.deleteAll();
        almacenRepository.deleteAll();
        unidadRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();

        Permiso consultar = permisoRepository.save(new Permiso("NOTIFICACIONES", "CONSULTAR"));
        Permiso inventario = permisoRepository.save(new Permiso("INVENTARIO", "CONSULTAR"));
        Permiso mrp = permisoRepository.save(new Permiso("MRP", "CONSULTAR"));
        // Un rol propio de la empresa, con otro nombre: antes no recibía avisos aunque tuviera el permiso.
        Rol supervisor = new Rol("SUPERVISOR_DE_PLANTA");
        supervisor.setPermisos(Set.of(consultar, inventario, mrp));
        supervisor = rolRepository.save(supervisor);
        // Y un rol con el nombre de siempre pero sin el permiso: no debe recibirlos.
        Rol planificadorSinPermiso = rolRepository.save(new Rol("PLANIFICADOR"));

        ana = new Usuario("Ana", "Supervisora", "ana@nexo.test", "hash");
        ana.setRoles(Set.of(supervisor));
        ana = usuarioRepository.save(ana);
        luis = new Usuario("Luis", "Planificador", "luis@nexo.test", "hash");
        luis.setRoles(Set.of(planificadorSinPermiso));
        luis = usuarioRepository.save(luis);

        UnidadMedida unidad = unidadRepository.save(new UnidadMedida("Unidad push", "upu"));
        articulo = articuloRepository.save(new Articulo(unidad, "MAT-PUSH", "Material con quiebre",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        ParametroPlanificacion parametro = new ParametroPlanificacion(articulo);
        parametro.setPuntoReorden(new BigDecimal("10"));
        parametro.setStockSeguridad(new BigDecimal("3"));
        parametroRepository.save(parametro);
        Almacen almacen = almacenRepository.save(new Almacen("Almacén push"));
        Stock stock = new Stock(articulo, almacen);
        stock.setCantidadDisponible(new BigDecimal("2"));
        stockRepository.save(stock);
    }

    @AfterEach
    void limpiar() {
        TenantContext.clear();
    }

    private static RequestPostProcessor como(String email) {
        return user(email).authorities(() -> "PERMISO_NOTIFICACIONES_CONSULTAR");
    }

    private void registrar(String email, String token) throws Exception {
        mockMvc.perform(post("/api/notificaciones/dispositivos").with(como(email))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"plataforma\":\"ANDROID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servicioActivo").value(true))
                .andExpect(jsonPath("$.dispositivos").value(1));
        // El interceptor limpia la empresa al terminar la petición; el servicio se llama después en este hilo.
        TenantContext.setTenantId(1L);
    }

    @Test
    void elQuiebreLlegaAlTelefonoDeQuienTieneElPermisoAunqueSuRolSeLlameDistinto() throws Exception {
        registrar("ana@nexo.test", TOKEN_ANA);

        service.evaluarStockBajo(501L, articulo);

        ArgumentCaptor<MensajePush> mensaje = ArgumentCaptor.forClass(MensajePush.class);
        verify(enviador, timeout(3000)).enviar(eq(TOKEN_ANA), mensaje.capture());
        assertThat(mensaje.getValue().titulo()).isEqualTo("Stock bajo: MAT-PUSH");
        assertThat(mensaje.getValue().critico()).isTrue();
        // Luis tiene un rol PLANIFICADOR sin el permiso: ya no recibe avisos por el nombre del rol.
        assertThat(notificacionRepository.findAll()).extracting(n -> n.getUsuario().getId())
                .containsExactly(ana.getId());
    }

    @Test
    void cadaSalidaQuedaEnLaListaPeroElTelefonoSuenaUnaVezPorArticulo() throws Exception {
        registrar("ana@nexo.test", TOKEN_ANA);

        service.evaluarStockBajo(601L, articulo);
        service.evaluarStockBajo(602L, articulo);
        service.evaluarStockBajo(603L, articulo);

        verify(enviador, after(1500).times(1)).enviar(eq(TOKEN_ANA), any());
        assertThat(notificacionRepository.count()).isEqualTo(3);
    }

    @Test
    void unaCorridaConDecenasDeExcepcionesMandaUnSoloResumen() throws Exception {
        registrar("ana@nexo.test", TOKEN_ANA);

        for (int i = 1; i <= 25; i++) {
            service.registrarExcepcionMrp("77", "E" + i, SeveridadNotificacion.ADVERTENCIA,
                    "Excepción MRP: MAT-PUSH", "Liberación vencida " + i, articulo, "/mrp/ejecucion");
        }
        service.notificarCorridaMrp(77L, "MRP-2026-S47", 25, 4);

        ArgumentCaptor<MensajePush> mensaje = ArgumentCaptor.forClass(MensajePush.class);
        verify(enviador, after(1500).times(1)).enviar(eq(TOKEN_ANA), mensaje.capture());
        assertThat(mensaje.getValue().titulo()).isEqualTo("Corrida MRP-2026-S47: 25 excepciones");
        assertThat(mensaje.getValue().cuerpo()).startsWith("4 órdenes debían liberarse antes de hoy");
        assertThat(notificacionRepository.count()).isEqualTo(26);
    }

    @Test
    void unTelefonoQueYaNoRecibeSeQuitaSolo() throws Exception {
        registrar("ana@nexo.test", TOKEN_ANA);
        when(enviador.enviar(eq(TOKEN_ANA), any())).thenReturn(Resultado.TOKEN_INVALIDO);

        mockMvc.perform(post("/api/notificaciones/dispositivos/prueba").with(como("ana@nexo.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dispositivos").value(1))
                .andExpect(jsonPath("$.enviados").value(0));

        assertThat(dispositivoRepository.findByToken(TOKEN_ANA)).isEmpty();
    }

    @Test
    void elMismoTelefonoPasaALaCuentaQueInicioSesionYSeQuitaAlCerrarla() throws Exception {
        registrar("ana@nexo.test", TOKEN_LUIS);
        registrar("luis@nexo.test", TOKEN_LUIS);

        assertThat(dispositivoRepository.findAll()).singleElement()
                .extracting(DispositivoPush::getIdUsuario).isEqualTo(luis.getId());
        mockMvc.perform(get("/api/notificaciones/dispositivos").with(como("ana@nexo.test")))
                .andExpect(jsonPath("$.dispositivos").value(0));

        mockMvc.perform(post("/api/notificaciones/dispositivos/quitar").with(como("luis@nexo.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + TOKEN_LUIS + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dispositivos").value(0));
        assertThat(dispositivoRepository.count()).isZero();
    }

    @Test
    void cualquierCuentaRegistraSuTelefonoPeroSoloLeLlegaLoQueSusPermisosDejan() throws Exception {
        // Como en cualquier app: Luis, sin el permiso de ver alertas, también registra su teléfono.
        mockMvc.perform(post("/api/notificaciones/dispositivos").with(user("luis@nexo.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + TOKEN_LUIS + "\",\"plataforma\":\"ANDROID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dispositivos").value(1));
        registrar("ana@nexo.test", TOKEN_ANA);

        service.evaluarStockBajo(701L, articulo);

        verify(enviador, timeout(3000)).enviar(eq(TOKEN_ANA), any());
        verify(enviador, after(800).never()).enviar(eq(TOKEN_LUIS), any());
    }

    @Test
    void elAlmacenRecibeElStockPeroNoElResumenDelMrp() throws Exception {
        TenantContext.setTenantId(1L);
        Permiso consultar = permisoRepository.findByModuloAndAccion("NOTIFICACIONES", "CONSULTAR").orElseThrow();
        Permiso inventario = permisoRepository.findByModuloAndAccion("INVENTARIO", "CONSULTAR").orElseThrow();
        Rol almacenero = new Rol("ALMACENERO");
        almacenero.setPermisos(Set.of(consultar, inventario));
        almacenero = rolRepository.save(almacenero);
        Usuario jhonny = new Usuario("Jhonny", "Almacén", "jhonny@nexo.test", "hash");
        jhonny.setRoles(Set.of(almacenero));
        usuarioRepository.save(jhonny);
        registrar("jhonny@nexo.test", TOKEN_LUIS);

        service.notificarCorridaMrp(88L, "MRP-2026-S48", 3, 0);
        verify(enviador, after(800).never()).enviar(eq(TOKEN_LUIS), any());

        service.evaluarStockBajo(702L, articulo);
        verify(enviador, timeout(3000)).enviar(eq(TOKEN_LUIS), any());
    }

    @Test
    void sinFirebaseNoSeEnviaNada() {
        TenantContext.setTenantId(1L);
        when(enviador.activo()).thenReturn(false);
        pushService.registrar(ana.getId(), TOKEN_ANA, "ANDROID");
        service.evaluarStockBajo(703L, articulo);

        verify(enviador, after(800).never()).enviar(any(), any());
        assertThat(notificacionRepository.count()).isEqualTo(1);
    }
}
