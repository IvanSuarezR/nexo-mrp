package bo.edu.uagrm.nexomrp.reports;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import bo.edu.uagrm.nexomrp.reports.CalculadoraCostoUnitario.Componente;
import bo.edu.uagrm.nexomrp.reports.CalculadoraCostoUnitario.PrecioProveedor;

class CalculadoraCostoUnitarioTest {

    private static final Long MADERA = 1L;
    private static final Long TORNILLO = 2L;
    private static final Long ASIENTO = 3L;
    private static final Long SILLA = 4L;

    private static PrecioProveedor oferta(String precio, boolean predeterminado, boolean activo) {
        return new PrecioProveedor(new BigDecimal(precio), predeterminado, activo);
    }

    private static Componente linea(Long articulo, String cantidad, String merma) {
        return new Componente(articulo, new BigDecimal(cantidad), new BigDecimal(merma));
    }

    private static CalculadoraCostoUnitario comprado(PrecioProveedor... ofertas) {
        return new CalculadoraCostoUnitario(Set.of(MADERA), Map.of(MADERA, List.of(ofertas)), Map.of());
    }

    @Test
    void loCompradoUsaElPrecioDelProveedorPredeterminado() {
        var calculadora = comprado(oferta("135", false, true), oferta("128", true, true));

        assertThat(calculadora.costoDe(MADERA)).isEqualByComparingTo("128");
    }

    @Test
    void sinPredeterminadoPromediaLosPrecios() {
        var calculadora = comprado(oferta("10", false, true), oferta("20", false, true));

        assertThat(calculadora.costoDe(MADERA)).isEqualByComparingTo("15");
    }

    @Test
    void unProveedorDadoDeBajaSoloCuentaSiNoHayOtro() {
        assertThat(comprado(oferta("13", true, false), oferta("14.5", false, true)).costoDe(MADERA))
                .isEqualByComparingTo("14.5");
        assertThat(comprado(oferta("13", true, false)).costoDe(MADERA))
                .isEqualByComparingTo("13");
    }

    @Test
    void loFabricadoSumaSusMaterialesConMermaEnCadaNivel() {
        var calculadora = new CalculadoraCostoUnitario(
                Set.of(MADERA, TORNILLO),
                Map.of(MADERA, List.of(oferta("100", true, true)), TORNILLO, List.of(oferta("0.5", true, true))),
                Map.of(
                        ASIENTO, List.of(linea(MADERA, "0.5", "10")),
                        SILLA, List.of(linea(ASIENTO, "1", "0"), linea(TORNILLO, "4", "0"))));

        // Asiento: 0,5 × 100 × 1,10 = 55. Silla: 55 + 4 × 0,5 = 57.
        assertThat(calculadora.costoDe(ASIENTO)).isEqualByComparingTo("55");
        assertThat(calculadora.costoDe(SILLA)).isEqualByComparingTo("57");
    }

    @Test
    void unComponenteSinCostoDejaSinCostoAlFabricado() {
        var calculadora = new CalculadoraCostoUnitario(
                Set.of(MADERA, TORNILLO),
                Map.of(MADERA, List.of(oferta("100", true, true))),
                Map.of(SILLA, List.of(linea(MADERA, "1", "0"), linea(TORNILLO, "4", "0"))));

        assertThat(calculadora.costoDe(TORNILLO)).isNull();
        assertThat(calculadora.costoDe(SILLA)).isNull();
    }

    @Test
    void loFabricadoSinBomActivaUsaElPrecioSiLoSubcontrata() {
        var calculadora = new CalculadoraCostoUnitario(
                Set.of(), Map.of(SILLA, List.of(oferta("80", true, true))), Map.of());

        assertThat(calculadora.costoDe(SILLA)).isEqualByComparingTo("80");
        assertThat(calculadora.costoDe(ASIENTO)).isNull();
    }

    @Test
    void loCompradoConPrecioNoMiraSuBom() {
        var calculadora = new CalculadoraCostoUnitario(
                Set.of(ASIENTO, MADERA),
                Map.of(ASIENTO, List.of(oferta("40", true, true)), MADERA, List.of(oferta("100", true, true))),
                Map.of(ASIENTO, List.of(linea(MADERA, "1", "0"))));

        assertThat(calculadora.costoDe(ASIENTO)).isEqualByComparingTo("40");
    }

    @Test
    void unaEstructuraCircularNoCuelgaNiInventaCosto() {
        var calculadora = new CalculadoraCostoUnitario(
                Set.of(),
                Map.of(),
                Map.of(ASIENTO, List.of(linea(SILLA, "1", "0")), SILLA, List.of(linea(ASIENTO, "1", "0"))));

        assertThat(calculadora.costoDe(SILLA)).isNull();
        assertThat(calculadora.costoDe(ASIENTO)).isNull();
    }
}
