package bo.edu.uagrm.nexomrp.produccion;

/**
 * Ciclo de una orden de producción: se planifica, se libera cuando hay componentes (HU-31), se cierra con lo
 * producido (HU-32; EN_PROCESO si el cierre fue parcial) o se anula si todavía no se produjo nada.
 */
public enum EstadoOrdenProduccion {
    PLANIFICADA,
    LIBERADA,
    EN_PROCESO,
    CERRADA,
    ANULADA
}
