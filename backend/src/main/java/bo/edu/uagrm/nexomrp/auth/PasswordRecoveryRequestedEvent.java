package bo.edu.uagrm.nexomrp.auth;

public record PasswordRecoveryRequestedEvent(String correoDestino, String token) {
    @Override
    public String toString() {
        return "PasswordRecoveryRequestedEvent[correoDestino=[REDACTED], token=[REDACTED]]";
    }
}
