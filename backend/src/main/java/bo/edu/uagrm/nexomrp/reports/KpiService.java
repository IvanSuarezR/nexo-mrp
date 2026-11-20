package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.Formato;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.EvaluacionProveedor;
import bo.edu.uagrm.nexomrp.compras.orden.OrdenCompraService;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * HU-39: indicadores del Tablero BI. Cada uno trae su valor, cómo se calculó y si está bien, regular o mal, para que el
 * tablero no muestre números sin contexto. Ventana: los últimos 90 días.
 */
@Service
@Transactional(readOnly = true)
public class KpiService {

    static final int VENTANA_DIAS = 90;
    private static final ZoneId ZONA = ZoneId.of("America/La_Paz");
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    @PersistenceContext
    private EntityManager em;

    private final ValoracionInventarioService valoracion;
    private final OrdenCompraService compras;

    public KpiService(ValoracionInventarioService valoracion, OrdenCompraService compras) {
        this.valoracion = valoracion;
        this.compras = compras;
    }

    public record Kpi(String clave, String nombre, BigDecimal valor, String unidad, String estado, String detalle,
            String meta) {
    }

    public record KpisResponse(LocalDate desde, LocalDate hasta, List<Kpi> indicadores) {
    }

    public KpisResponse calcular() {
        Long empresa = TenantContext.requireTenantId();
        LocalDate hoy = LocalDate.now(ZONA);
        LocalDate desde = hoy.minusDays(VENTANA_DIAS);
        List<Kpi> kpis = new ArrayList<>();
        kpis.add(rotacion(empresa, desde, hoy));
        kpis.add(nivelServicio(empresa, desde, hoy));
        kpis.add(cumplimientoProveedores());
        kpis.add(produccionATiempo(empresa, desde, hoy));
        return new KpisResponse(desde, hoy, kpis);
    }

    /** Veces al año que rota el inventario: lo que salió (a costo) en 90 días, anualizado, sobre lo que hay hoy. */
    private Kpi rotacion(Long empresa, LocalDate desde, LocalDate hoy) {
        Map<Long, BigDecimal> costos = valoracion.costosUnitarios(empresa);
        @SuppressWarnings("unchecked")
        List<Object[]> salidas = em.createNativeQuery("""
                SELECT m.id_articulo, COALESCE(SUM(m.cantidad), 0) FROM movimiento_inventario m
                 WHERE m.id_empresa = :empresa AND m.tipo = 'SALIDA' AND m.fecha >= :desde
                 GROUP BY m.id_articulo
                """)
                .setParameter("empresa", empresa)
                .setParameter("desde", desde.atStartOfDay(ZONA).toInstant())
                .getResultList();
        BigDecimal valorSalidas = BigDecimal.ZERO;
        for (Object[] fila : salidas) {
            BigDecimal costo = costos.getOrDefault(((Number) fila[0]).longValue(), BigDecimal.ZERO);
            valorSalidas = valorSalidas.add(new BigDecimal(fila[1].toString()).multiply(costo));
        }
        BigDecimal inventario = valoracion.valorarExistencias(empresa).valorTotal();
        if (inventario.signum() == 0) {
            return new Kpi("ROTACION", "Rotación de inventario", null, "veces al año", "SIN_DATOS",
                    "No hay existencias valorizadas: carga precios de proveedor o costos para calcularla.", "4 o más");
        }
        BigDecimal anual = valorSalidas.multiply(BigDecimal.valueOf(365))
                .divide(inventario.multiply(BigDecimal.valueOf(VENTANA_DIAS)), 2, RoundingMode.HALF_UP);
        String dias = anual.signum() == 0 ? "sin salidas en el período"
                : "unos " + BigDecimal.valueOf(365).divide(anual, 0, RoundingMode.HALF_UP) + " días de cobertura";
        String estado = anual.compareTo(BigDecimal.valueOf(4)) >= 0 ? "BIEN"
                : anual.compareTo(BigDecimal.valueOf(2)) >= 0 ? "REGULAR" : "MAL";
        return new Kpi("ROTACION", "Rotación de inventario", anual, "veces al año", estado,
                "Salió " + Formato.importe(valorSalidas) + " " + valoracion.moneda() + " en " + VENTANA_DIAS
                        + " días sobre " + Formato.importe(inventario) + " en existencias: " + dias + ".", "4 o más");
    }

