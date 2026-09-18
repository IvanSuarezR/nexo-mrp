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

    Map<Long, ClasificacionAbc> calculate(List<Articulo> articles) {
        List<Articulo> ordered = articles.stream()
                .sorted(Comparator.comparing(Articulo::getConsumoAnual, Comparator.reverseOrder())
                        .thenComparing(Articulo::getId))
                .toList();

        BigDecimal totalConsumption = ordered.stream()
                .map(Articulo::getConsumoAnual)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<Long, ClasificacionAbc> result = new LinkedHashMap<>();
        if (totalConsumption.signum() <= 0) {
            ordered.forEach(article -> result.put(article.getId(), ClasificacionAbc.C));
            return result;
        }

        BigDecimal accumulated = BigDecimal.ZERO;
        for (Articulo article : ordered) {
            BigDecimal previousPercentage = accumulated.multiply(HUNDRED)
                    .divide(totalConsumption, 4, RoundingMode.HALF_UP);
            result.put(article.getId(), classificationFor(previousPercentage));
            accumulated = accumulated.add(article.getConsumoAnual());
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
