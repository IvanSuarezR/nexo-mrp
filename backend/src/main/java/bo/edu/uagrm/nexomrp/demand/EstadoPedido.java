package bo.edu.uagrm.nexomrp.demand;

/**
 * Estado de un pedido de cliente. Solo los pedidos FIRME constituyen demanda
 * independiente y los toma el Plan Maestro de Producción (HU-17).
 */
public enum EstadoPedido {
    FIRME,
    CANCELADO
}
