package bo.edu.uagrm.nexomrp.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/**
 * Prueba de integración para validar las restricciones compuestas y la unicidad multi-tenant
 * (Fase 6.2 - uq_articulo_empresa_codigo).
 */
@SpringBootTest
@ActiveProfiles("test")
public class TenantUniquenessIntegrationTest {

    @Autowired
    private ArticuloRepository articuloRepository;

    @Autowired
    private UnidadMedidaRepository unidadMedidaRepository;

    private UnidadMedida unidadCompartida;

    @BeforeEach
    void setUp() {
        limpiarDatos();

        // Crear una unidad de medida global / base
        unidadCompartida = unidadMedidaRepository.save(new UnidadMedida("Unidad Global", "UND"));
    }

    @AfterEach
    void tearDown() {
        limpiarDatos();
    }

    private void limpiarDatos() {
        for (Long t : new Long[] { 10L, 20L, 1L }) {
            TenantContext.set(t, false);
            try {
                articuloRepository.deleteAll();
            } finally {
                TenantContext.clear();
            }
        }
        unidadMedidaRepository.deleteAll();
    }

    @Test
    @DisplayName("Permitido entre distintas empresas: mismo código de artículo en Empresa 10 y Empresa 20")
    void mismoCodigoPermitidoEnEmpresasDistintas() {
        String codigoCompartido = "SKU-SHARED-01";

        // a) Guardar Articulo en Empresa 10L
        TenantContext.set(10L, false);
        Articulo articuloE1;
        try {
            articuloE1 = new Articulo(
                    10L,
                    unidadCompartida,
                    codigoCompartido,
                    "Articulo E1",
                    TipoArticulo.MATERIA_PRIMA,
                    OrigenArticulo.COMPRADO,
                    2,
                    BigDecimal.ZERO
            );
            articuloE1 = articuloRepository.saveAndFlush(articuloE1);
        } finally {
            TenantContext.clear();
        }

        // b) Guardar Articulo con el mismo código en Empresa 20L
        TenantContext.set(20L, false);
        Articulo articuloE2;
        try {
            articuloE2 = new Articulo(
                    20L,
                    unidadCompartida,
                    codigoCompartido,
                    "Articulo E2",
                    TipoArticulo.MATERIA_PRIMA,
                    OrigenArticulo.COMPRADO,
                    3,
                    BigDecimal.ZERO
            );
            articuloE2 = articuloRepository.saveAndFlush(articuloE2);
        } finally {
            TenantContext.clear();
        }

        // c) Verificar que ambos se persisten correctamente y coexisten sin error
        assertThat(articuloE1.getId()).isNotNull();
        assertThat(articuloE2.getId()).isNotNull();
        assertThat(articuloE1.getId()).isNotEqualTo(articuloE2.getId());
        assertThat(articuloE1.getCodigo()).isEqualTo(codigoCompartido);
        assertThat(articuloE2.getCodigo()).isEqualTo(codigoCompartido);
    }

    @Test
    @DisplayName("Rechazado dentro de la misma empresa: duplicado de código en Empresa 10 lanza DataIntegrityViolationException")
    void duplicadoEnMismaEmpresaLanzaDataIntegrityViolationException() {
        String codigoDuplicado = "SKU-SHARED-01";

        TenantContext.set(10L, false);
        try {
            // Primer artículo en Empresa 10L
            Articulo articulo1 = new Articulo(
                    10L,
                    unidadCompartida,
                    codigoDuplicado,
                    "Articulo E1 Primer Registro",
                    TipoArticulo.MATERIA_PRIMA,
                    OrigenArticulo.COMPRADO,
                    1,
                    BigDecimal.ZERO
            );
            articuloRepository.saveAndFlush(articulo1);

            // Segundo artículo con el mismo código dentro de Empresa 10L
            Articulo articulo2 = new Articulo(
                    10L,
                    unidadCompartida,
                    codigoDuplicado,
                    "Articulo E1 Segundo Registro Duplicado",
                    TipoArticulo.MATERIA_PRIMA,
                    OrigenArticulo.COMPRADO,
                    1,
                    BigDecimal.ZERO
            );

            assertThrows(DataIntegrityViolationException.class, () -> {
                articuloRepository.saveAndFlush(articulo2);
            });
        } finally {
            TenantContext.clear();
        }
    }
}
