package bo.edu.uagrm.nexomrp.demand;

import java.math.BigDecimal;

/**
 * Línea de demanda firme con el pedido de origen, sin agregar.
 *
 * <p>La usa el rastreo de origen del MRP (HU-23): permite vincular cada requerimiento con el
 * pedido de cliente que lo origina. Para la demanda agregada del MPS se usa
 * {@link DemandaFirmeSemanal}.</p>
 */
public record DemandaFirmePedido(
    Long idPedido,
    Long idArticulo,
    Integer anio,
    Integer semana,
    BigDecimal cantidad
) {
}