    /** Pedidos que debían entregarse en la ventana y ya están completados. */
    private Kpi nivelServicio(Long empresa, LocalDate desde, LocalDate hoy) {
        Object[] fila = (Object[]) em.createNativeQuery("""
                SELECT COUNT(*), COALESCE(SUM(CASE WHEN p.estado = 'COMPLETADO' THEN 1 ELSE 0 END), 0)
                  FROM pedido_cliente p
                 WHERE p.id_empresa = :empresa AND p.estado NOT IN ('CANCELADO', 'BORRADOR')
                   AND p.fecha_comprometida >= :desde AND p.fecha_comprometida <= :hasta
                """)
                .setParameter("empresa", empresa)
                .setParameter("desde", Date.valueOf(desde))
                .setParameter("hasta", Date.valueOf(hoy))
                .getSingleResult();
        long total = ((Number) fila[0]).longValue();
        long completos = ((Number) fila[1]).longValue();
        if (total == 0) {
            return new Kpi("NIVEL_SERVICIO", "Nivel de servicio", null, "%", "SIN_DATOS",
                    "Ningún pedido debía entregarse en los últimos " + VENTANA_DIAS + " días.", "95 % o más");
        }
        BigDecimal valor = porcentaje(completos, total);
        return new Kpi("NIVEL_SERVICIO", "Nivel de servicio", valor, "%", semaforo(valor, 95, 85),
                completos + " de " + total + plural(total, " pedido comprometido hasta hoy está completado.",
                        " pedidos comprometidos hasta hoy están completados."), "95 % o más");
    }

    /** Promedio del puntaje de los proveedores evaluados (HU-29), ponderado por sus órdenes. */
    private Kpi cumplimientoProveedores() {
        List<EvaluacionProveedor> evaluaciones = compras.evaluacion(null);
        int ordenes = evaluaciones.stream().mapToInt(EvaluacionProveedor::ordenesEvaluadas).sum();
        if (ordenes == 0) {
            return new Kpi("CUMPLIMIENTO_PROVEEDORES", "Cumplimiento de proveedores", null, "%", "SIN_DATOS",
                    "Todavía no hay recepciones de órdenes de compra para evaluar.", "90 % o más");
        }
        BigDecimal suma = evaluaciones.stream()
                .map(e -> e.puntaje().multiply(BigDecimal.valueOf(e.ordenesEvaluadas())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal valor = suma.divide(BigDecimal.valueOf(ordenes), 1, RoundingMode.HALF_UP);
        long enA = evaluaciones.stream().filter(e -> "A".equals(e.calificacion())).count();
        return new Kpi("CUMPLIMIENTO_PROVEEDORES", "Cumplimiento de proveedores", valor, "%", semaforo(valor, 90, 75),
                evaluaciones.size() + plural(evaluaciones.size(), " proveedor evaluado", " proveedores evaluados") + " con " + ordenes
                        + plural(ordenes, " orden", " órdenes") + "; " + enA + " con calificación A.",
                "90 % o más");
    }

    /** Órdenes de producción cerradas en la ventana que se cerraron hasta su fecha de entrega. */
    private Kpi produccionATiempo(Long empresa, LocalDate desde, LocalDate hoy) {
        Object[] fila = (Object[]) em.createNativeQuery("""
                SELECT COUNT(*), COALESCE(SUM(CASE WHEN CAST(o.fecha_cierre AS DATE) <= o.fecha_entrega THEN 1 ELSE 0 END), 0)
                  FROM orden_produccion o
                 WHERE o.id_empresa = :empresa AND o.estado = 'CERRADA' AND o.fecha_cierre >= :desde
                """)
                .setParameter("empresa", empresa)
                .setParameter("desde", desde.atStartOfDay(ZONA).toInstant())
                .getSingleResult();
        long total = ((Number) fila[0]).longValue();
        long aTiempo = ((Number) fila[1]).longValue();
        if (total == 0) {
            return new Kpi("PRODUCCION_A_TIEMPO", "Producción a tiempo", null, "%", "SIN_DATOS",
                    "No se cerraron órdenes de producción en los últimos " + VENTANA_DIAS + " días.", "90 % o más");
        }
        BigDecimal valor = porcentaje(aTiempo, total);
        return new Kpi("PRODUCCION_A_TIEMPO", "Producción a tiempo", valor, "%", semaforo(valor, 90, 75),
                aTiempo + " de " + total + plural(total, " orden de producción se cerró", " órdenes de producción se cerraron")
                        + " hasta su fecha de entrega.", "90 % o más");
    }

    /** "1 proveedor evaluado", "2 proveedores evaluados": el texto concuerda con la cifra. */
    private static String plural(long cantidad, String uno, String varios) {
        return cantidad == 1 ? uno : varios;
    }

    private static BigDecimal porcentaje(long parte, long total) {
        return BigDecimal.valueOf(parte).multiply(CIEN).divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    private static String semaforo(BigDecimal valor, int bien, int regular) {
        return valor.compareTo(BigDecimal.valueOf(bien)) >= 0 ? "BIEN"
                : valor.compareTo(BigDecimal.valueOf(regular)) >= 0 ? "REGULAR" : "MAL";
    }
}
