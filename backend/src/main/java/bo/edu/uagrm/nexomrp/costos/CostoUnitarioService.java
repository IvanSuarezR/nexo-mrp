package bo.edu.uagrm.nexomrp.costos;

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

import bo.edu.uagrm.nexomrp.costos.CalculadoraCostoUnitario.Componente;
import bo.edu.uagrm.nexomrp.costos.CalculadoraCostoUnitario.PrecioProveedor;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

/**
 * Costo unitario de los artículos de una empresa: lo usan la clasificación ABC y el valor del inventario,
 * para que el impacto económico salga siempre de la misma cuenta.
 */
@Service
@Transactional(readOnly = true)
public class CostoUnitarioService {

    @PersistenceContext
    private EntityManager entityManager;

    /** Costo unitario de cada artículo, redondeado a 4 decimales; el que no tiene costo no aparece. */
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
