package bo.edu.uagrm.nexomrp.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;

class CatalogServiceLookupTest {

    private ArticuloRepository articuloRepository;
    private CatalogService catalogService;

    @BeforeEach
    void setUp() {
        articuloRepository = mock(ArticuloRepository.class);
        catalogService = new CatalogService(articuloRepository, null, null, null);
    }

    @Test
    void buscaCodigoExactoSinEliminarCerosIniciales() {
        UnidadMedida unidad = new UnidadMedida("Unidad", "u");
        Articulo articulo = new Articulo(
                unidad, "0000123", "Tornillo", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 0, BigDecimal.ZERO);
        when(articuloRepository.findWithUnidadByCodigoIgnoreCase("0000123"))
                .thenReturn(java.util.List.of(articulo));

        CatalogDtos.ArticuloResponse response = catalogService.getArticuloPorCodigo("0000123");

        assertEquals("0000123", response.codigo());
        assertEquals("Tornillo", response.descripcion());
        verify(articuloRepository).findWithUnidadByCodigoIgnoreCase("0000123");
    }

    @Test
    void rechazaCodigoVacio() {
        assertThrows(BadRequestException.class, () -> catalogService.getArticuloPorCodigo("  "));
    }

    @Test
    void informaArticuloInexistente() {
        when(articuloRepository.findWithUnidadByCodigoIgnoreCase("INEXISTENTE"))
                .thenReturn(java.util.List.of());

        assertThrows(
                NotFoundException.class,
                () -> catalogService.getArticuloPorCodigo("INEXISTENTE"));
    }

    @Test
    void rechazaCodigoAmbiguoEnLugarDeElegirUnArticuloArbitrariamente() {
        when(articuloRepository.findWithUnidadByCodigoIgnoreCase(anyString()))
                .thenReturn(java.util.List.of(new Articulo(), new Articulo()));

        assertThrows(ConflictException.class, () -> catalogService.getArticuloPorCodigo("DUPLICADO"));
    }

    @Test
    void endpointExigePermisoDeConsultaDeArticulos() throws NoSuchMethodException {
        PreAuthorize authorization = CatalogController.class
                .getMethod("getArticuloPorCodigo", String.class)
                .getAnnotation(PreAuthorize.class);

        assertEquals("hasAuthority('PERMISO_ARTICULOS_CONSULTAR')", authorization.value());
    }
}
