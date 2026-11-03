package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.reports.CalculadoraCostoUnitario.Componente;
import bo.edu.uagrm.nexomrp.reports.CalculadoraCostoUnitario.PrecioProveedor;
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

    public ValoracionInventarioService(SettingsService settingsService) {
        this.settingsService = settingsService;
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
        Query qArticulos = entityManager.createNativeQuery(
                "SELECT a.id_articulo, a.origen FROM articulo a WHERE a.id_empresa = :tenantId");
        qArticulos.setParameter("tenantId", tenantId);

        @SuppressWarnings("unchecked")
        List<Object[]> articulos = qArticulos.getResultList();

        Set<Long> comprados = new HashSet<>();
        for (Object[] fila : articulos) {
            if ("COMPRADO".equals(String.valueOf(fila[1]))) {
                comprados.add(((Number) fila[0]).longValue());
            }
        }

        CalculadoraCostoUnitario calculadora =
                new CalculadoraCostoUnitario(comprados, preciosDeProveedores(tenantId), estructurasActivas(tenantId));

        Map<Long, BigDecimal> costos = new HashMap<>();
        for (Object[] fila : articulos) {
            Long idArticulo = ((Number) fila[0]).longValue();
            BigDecimal costo = calculadora.costoDe(idArticulo);
            if (costo != null) {
                costos.put(idArticulo, costo.setScale(4, RoundingMode.HALF_UP));
            }
        }
        return costos;
    }

    /** {@code null} si no hay costo: desconocer el valor no es lo mismo que valer cero. */
    public static BigDecimal valorDe(BigDecimal cantidad, BigDecimal costoUnitario) {
        return costoUnitario != null ? cantidad.multiply(costoUnitario).setScale(2, RoundingMode.HALF_UP) : null;
    }

    /** Un precio en cero es un precio sin registrar: la asociación con el proveedor lo deja así si no se llena. */
    private Map<Long, List<PrecioProveedor>> preciosDeProveedores(Long tenantId) {
        Query query = entityManager.createNativeQuery(
                "SELECT ap.id_articulo, ap.precio_unitario, ap.es_predeterminado, pr.activo " +
                "FROM articulo_proveedor ap " +
                "JOIN proveedor pr ON pr.id_proveedor = ap.id_proveedor " +
                "WHERE pr.id_empresa = :tenantId AND ap.precio_unitario > 0");
        query.setParameter("tenantId", tenantId);

        @SuppressWarnings("unchecked")
        List<Object[]> filas = query.getResultList();

        Map<Long, List<PrecioProveedor>> precios = new HashMap<>();
        for (Object[] fila : filas) {
            precios.computeIfAbsent(((Number) fila[0]).longValue(), id -> new ArrayList<>())
                    .add(new PrecioProveedor(
                            new BigDecimal(fila[1].toString()),
                            Boolean.TRUE.equals(fila[2]),
                            Boolean.TRUE.equals(fila[3])));
        }
        return precios;
    }

    private Map<Long, List<Componente>> estructurasActivas(Long tenantId) {
        Query query = entityManager.createNativeQuery(
                "SELECT b.id_articulo, d.id_articulo_componente, d.cantidad, d.merma " +
                "FROM bom_detalle d " +
                "JOIN bom b ON b.id_bom = d.id_bom " +
                "WHERE b.id_empresa = :tenantId AND b.estado = 'ACTIVO'");
        query.setParameter("tenantId", tenantId);

        @SuppressWarnings("unchecked")
        List<Object[]> filas = query.getResultList();

        Map<Long, List<Componente>> estructuras = new HashMap<>();
        for (Object[] fila : filas) {
            estructuras.computeIfAbsent(((Number) fila[0]).longValue(), id -> new ArrayList<>())
                    .add(new Componente(
                            ((Number) fila[1]).longValue(),
                            new BigDecimal(fila[2].toString()),
                            new BigDecimal(fila[3].toString())));
        }
        return estructuras;
    }
}
