package bo.edu.uagrm.nexomrp.compras.orden;

/**
 * Ciclo de una orden de compra: se arma en borrador, se envía a aprobar (HU-28), se aprueba o rechaza (con motivo;
 * la rechazada se corrige y se vuelve a enviar) y se recibe en una o más entregas (HU-27).
 */
public enum EstadoOrdenCompra {
    BORRADOR,
    POR_APROBAR,
    APROBADA,
    RECHAZADA,
    PARCIAL,
    RECIBIDA,
    CANCELADA
}
