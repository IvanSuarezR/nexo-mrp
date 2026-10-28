package bo.edu.uagrm.nexomrp.auth;

public interface PasswordRecoveryEmailSender {

    void enviar(String correoDestino, String token);
}
