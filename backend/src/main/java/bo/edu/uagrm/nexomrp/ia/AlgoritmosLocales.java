package bo.edu.uagrm.nexomrp.ia;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Copia fiel de {@code servicio-ia/algoritmos.py}: el backend responde con esto cuando el servicio de Python no está
 * configurado o no contesta. Si cambias una fórmula, cambia las dos (y sus pruebas).
 */
public final class AlgoritmosLocales {

    private AlgoritmosLocales() {
    }

    public record Pronostico(double[] valores, double[] inferior, double[] superior, String metodo, Double alfa,
            Double beta, Double errorMedio) {
    }

    public record Parametros(double stockSeguridad, double puntoReorden, double loteMinimo, double demandaSemanal,
            double desvioSemanal, int nivelServicio, String motivo) {
    }

    public record Anomalia(int indice, double valor, double esperado, double puntaje, String tipo) {
    }

    /** HU-34: Holt con alfa y beta por menor error (6 o más semanas), promedio con menos, y banda del 80 %. */
    public static Pronostico pronosticar(double[] historial, int semanasPedidas) {
        int semanas = Math.max(1, Math.min(semanasPedidas, 26));
        double[] serie = Arrays.stream(historial).map(v -> Math.max(0, v)).toArray();
        if (serie.length == 0 || Arrays.stream(serie).sum() == 0) {
            double[] ceros = new double[semanas];
            return new Pronostico(ceros, ceros, ceros, "SIN_HISTORIA", null, null, null);
        }
        if (serie.length < 6) {
            double promedio = media(serie);
            double desvio = serie.length > 1 ? desvio(serie) : promedio * 0.3;
            double[] v = new double[semanas];
            double[] inf = new double[semanas];
            double[] sup = new double[semanas];
            Arrays.fill(v, r4(promedio));
            Arrays.fill(inf, r4(Math.max(0, promedio - 1.28 * desvio)));
            Arrays.fill(sup, r4(promedio + 1.28 * desvio));
            return new Pronostico(v, inf, sup, "PROMEDIO", null, null, r4(desvio));
        }
        double mejorSse = Double.MAX_VALUE;
        double mejorAlfa = 0;
        double mejorBeta = 0;
        double[] mejor = null;
        for (int a = 1; a <= 9; a++) {
            for (int b = 1; b <= 9; b++) {
                double[] r = holt(serie, a / 10.0, b / 10.0);
                if (r[2] < mejorSse) {
                    mejorSse = r[2];
                    mejorAlfa = a / 10.0;
                    mejorBeta = b / 10.0;
                    mejor = r;
                }
            }
        }
        double desvio = Math.sqrt(mejorSse / Math.max(1, serie.length - 1));
        double[] v = new double[semanas];
        double[] inf = new double[semanas];
        double[] sup = new double[semanas];
        for (int h = 1; h <= semanas; h++) {
            double punto = Math.max(0, mejor[0] + h * mejor[1]);
            double margen = 1.28 * desvio * Math.sqrt(h);
            v[h - 1] = r4(punto);
            inf[h - 1] = r4(Math.max(0, punto - margen));
            sup[h - 1] = r4(punto + margen);
        }
        return new Pronostico(v, inf, sup, "HOLT", mejorAlfa, mejorBeta, r4(desvio));
    }

    private static double[] holt(double[] serie, double alfa, double beta) {
        double nivel = serie[0];
        double tendencia = serie.length > 1 ? serie[1] - serie[0] : 0;
        double sse = 0;
        for (int i = 1; i < serie.length; i++) {
            double previsto = nivel + tendencia;
            sse += Math.pow(serie[i] - previsto, 2);
            double nuevoNivel = alfa * serie[i] + (1 - alfa) * (nivel + tendencia);
            tendencia = beta * (nuevoNivel - nivel) + (1 - beta) * tendencia;
            nivel = nuevoNivel;
        }
        return new double[] {nivel, tendencia, sse};
    }

