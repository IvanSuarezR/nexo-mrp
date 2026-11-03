package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Costo unitario estimado de los artículos de una empresa. El catálogo no guarda un costo propio: lo
 * comprado vale lo que cobra su proveedor y lo fabricado, lo que cuestan los materiales de su BOM
 * activa, sin mano de obra ni gastos de fabricación, que el sistema no registra.
 *
 * <p>Un artículo sin datos, o fabricado con un componente sin costo, queda sin costo ({@code null}):
 * no se estima con lo que haya, porque daría un valor menor al real sin que nadie lo note.</p>
 */
final class CalculadoraCostoUnitario {

    private static final int ESCALA = 6;
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    record PrecioProveedor(BigDecimal precio, boolean predeterminado, boolean proveedorActivo) {
    }

    record Componente(Long idArticulo, BigDecimal cantidad, BigDecimal merma) {
    }

    private final Set<Long> comprados;
    private final Map<Long, List<PrecioProveedor>> precios;
    private final Map<Long, List<Componente>> estructuras;
    private final Map<Long, BigDecimal> calculados = new HashMap<>();
    private final Set<Long> enCurso = new HashSet<>();

    CalculadoraCostoUnitario(
            Set<Long> comprados,
            Map<Long, List<PrecioProveedor>> precios,
            Map<Long, List<Componente>> estructuras) {
        this.comprados = comprados;
        this.precios = precios;
        this.estructuras = estructuras;
    }

    /** Lo comprado va primero por su proveedor y lo fabricado por su BOM; el otro dato es el respaldo. */
    BigDecimal costoDe(Long idArticulo) {
        if (calculados.containsKey(idArticulo)) {
            return calculados.get(idArticulo);
        }
        // Una estructura circular no tiene costo calculable: se corta en vez de recorrerla sin fin.
        if (!enCurso.add(idArticulo)) {
            return null;
        }
        BigDecimal costo = comprados.contains(idArticulo)
                ? primero(precioDeReferencia(idArticulo), costoDeMateriales(idArticulo))
                : primero(costoDeMateriales(idArticulo), precioDeReferencia(idArticulo));
        enCurso.remove(idArticulo);
        calculados.put(idArticulo, costo);
        return costo;
    }

    /** Precio del proveedor predeterminado o, sin uno, el promedio; un proveedor dado de baja solo cuenta si no hay otro. */
    private BigDecimal precioDeReferencia(Long idArticulo) {
        List<PrecioProveedor> ofertas = precios.getOrDefault(idArticulo, List.of());
        List<PrecioProveedor> activas = ofertas.stream().filter(PrecioProveedor::proveedorActivo).toList();
        List<PrecioProveedor> candidatas = activas.isEmpty() ? ofertas : activas;
        if (candidatas.isEmpty()) {
            return null;
        }
        return candidatas.stream()
                .filter(PrecioProveedor::predeterminado)
                .map(PrecioProveedor::precio)
                .findFirst()
                .orElseGet(() -> candidatas.stream()
                        .map(PrecioProveedor::precio)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(candidatas.size()), ESCALA, RoundingMode.HALF_UP));
    }

    private BigDecimal costoDeMateriales(Long idArticulo) {
        List<Componente> componentes = estructuras.getOrDefault(idArticulo, List.of());
        if (componentes.isEmpty()) {
            return null;
        }
        BigDecimal total = BigDecimal.ZERO;
        for (Componente componente : componentes) {
            BigDecimal costoComponente = costoDe(componente.idArticulo());
            if (costoComponente == null) {
                return null;
            }
            BigDecimal factorMerma = BigDecimal.ONE.add(componente.merma().divide(CIEN, 4, RoundingMode.HALF_UP));
            total = total.add(costoComponente.multiply(componente.cantidad()).multiply(factorMerma)
                    .setScale(ESCALA, RoundingMode.HALF_UP));
        }
        return total;
    }

    private static BigDecimal primero(BigDecimal preferido, BigDecimal respaldo) {
        return preferido != null ? preferido : respaldo;
    }
}
