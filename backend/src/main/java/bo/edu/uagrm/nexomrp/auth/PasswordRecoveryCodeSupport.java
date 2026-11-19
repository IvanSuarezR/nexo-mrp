package bo.edu.uagrm.nexomrp.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PasswordRecoveryCodeSupport {
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int LIMIT = 5;
    private final byte[] pepper;
    private final ConcurrentHashMap<String, ArrayDeque<Instant>> requests = new ConcurrentHashMap<>();

    public PasswordRecoveryCodeSupport(
            @Value("${PASSWORD_RECOVERY_CODE_PEPPER:}") String configuredPepper,
            @Value("${app.password-recovery.mail-enabled:false}") boolean mailEnabled) {
        if (mailEnabled && configuredPepper.isBlank()) {
            throw new IllegalStateException("PASSWORD_RECOVERY_CODE_PEPPER es obligatorio cuando el correo de recuperación está habilitado.");
        }
        if (configuredPepper.isBlank()) {
            byte[] ephemeral = new byte[32];
            new SecureRandom().nextBytes(ephemeral);
            this.pepper = ephemeral;
        } else {
            this.pepper = configuredPepper.getBytes(StandardCharsets.UTF_8);
        }
    }

    public String generarCodigo() {
        return String.format(Locale.ROOT, "%06d", new SecureRandom().nextInt(1_000_000));
    }

    public byte[] hashCodigo(String codigo, String emailNormalizado) {
        return hmac("code\0" + (codigo == null ? "" : codigo) + "\0" + emailNormalizado);
    }

    public boolean comparar(byte[] esperado, byte[] recibido) {
        return MessageDigest.isEqual(esperado, recibido);
    }

    public boolean permitirEmail(String emailNormalizado, String operacion) {
        String key = java.util.HexFormat.of().formatHex(hmac("rate\0" + operacion + "\0" + emailNormalizado));
        Instant now = Instant.now();
        ArrayDeque<Instant> bucket = requests.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (bucket) {
            while (!bucket.isEmpty() && bucket.peekFirst().isBefore(now.minus(WINDOW))) bucket.removeFirst();
            if (bucket.size() >= LIMIT) return false;
            bucket.addLast(now);
            return true;
        }
    }

    private byte[] hmac(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pepper, "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 no está disponible.", exception);
        }
    }
}
