package bo.edu.uagrm.nexomrp.ia;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Las mismas cifras que {@code servicio-ia/test_algoritmos.py}: el cálculo local y el de Python deben coincidir. */
class AlgoritmosLocalesTest {

    @Test
    void holtProyectaLaTendenciaYLaBandaEnvuelveAlPronostico() {
        var p = AlgoritmosLocales.pronosticar(new double[] {10, 12, 14, 16, 18, 20, 22, 24}, 3);
        assertThat(p.metodo()).isEqualTo("HOLT");
        assertThat(p.valores()[0]).isGreaterThan(24);
        assertThat(p.valores()[2]).isGreaterThan(p.valores()[0]);
        for (int i = 0; i < 3; i++) {
            assertThat(p.inferior()[i]).isLessThanOrEqualTo(p.valores()[i]);
            assertThat(p.superior()[i]).isGreaterThanOrEqualTo(p.valores()[i]);
        }
        // Igual que en Python: la serie lineal da 26 y 28 exactos.
        assertThat(AlgoritmosLocales.pronosticar(new double[] {10, 12, 14, 16, 18, 20, 22, 24}, 2).valores())
                .containsExactly(26.0, 28.0);
    }

    @Test
    void conPocasSemanasUsaElPromedioYNuncaDaNegativos() {
        assertThat(AlgoritmosLocales.pronosticar(new double[] {10, 20, 30}, 2).valores()).containsExactly(20.0, 20.0);
        assertThat(AlgoritmosLocales.pronosticar(new double[] {}, 2).metodo()).isEqualTo("SIN_HISTORIA");
        var caida = AlgoritmosLocales.pronosticar(new double[] {50, 40, 30, 20, 10, 5, 2, 1}, 6);
        for (double v : caida.valores()) {
            assertThat(v).isGreaterThanOrEqualTo(0);
        }
    }

    @Test
    void parametrosSegunLaClaseAbc() {
        var p = AlgoritmosLocales.sugerirParametros(new double[] {10, 12, 8, 10, 14, 6, 10, 10}, 14, "A");
        assertThat(p.stockSeguridad()).isEqualTo(7);
        assertThat(p.puntoReorden()).isEqualTo(27);
        assertThat(p.loteMinimo()).isEqualTo(20);
        assertThat(p.nivelServicio()).isEqualTo(98);
        assertThat(p.motivo()).contains("10,0 por semana");
        assertThat(AlgoritmosLocales.sugerirParametros(new double[] {0, 0, 0, 0}, 7, "B")).isNull();
    }

    @Test
    void unPicoEsAnomaloYLaVariacionNormalNo() {
        var hallazgos = AlgoritmosLocales.detectarAnomalias(new double[] {10, 11, 9, 10, 12, 10, 11, 9, 10, 60}, 4);
        assertThat(hallazgos).singleElement().satisfies(a -> {
            assertThat(a.indice()).isEqualTo(9);
            assertThat(a.tipo()).isEqualTo("ALTO");
            assertThat(a.puntaje()).isEqualTo(33.73);
        });
        assertThat(AlgoritmosLocales.detectarAnomalias(new double[] {10, 11, 9, 10, 12, 10, 11, 9, 10, 12}, 4)).isEmpty();
        double[] conCerosAlInicio = new double[26];
        for (int i = 14; i < 26; i++) {
            conCerosAlInicio[i] = i == 25 ? 60 : (i % 2 == 0 ? 10 : 11);
        }
        assertThat(AlgoritmosLocales.detectarAnomalias(conCerosAlInicio, 4)).extracting(AlgoritmosLocales.Anomalia::indice)
                .containsExactly(25);
    }
}
