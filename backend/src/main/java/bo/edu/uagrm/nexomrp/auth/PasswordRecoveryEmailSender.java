package bo.edu.uagrm.nexomrp.auth;

public interface PasswordRecoveryEmailSender {

    void enviarCodigo(String correoDestino, String codigo);

    void enviarAvisoCambioPassword(String correoDestino);
}
