package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.costos.CostoUnitarioService;
import bo.edu.uagrm.nexomrp.settings.SettingsService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

/**
 * Valor de las existencias de la empresa, en la moneda de sus parámetros: lo usan el catálogo ABC, la
 * curva de Pareto, el tablero BI y el asistente, para que todos den la misma cifra.
 */
@Service
@Transactional(readOnly = true)
public class ValoracionInventarioService {

    public record ArticuloValorizado(
            String codigo,
            String descripcion,
            String clase,
            BigDecimal existencia,
            BigDecimal costoUnitario,
            BigDecimal valor
    ) {
    }

    /**
     * {@code articulos} son los activos; {@code articulosSinCosto}, los que tienen existencias y no suman al
     * total; {@code costos}, el costo unitario de todos los de la empresa, activos o no.
     */
    public record Valoracion(
            String moneda,
            BigDecimal valorTotal,
            long articulosSinCosto,
            List<ArticuloValorizado> articulos,
            Map<Long, BigDecimal> costos
    ) {
    }

    @PersistenceContext
    private EntityManager entityManager;

    private final SettingsService settingsService;
    private final CostoUnitarioService costoUnitarioService;

    public ValoracionInventarioService(SettingsService settingsService, CostoUnitarioService costoUnitarioService) {
        this.settingsService = settingsService;
        this.costoUnitarioService = costoUnitarioService;
    }

    public String moneda() {
        return settingsService.getConfiguracion().moneda();
    }

    public Valoracion valorarExistencias(Long tenantId) {
        Map<Long, BigDecimal> costos = costosUnitarios(tenantId);

        Query query = entityManager.createNativeQuery(
                "SELECT a.id_articulo, a.codigo, a.descripcion, a.clasificacion_abc, " +
                "COALESCE((SELECT SUM(s.cantidad_disponible) FROM stock s WHERE s.id_articulo = a.id_articulo AND s.id_empresa = :tenantId), 0) " +
                "FROM articulo a WHERE a.id_empresa = :tenantId AND a.activo = true");
        query.setParameter("tenantId", tenantId);

        @SuppressWarnings("unchecked")
        List<Object[]> filas = query.getResultList();

        List<ArticuloValorizado> articulos = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        long sinCosto = 0;
        for (Object[] fila : filas) {
            BigDecimal existencia = new BigDecimal(fila[4].toString());
            BigDecimal costo = costos.get(((Number) fila[0]).longValue());
            BigDecimal valor = valorDe(existencia, costo);
            if (valor != null) {
                total = total.add(valor);
            } else if (existencia.signum() > 0) {
                sinCosto++;
            }
            articulos.add(new ArticuloValorizado(
                    fila[1] != null ? fila[1].toString() : "",
                    fila[2] != null ? fila[2].toString() : "",
                    fila[3] != null ? fila[3].toString() : "C",
                    existencia,
                    costo,
                    valor));
        }
        return new Valoracion(moneda(), total, sinCosto, articulos, costos);
    }

    /** Costo unitario de cada artículo de la empresa, redondeado a 4 decimales; el que no tiene costo no aparece. */
    public Map<Long, BigDecimal> costosUnitarios(Long tenantId) {
        return costoUnitarioService.costosUnitarios(tenantId);
    }

    /** {@code null} si no hay costo: desconocer el valor no es lo mismo que valer cero. */
    public static BigDecimal valorDe(BigDecimal cantidad, BigDecimal costoUnitario) {
        return costoUnitario != null ? cantidad.multiply(costoUnitario).setScale(2, RoundingMode.HALF_UP) : null;
    }
}
