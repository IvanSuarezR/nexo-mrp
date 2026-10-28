package bo.edu.uagrm.nexomrp.auth;

public record PasswordRecoveryRequestedEvent(String correoDestino, String codigo) {
    @Override
    public String toString() {
        return "PasswordRecoveryRequestedEvent[correoDestino=[REDACTED], codigo=[REDACTED]]";
    }
}
