package bo.edu.uagrm.nexomrp.demand;

import java.math.BigDecimal;

/**
 * Demanda firme agregada por artículo y período semanal ISO.
 *
 * <p>Se obtiene de los pedidos de cliente en estado {@link EstadoPedido#CONFIRMADO} y la consume el
 * Plan Maestro de Producción (HU-17) para consolidar los pedidos firmes como demanda del MPS.</p>
 */
public record DemandaFirmeSemanal(Long idArticulo, Integer anio, Integer semana, BigDecimal cantidad) {
}
