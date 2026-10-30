package bo.edu.uagrm.nexomrp.auditoria;

import java.time.Instant;

/**
 * Lo que se registra de una operación. Los textos llegan ya recortados al tamaño de su columna para
 * que el hash calculado al guardar sea el mismo que se recalcula al verificar.
 *
 * @param idEmpresa empresa del token; {@code null} para la plataforma o sin sesión.
 * @param usuario   correo del token o, en un inicio de sesión, el correo enviado.
 * @param operacion código legible: CREAR, ACTUALIZAR, INICIO_SESION, ACCESO_DENEGADO...
 * @param accion    controlador y método que atendió la petición.
 * @param resultado código HTTP de la respuesta.
 * @param datos     cuerpo enviado con contraseñas y tokens enmascarados.
 */
public record EventoAuditoria(
        Long idEmpresa,
        String usuario,
        Instant fecha,
        String ip,
        String agente,
        String metodo,
        String ruta,
        String operacion,
        String accion,
        String entidad,
        String idEntidad,
        int resultado,
        String datos) {
}
