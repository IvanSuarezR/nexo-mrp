package bo.edu.uagrm.nexomrp.bom;

/**
 * Estado de una versión de la lista de materiales (HU-09): la ACTIVA es la vigente hoy; una PROGRAMADA entra en vigencia
 * en una fecha futura; las anteriores quedan INACTIVAS con su vigencia; un BORRADOR todavía se está armando.
 */
public enum EstadoBom {
    ACTIVO,
    INACTIVO,
    BORRADOR,
    PROGRAMADA
}
