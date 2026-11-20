package bo.edu.uagrm.nexomrp.notification.push;

/** Entrega un aviso a un teléfono (HU-46). La implementación real es Firebase Cloud Messaging. */
public interface EnviadorPush {

    /** Si hay credenciales y proyecto: sin ellos los avisos solo quedan en la app y en la web. */
    boolean activo();

    Resultado enviar(String token, MensajePush mensaje);

    enum Resultado {
        ENVIADO,
        /** El teléfono desinstaló la app o renovó su token: se borra para no reintentar. */
        TOKEN_INVALIDO,
        ERROR
    }

    /**
     * @param ruta pantalla que abre el aviso al tocarlo (por ejemplo {@code /notificaciones}).
     * @param critico si el teléfono debe sonar aunque esté en modo ahorro (prioridad alta).
     */
    record MensajePush(String titulo, String cuerpo, String ruta, boolean critico) {
    }
}