    /** HU-35: SS = z·σ·√(plazo en semanas); ROP = demanda·plazo + SS; lote mínimo = dos semanas de demanda. */
    public static Parametros sugerirParametros(double[] consumoSemanal, int plazoDias, String claseAbc) {
        double[] serie = Arrays.stream(consumoSemanal).map(v -> Math.max(0, v)).toArray();
        if (serie.length < 4 || Arrays.stream(serie).sum() == 0) {
            return null;
        }
        String clase = "A".equals(claseAbc) || "B".equals(claseAbc) ? claseAbc : "C";
        double z = switch (clase) {
            case "A" -> 2.05;
            case "B" -> 1.65;
            default -> 1.28;
        };
        int nivel = switch (clase) {
            case "A" -> 98;
            case "B" -> 95;
            default -> 90;
        };
        double demanda = media(serie);
        double desvio = desvio(serie);
        double plazo = Math.max(1.0, plazoDias / 7.0);
        double seguridad = Math.ceil(z * desvio * Math.sqrt(plazo));
        double reorden = Math.ceil(demanda * plazo + seguridad);
        double lote = Math.max(1, Math.ceil(demanda * 2));
        String motivo = "Consumo de " + serie.length + " semanas: " + decimal(demanda) + " por semana (desviación "
                + decimal(desvio) + "). Clase " + clase + ": nivel de servicio " + nivel + " %, plazo de " + plazoDias
                + " días.";
        return new Parametros(seguridad, reorden, lote, r4(demanda), r4(desvio), nivel, motivo);
    }

    /** HU-36: z robusto (mediana y MAD) sobre las últimas semanas; |z| > 3,5 es anómalo. */
    public static List<Anomalia> detectarAnomalias(double[] serie, int ultimas) {
        List<Anomalia> resultado = new ArrayList<>();
        // Las semanas en cero antes del primer consumo no cuentan: el artículo todavía no se usaba.
        int inicio = 0;
        while (inicio < serie.length && serie[inicio] <= 0) {
            inicio++;
        }
        double[] datos = Arrays.copyOfRange(serie, inicio, serie.length);
        if (datos.length < 8) {
            return resultado;
        }
        double centro = mediana(datos);
        double mad = mediana(Arrays.stream(datos).map(v -> Math.abs(v - centro)).toArray());
        for (int i = Math.max(inicio, serie.length - ultimas); i < serie.length; i++) {
            double valor = serie[i];
            double puntaje;
            if (mad == 0) {
                if (centro == 0 || Math.abs(valor - centro) <= 0.5 * centro) {
                    continue;
                }
                puntaje = centro == 0 ? 99 : Math.abs(valor - centro) / centro * 10;
            } else {
                puntaje = 0.6745 * (valor - centro) / mad;
                if (Math.abs(puntaje) <= 3.5) {
                    continue;
                }
            }
            resultado.add(new Anomalia(i, valor, r4(centro), Math.round(puntaje * 100) / 100.0,
                    valor > centro ? "ALTO" : "BAJO"));
        }
        return resultado;
    }

    static double media(double[] v) {
        return Arrays.stream(v).average().orElse(0);
    }

    /** Desviación poblacional, como {@code statistics.pstdev}. */
    static double desvio(double[] v) {
        double m = media(v);
        return Math.sqrt(Arrays.stream(v).map(x -> (x - m) * (x - m)).sum() / v.length);
    }

    static double mediana(double[] v) {
        double[] o = v.clone();
        Arrays.sort(o);
        int n = o.length;
        return n % 2 == 1 ? o[n / 2] : (o[n / 2 - 1] + o[n / 2]) / 2;
    }

    private static double r4(double v) {
        return Math.round(v * 10000) / 10000.0;
    }

    private static String decimal(double v) {
        return String.format(Locale.ROOT, "%.1f", v).replace('.', ',');
    }
}
