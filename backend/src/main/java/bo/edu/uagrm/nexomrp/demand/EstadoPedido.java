package bo.edu.uagrm.nexomrp.demand;

/**
 * Estado de un pedido de cliente. Alineado con la restricción CHECK de
 * {@code pedido_cliente.estado} definida en V14 / db2.5.txt.
 * Los pedidos CONFIRMADO constituyen demanda independiente que consolida el
 * Plan Maestro de Producción (HU-17).
 */
public enum EstadoPedido {
    BORRADOR,
    CONFIRMADO,
    EN_PRODUCCION,
    COMPLETADO,
    CANCELADO
}
