package bo.edu.uagrm.nexomrp.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import bo.edu.uagrm.nexomrp.compras.ArticuloProveedor;
import bo.edu.uagrm.nexomrp.compras.ArticuloProveedorRepository;
import bo.edu.uagrm.nexomrp.compras.Proveedor;
import bo.edu.uagrm.nexomrp.compras.ProveedorRepository;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/** La clase ABC mide el impacto económico (HU-06): consumo anual por costo, no unidades sueltas. */
@SpringBootTest
@ActiveProfiles("test")
class AbcPorValorIntegrationTest {

    private static final Long EMPRESA = 7701L;

    @Autowired
    private CatalogService catalogService;

    @Autowired
    private ArticuloRepository articuloRepository;

    @Autowired
    private UnidadMedidaRepository unidadMedidaRepository;

    @Autowired
    private ProveedorRepository proveedorRepository;

    @Autowired
    private ArticuloProveedorRepository articuloProveedorRepository;

    private UnidadMedida unidad;
    private Articulo tornillo;
    private Articulo ropero;
    private Articulo tela;

    @BeforeEach
    void preparar() {
        unidad = unidadMedidaRepository.save(new UnidadMedida("Pieza ABC", "pzabc"));
        TenantContext.setTenantId(EMPRESA);
        tornillo = articulo("ABC-TOR", "10000");
        ropero = articulo("ABC-ROP", "50");
        tela = articulo("ABC-TEL", "300");
    }

    @AfterEach
    void limpiar() {
        TenantContext.setTenantId(EMPRESA);
        articuloProveedorRepository.deleteAll();
        proveedorRepository.deleteAll(proveedorRepository.findAll().stream()
                .filter(p -> EMPRESA.equals(p.getEmpresaId())).toList());
        articuloRepository.deleteAll(java.util.List.of(tornillo, ropero, tela));
        TenantContext.clear();
        unidadMedidaRepository.delete(unidad);
    }

    private Articulo articulo(String codigo, String consumoAnual) {
        return articuloRepository.save(new Articulo(EMPRESA, unidad, codigo, codigo, TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 1, new BigDecimal(consumoAnual)));
    }

    private void registrarPrecio(Proveedor proveedor, Articulo articulo, String precio) {
        ArticuloProveedor oferta = new ArticuloProveedor(articulo, proveedor, new BigDecimal(precio), 5);
        oferta.setEsPredeterminado(true);
        articuloProveedorRepository.save(oferta);
    }

    private ClasificacionAbc claseDe(Articulo articulo) {
        return articuloRepository.findById(articulo.getId()).orElseThrow().getClasificacionAbc();
    }

    @Test
    void conPreciosClasificaPorConsumoPorCosto() {
        Proveedor proveedor = proveedorRepository.save(new Proveedor("Proveedor ABC"));
        registrarPrecio(proveedor, tornillo, "0.20");
        registrarPrecio(proveedor, ropero, "1500");
        registrarPrecio(proveedor, tela, "30");

        // Ropero 75.000; tela 9.000; tornillo 2.000. Por unidades el tornillo sería clase A.
        CatalogService.AbcCalculationResult resultado = catalogService.calcularClasificacionAbc();

        assertThat(resultado.criterio()).isEqualTo(CatalogService.CriterioAbc.VALOR);
        assertThat(resultado.sinCosto()).isZero();
        assertThat(claseDe(ropero)).isEqualTo(ClasificacionAbc.A);
        assertThat(claseDe(tela)).isEqualTo(ClasificacionAbc.B);
        assertThat(claseDe(tornillo)).isEqualTo(ClasificacionAbc.C);
    }

    @Test
    void unArticuloSinCostoQuedaEnClaseCyLoAvisa() {
        Proveedor proveedor = proveedorRepository.save(new Proveedor("Proveedor ABC"));
        registrarPrecio(proveedor, ropero, "1500");

        CatalogService.AbcCalculationResult resultado = catalogService.calcularClasificacionAbc();

        assertThat(resultado.criterio()).isEqualTo(CatalogService.CriterioAbc.VALOR);
        assertThat(resultado.sinCosto()).isEqualTo(2);
        assertThat(claseDe(ropero)).isEqualTo(ClasificacionAbc.A);
        assertThat(claseDe(tornillo)).isEqualTo(ClasificacionAbc.C);
        assertThat(claseDe(tela)).isEqualTo(ClasificacionAbc.C);
    }

    @Test
    void sinNingunPrecioClasificaPorUnidades() {
        CatalogService.AbcCalculationResult resultado = catalogService.calcularClasificacionAbc();

        assertThat(resultado.criterio()).isEqualTo(CatalogService.CriterioAbc.UNIDADES);
        assertThat(claseDe(tornillo)).isEqualTo(ClasificacionAbc.A);
    }
}
