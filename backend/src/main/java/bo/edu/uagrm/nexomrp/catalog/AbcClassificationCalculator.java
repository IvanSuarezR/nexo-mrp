package bo.edu.uagrm.nexomrp.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class AbcClassificationCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100.0");
    private static final BigDecimal A_LIMIT = new BigDecimal("80.0");
    private static final BigDecimal B_LIMIT = new BigDecimal("95.0");

    /** A hasta el 80 % acumulado del impacto, B hasta el 95 % y C el resto; en un empate, primero el id menor. */
    Map<Long, ClasificacionAbc> calculate(Map<Long, BigDecimal> impactoPorArticulo) {
        List<Map.Entry<Long, BigDecimal>> ordered = impactoPorArticulo.entrySet().stream()
                .sorted(Map.Entry.<Long, BigDecimal>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .toList();

        BigDecimal total = ordered.stream()
                .map(Map.Entry::getValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<Long, ClasificacionAbc> result = new LinkedHashMap<>();
        if (total.signum() <= 0) {
            ordered.forEach(entry -> result.put(entry.getKey(), ClasificacionAbc.C));
            return result;
        }

        BigDecimal accumulated = BigDecimal.ZERO;
        for (Map.Entry<Long, BigDecimal> entry : ordered) {
            BigDecimal previousPercentage = accumulated.multiply(HUNDRED)
                    .divide(total, 4, RoundingMode.HALF_UP);
            result.put(entry.getKey(), classificationFor(previousPercentage));
            accumulated = accumulated.add(entry.getValue());
        }
        return result;
    }

    private ClasificacionAbc classificationFor(BigDecimal previousPercentage) {
        if (previousPercentage.compareTo(A_LIMIT) < 0) {
            return ClasificacionAbc.A;
        }
        if (previousPercentage.compareTo(B_LIMIT) < 0) {
            return ClasificacionAbc.B;
        }
        return ClasificacionAbc.C;
    }
}
