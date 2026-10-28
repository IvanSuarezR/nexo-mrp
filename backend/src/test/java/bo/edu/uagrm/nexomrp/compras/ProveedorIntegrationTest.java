package bo.edu.uagrm.nexomrp.compras;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.bom.BomDetalleRepository;
import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/**
 * Pruebas de integración de HU-25 (gestión de proveedores): CRUD, baja lógica, multi-tenant,
 * permisos y artículos suministrados con precio y tiempo de entrega.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProveedorIntegrationTest {

    private static final String PROVEEDORES = "/api/proveedores";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProveedorRepository proveedorRepository;

    @Autowired
    private ArticuloProveedorRepository articuloProveedorRepository;

    @Autowired
    private BomDetalleRepository bomDetalleRepository;

    @Autowired
    private BomRepository bomRepository;

    @Autowired
    private ParametroPlanificacionRepository parametroPlanificacionRepository;

    @Autowired
    private ArticuloRepository articuloRepository;

    @Autowired
    private UnidadMedidaRepository unidadMedidaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PermisoRepository permisoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private UnidadMedida unidad;
    private Articulo tornillo;
    private Articulo madera;

    private String tokenComprador;
    private String tokenCompradorTenant2;
    private String tokenAlmacenero;

    @BeforeEach
    void setUp() throws Exception {
        TenantContext.setTenantId(1L);
        articuloProveedorRepository.deleteAll();
        proveedorRepository.deleteAll();
        parametroPlanificacionRepository.deleteAll();
        bomDetalleRepository.deleteAll();
        bomRepository.deleteAll();
        articuloRepository.deleteAll();
        unidadMedidaRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();

        Permiso consultar = permisoRepository.save(new Permiso("PROVEEDORES", "CONSULTAR"));
        Permiso crear = permisoRepository.save(new Permiso("PROVEEDORES", "CREAR"));
        Permiso editar = permisoRepository.save(new Permiso("PROVEEDORES", "EDITAR"));
        Permiso desactivar = permisoRepository.save(new Permiso("PROVEEDORES", "DESACTIVAR"));

        Rol comprador = new Rol("COMPRADOR");
        comprador.setPermisos(Set.of(consultar, crear, editar, desactivar));
        comprador = rolRepository.save(comprador);

        Rol almacenero = new Rol("ALMACENERO");
        almacenero.setPermisos(Set.of(consultar));
        almacenero = rolRepository.save(almacenero);

        Usuario usuarioComprador = new Usuario("Carlos", "Comprador", "comprador@nexomrp.com",
            passwordEncoder.encode("Pass123!"));
        usuarioComprador.setEmpresaId(1L);
        usuarioComprador.setRoles(Set.of(comprador));
        usuarioRepository.save(usuarioComprador);

        Usuario usuarioCompradorT2 = new Usuario("Carlos2", "Comprador2", "comprador2@nexomrp.com",
            passwordEncoder.encode("Pass123!"));
        usuarioCompradorT2.setEmpresaId(2L);
        usuarioCompradorT2.setRoles(Set.of(comprador));
        usuarioRepository.save(usuarioCompradorT2);

        Usuario usuarioAlmacenero = new Usuario("Ana", "Almacen", "almacen@nexomrp.com",
            passwordEncoder.encode("Pass123!"));
        usuarioAlmacenero.setEmpresaId(1L);
        usuarioAlmacenero.setRoles(Set.of(almacenero));
        usuarioRepository.save(usuarioAlmacenero);

        tokenComprador = obtenerToken("comprador@nexomrp.com", "Pass123!");
        tokenCompradorTenant2 = obtenerToken("comprador2@nexomrp.com", "Pass123!");
        tokenAlmacenero = obtenerToken("almacen@nexomrp.com", "Pass123!");
        TenantContext.setTenantId(1L);

        unidad = unidadMedidaRepository.save(new UnidadMedida("Pieza", "PZA"));
        tornillo = crearArticulo(unidad, "ART-TORNILLO", 1L);
        madera = crearArticulo(unidad, "ART-MADERA", 1L);
    }

    // ------------------------------------------------------------- proveedores

    @Test
    void crear_devuelve201ConLeadTimePorDefecto() throws Exception {
        mockMvc.perform(post(PROVEEDORES)
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoProveedor("Aceros del Sur SRL", "Juan Perez", null, null)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.razonSocial").value("Aceros del Sur SRL"))
            .andExpect(jsonPath("$.leadTimeDias").value(1))
            .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void crear_conLeadTimeExplicito_loRespeta() throws Exception {
        mockMvc.perform(post(PROVEEDORES)
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"razonSocial\":\"Maderas SA\",\"leadTimeDias\":15}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.leadTimeDias").value(15));
    }

    @Test
    void crear_sinRazonSocial_devuelve400() throws Exception {
        mockMvc.perform(post(PROVEEDORES)
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contacto\":\"Sin nombre\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void crear_razonSocialDuplicadaIgnorandoMayusculas_devuelve409() throws Exception {
        crearProveedor("Aceros del Sur SRL");

        mockMvc.perform(post(PROVEEDORES)
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoProveedor("aceros del sur srl", null, null, null)))
            .andExpect(status().isConflict());
    }

    @Test
    void crear_emailInvalido_devuelve400() throws Exception {
        mockMvc.perform(post(PROVEEDORES)
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoProveedor("Proveedor X", null, "no-es-email", null)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void crear_leadTimeNegativo_devuelve400() throws Exception {
        mockMvc.perform(post(PROVEEDORES)
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"razonSocial\":\"Proveedor Y\",\"leadTimeDias\":-3}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void listar_filtraPorRazonSocialYActivo() throws Exception {
        crearProveedor("Aceros del Sur SRL");
        crearProveedor("Maderas Norte SA");
        Proveedor inactivo = crearProveedor("Aceros Inactivos");
        inactivo.setActivo(false);
        proveedorRepository.save(inactivo);

        mockMvc.perform(get(PROVEEDORES)
                .header("Authorization", bearer(tokenAlmacenero))
                .param("razonSocial", "aceros"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get(PROVEEDORES)
                .header("Authorization", bearer(tokenAlmacenero))
                .param("razonSocial", "aceros")
                .param("activo", "false"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].razonSocial").value("Aceros Inactivos"));
    }

    @Test
    void obtener_proveedorDeOtroTenant_devuelve404() throws Exception {
        Long id = crearProveedor("Aceros del Sur SRL").getId();

        mockMvc.perform(get(PROVEEDORES + "/" + id)
                .header("Authorization", bearer(tokenComprador)))
            .andExpect(status().isOk());

        mockMvc.perform(get(PROVEEDORES + "/" + id)
                .header("Authorization", bearer(tokenCompradorTenant2)))
            .andExpect(status().isNotFound());
    }

    @Test
    void actualizar_cambiaLosDatos() throws Exception {
        Long id = crearProveedor("Aceros del Sur SRL").getId();

        mockMvc.perform(put(PROVEEDORES + "/" + id)
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoProveedor("Aceros del Sur S.A.", "Nuevo Contacto", "contacto@aceros.bo", "20")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.razonSocial").value("Aceros del Sur S.A."))
            .andExpect(jsonPath("$.contacto").value("Nuevo Contacto"))
            .andExpect(jsonPath("$.email").value("contacto@aceros.bo"))
            .andExpect(jsonPath("$.leadTimeDias").value(20));
    }

    @Test
    void actualizar_aRazonSocialYaExistente_devuelve409() throws Exception {
        crearProveedor("Aceros del Sur SRL");
        Long id = crearProveedor("Maderas Norte SA").getId();

        mockMvc.perform(put(PROVEEDORES + "/" + id)
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoProveedor("Aceros del Sur SRL", null, null, null)))
            .andExpect(status().isConflict());
    }

    @Test
    void desactivar_yActivar_cambianElEstado() throws Exception {
        Long id = crearProveedor("Aceros del Sur SRL").getId();

        mockMvc.perform(delete(PROVEEDORES + "/" + id)
                .header("Authorization", bearer(tokenComprador)))
            .andExpect(status().isNoContent());

        mockMvc.perform(get(PROVEEDORES + "/" + id)
                .header("Authorization", bearer(tokenComprador)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activo").value(false));

        mockMvc.perform(put(PROVEEDORES + "/" + id + "/activar")
                .header("Authorization", bearer(tokenComprador)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void almacenero_soloConsulta_noPuedeEscribir() throws Exception {
        mockMvc.perform(get(PROVEEDORES).header("Authorization", bearer(tokenAlmacenero)))
            .andExpect(status().isOk());

        mockMvc.perform(post(PROVEEDORES)
                .header("Authorization", bearer(tokenAlmacenero))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoProveedor("Proveedor Bloqueado", null, null, null)))
            .andExpect(status().isForbidden());
    }

    // ------------------------------------------------- artículos suministrados

    @Test
    void asociarArticulo_guardaPrecioYTiempoDeEntrega() throws Exception {
        Long idProveedor = crearProveedor("Aceros del Sur SRL").getId();

        MvcResult result = mockMvc.perform(post(PROVEEDORES + "/" + idProveedor + "/articulos")
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoAsociacion(tornillo.getId(), "12.5000", 7, true)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.codigoArticulo").value("ART-TORNILLO"))
            .andExpect(jsonPath("$.tiempoEntregaDias").value(7))
            .andExpect(jsonPath("$.esPredeterminado").value(true))
            .andReturn();

        assertEquals(0, decimal(result, "$.precioUnitario").compareTo(new BigDecimal("12.5000")));
    }

    @Test
    void asociarArticulo_duplicado_devuelve409() throws Exception {
        Long idProveedor = crearProveedor("Aceros del Sur SRL").getId();
        asociarArticulo(idProveedor, tornillo.getId(), "10", 5, false);

        mockMvc.perform(post(PROVEEDORES + "/" + idProveedor + "/articulos")
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoAsociacion(tornillo.getId(), "11", 6, false)))
            .andExpect(status().isConflict());
    }

    @Test
    void asociarArticuloInactivo_devuelve400() throws Exception {
        Long idProveedor = crearProveedor("Aceros del Sur SRL").getId();
        tornillo.setActivo(false);
        articuloRepository.save(tornillo);

        mockMvc.perform(post(PROVEEDORES + "/" + idProveedor + "/articulos")
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoAsociacion(tornillo.getId(), "10", 5, false)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void asociarArticuloInexistente_devuelve404() throws Exception {
        Long idProveedor = crearProveedor("Aceros del Sur SRL").getId();

        mockMvc.perform(post(PROVEEDORES + "/" + idProveedor + "/articulos")
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoAsociacion(999999L, "10", 5, false)))
            .andExpect(status().isNotFound());
    }

    @Test
    void asociarArticuloDeOtroTenant_devuelve404() throws Exception {
        Long idProveedor = crearProveedor("Aceros del Sur SRL").getId();
        TenantContext.setTenantId(2L);
        Articulo ajeno;
        try {
            ajeno = articuloRepository.save(new Articulo(2L, unidad, "ART-AJENO", "Artículo de otra empresa",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 3, BigDecimal.TEN));
        } finally {
            TenantContext.clear();
        }

        try {
            mockMvc.perform(post(PROVEEDORES + "/" + idProveedor + "/articulos")
                    .header("Authorization", bearer(tokenComprador))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(cuerpoAsociacion(ajeno.getId(), "10", 5, false)))
                .andExpect(status().isNotFound());
        } finally {
            TenantContext.setTenantId(2L);
            try {
                articuloRepository.delete(ajeno);
            } finally {
                TenantContext.clear();
            }
        }
    }

    @Test
    void predeterminado_esUnicoPorArticulo() throws Exception {
        Long aceros = crearProveedor("Aceros del Sur SRL").getId();
        Long maderas = crearProveedor("Maderas Norte SA").getId();

        Long primeraId = asociarArticulo(aceros, tornillo.getId(), "10", 5, true);
        Long segundaId = asociarArticulo(maderas, tornillo.getId(), "9.5", 4, true);

        // Al marcar el segundo, el primero deja de ser predeterminado.
        TenantContext.setTenantId(1L);
        ArticuloProveedor primera = articuloProveedorRepository.findById(primeraId).orElseThrow();
        ArticuloProveedor segunda = articuloProveedorRepository.findById(segundaId).orElseThrow();
        assertFalse(primera.isEsPredeterminado());
        assertTrue(segunda.isEsPredeterminado());
        assertEquals(1, articuloProveedorRepository.predeterminadosDeArticulo(1L, tornillo.getId()).size());
    }

    @Test
    void actualizarArticulo_cambiaPrecioTiempoYPredeterminado() throws Exception {
        Long idProveedor = crearProveedor("Aceros del Sur SRL").getId();
        Long idAsociacion = asociarArticulo(idProveedor, tornillo.getId(), "10", 5, false);

        MvcResult result = mockMvc.perform(put(PROVEEDORES + "/" + idProveedor + "/articulos/" + idAsociacion)
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"precioUnitario\":8.7500,\"tiempoEntregaDias\":3,\"esPredeterminado\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tiempoEntregaDias").value(3))
            .andExpect(jsonPath("$.esPredeterminado").value(true))
            .andReturn();

        assertEquals(0, decimal(result, "$.precioUnitario").compareTo(new BigDecimal("8.7500")));
    }

    @Test
    void eliminarArticulo_loQuitaDelProveedor() throws Exception {
        Long idProveedor = crearProveedor("Aceros del Sur SRL").getId();
        Long idAsociacion = asociarArticulo(idProveedor, tornillo.getId(), "10", 5, false);

        mockMvc.perform(delete(PROVEEDORES + "/" + idProveedor + "/articulos/" + idAsociacion)
                .header("Authorization", bearer(tokenComprador)))
            .andExpect(status().isNoContent());

        mockMvc.perform(get(PROVEEDORES + "/" + idProveedor + "/articulos")
                .header("Authorization", bearer(tokenComprador)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void listarArticulos_incluyeLosAsociados() throws Exception {
        Long idProveedor = crearProveedor("Aceros del Sur SRL").getId();
        asociarArticulo(idProveedor, tornillo.getId(), "10", 5, false);
        asociarArticulo(idProveedor, madera.getId(), "25", 9, false);

        mockMvc.perform(get(PROVEEDORES + "/" + idProveedor + "/articulos")
                .header("Authorization", bearer(tokenComprador)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].codigoArticulo").value("ART-MADERA"))
            .andExpect(jsonPath("$[1].codigoArticulo").value("ART-TORNILLO"));
    }

    @Test
    void operarArticulosDeProveedorAjeno_alTenant_devuelve404() throws Exception {
        Long idProveedor = crearProveedor("Aceros del Sur SRL").getId();

        mockMvc.perform(get(PROVEEDORES + "/" + idProveedor + "/articulos")
                .header("Authorization", bearer(tokenCompradorTenant2)))
            .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ apoyo

    private Articulo crearArticulo(UnidadMedida unidadMedida, String codigo, Long idEmpresa) {
        Articulo articulo = new Articulo(unidadMedida, codigo, "Artículo " + codigo,
            TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 5, BigDecimal.valueOf(50));
        articulo.setIdEmpresa(idEmpresa);
        return articuloRepository.save(articulo);
    }

    private Proveedor crearProveedor(String razonSocial) {
        Proveedor proveedor = new Proveedor(razonSocial);
        proveedor.setEmpresaId(1L);
        return proveedorRepository.save(proveedor);
    }

    private Long asociarArticulo(Long idProveedor, Long idArticulo, String precio, int tiempo, boolean predeterminado)
            throws Exception {
        MvcResult result = mockMvc.perform(post(PROVEEDORES + "/" + idProveedor + "/articulos")
                .header("Authorization", bearer(tokenComprador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoAsociacion(idArticulo, precio, tiempo, predeterminado)))
            .andExpect(status().isCreated())
            .andReturn();
        Number id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private String cuerpoProveedor(String razonSocial, String contacto, String email, String leadTime) {
        StringBuilder json = new StringBuilder("{")
            .append("\"razonSocial\":\"").append(razonSocial).append("\"");
        if (contacto != null) {
            json.append(",\"contacto\":\"").append(contacto).append("\"");
        }
        if (email != null) {
            json.append(",\"email\":\"").append(email).append("\"");
        }
        if (leadTime != null) {
            json.append(",\"leadTimeDias\":").append(leadTime);
        }
        return json.append("}").toString();
    }

    private String cuerpoAsociacion(Long idArticulo, String precio, int tiempo, boolean predeterminado) {
        return "{"
            + "\"idArticulo\":" + idArticulo
            + ",\"precioUnitario\":" + precio
            + ",\"tiempoEntregaDias\":" + tiempo
            + ",\"esPredeterminado\":" + predeterminado
            + "}";
    }

    private BigDecimal decimal(MvcResult result, String path) throws Exception {
        Object valor = JsonPath.read(result.getResponse().getContentAsString(), path);
        return new BigDecimal(String.valueOf((Object) valor));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String obtenerToken(String email, String password) throws Exception {
        String jsonLogin = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    @AfterEach
    void tearDown() {
        TenantContext.setTenantId(1L);
        articuloProveedorRepository.deleteAll();
        proveedorRepository.deleteAll();
        articuloRepository.deleteAll();
        unidadMedidaRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();
    }
    @AfterEach
    void limpiarTenantContextTest() {
        TenantContext.clear();
    }

}
