package bo.edu.uagrm.nexomrp.notification;

public enum TipoNotificacion {
    STOCK_BAJO,
    EXCEPCION_MRP,
    /** HU-28: una orden de compra espera aprobación. */
    COMPRA_POR_APROBAR,
    /** HU-14: un lote con existencias vence pronto o ya venció. */
    LOTE_POR_VENCER,
    /** HU-36: un consumo o un plazo de proveedor fuera de lo normal. */
    ANOMALIA
}
