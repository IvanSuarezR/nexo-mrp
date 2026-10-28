package bo.edu.uagrm.nexomrp.auth;

public record PasswordChangedEvent(String correoDestino) {
    @Override
    public String toString() { return "PasswordChangedEvent[correoDestino=[REDACTED]]"; }
}
