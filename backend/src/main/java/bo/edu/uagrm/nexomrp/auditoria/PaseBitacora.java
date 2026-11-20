package bo.edu.uagrm.nexomrp.auditoria;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.PaseResponse;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;

/**
 * Llave de acceso del Super Admin a las bitácoras de las empresas y a la copia cifrada (caja negra).
 *
 * <p>Quien conoce la clave de la bitácora ({@code BITACORA_CLAVE}, la misma que cifra los archivos)
 * recibe un pase firmado que vale 30 minutos: así la clave se escribe una vez y no viaja en cada
 * consulta. El pase solo sirve para el mismo usuario. Tras 5 claves incorrectas en 15 minutos se
 * rechazan los intentos de ese usuario hasta que pase la ventana.
 *
 * <p>Con {@code BITACORA_CLAVE_ACCESO} hay además una clave de acceso fácil de escribir (para presentar el proyecto):
 * abre las bitácoras igual que la de cifrado, que no cambia, así que los archivos ya guardados se siguen leyendo. Solo
 * sirve dentro de la cuenta del Super Admin.
 */
@Component
public class PaseBitacora {

    private static final Duration VIGENCIA = Duration.ofMinutes(30);
    private static final Duration VENTANA_INTENTOS = Duration.ofMinutes(15);
    private static final int MAXIMO_INTENTOS = 5;

    private final byte[] clave;
    private final byte[] accesoHash;
    private final byte[] llaveFirma;
    private final Map<String, Deque<Instant>> fallidos = new ConcurrentHashMap<>();

    public PaseBitacora(AuditoriaProperties propiedades,
            @Value("${app.auditoria.clave-acceso:}") String claveAcceso) {
        this.accesoHash = claveAcceso == null || claveAcceso.isBlank()
                ? null
                : sha256(claveAcceso.trim().getBytes(StandardCharsets.UTF_8));
        String configurada = propiedades.clave();
        if (configurada == null || configurada.isBlank()) {
            this.clave = null;
            this.llaveFirma = null;
        } else {
            this.clave = Base64.getDecoder().decode(configurada.trim());
            // La firma de los pases usa una llave derivada: la clave de cifrado no se reutiliza tal cual.
            this.llaveFirma = sha256(("nexomrp-pase-bitacora|" + configurada.trim()).getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Sin clave configurada no hay archivos cifrados ni forma de abrir las bitácoras de las empresas. */
    public boolean activa() {
        return clave != null;
    }

    public PaseResponse emitir(String usuario, String claveIngresada) {
        if (clave == null) {
            throw new ConflictException(
                    "La bitácora cifrada no está activa en este servidor: configura BITACORA_CLAVE.");
        }
        String quien = usuario.toLowerCase(Locale.ROOT);
        if (intentosRecientes(quien) >= MAXIMO_INTENTOS) {
            throw new ConflictException("Demasiados intentos con una clave incorrecta. Espera 15 minutos.");
        }
        if (!MessageDigest.isEqual(clave, decodificar(claveIngresada)) && !esClaveDeAcceso(claveIngresada)) {
            fallidos.computeIfAbsent(quien, k -> new ArrayDeque<>()).addLast(Instant.now());
            throw new BadRequestException("La clave no corresponde a la bitácora.");
        }
        fallidos.remove(quien);
        Instant vence = Instant.now().plus(VIGENCIA);
        String carga = quien + "|" + vence.getEpochSecond();
        String pase = Base64.getUrlEncoder().withoutPadding().encodeToString(carga.getBytes(StandardCharsets.UTF_8))
                + "." + firmar(carga);
        return new PaseResponse(pase, vence);
    }

    /** Falla con {@link BitacoraBloqueadaException} si el pase no es de este usuario, venció o fue alterado. */
    public void validar(String usuario, String pase) {
        if (clave == null || pase == null || pase.isBlank()) {
            throw new BitacoraBloqueadaException();
        }
        String[] partes = pase.trim().split("\\.");
        if (partes.length != 2) {
            throw new BitacoraBloqueadaException();
        }
        String carga;
        try {
            carga = new String(Base64.getUrlDecoder().decode(partes[0]), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new BitacoraBloqueadaException();
        }
        if (!MessageDigest.isEqual(firmar(carga).getBytes(StandardCharsets.UTF_8),
                partes[1].getBytes(StandardCharsets.UTF_8))) {
            throw new BitacoraBloqueadaException();
        }
        String[] campos = carga.split("\\|");
        boolean vigente;
        try {
            vigente = campos.length == 2 && Instant.now().getEpochSecond() <= Long.parseLong(campos[1]);
        } catch (NumberFormatException e) {
            vigente = false;
        }
        if (!vigente || !campos[0].equals(usuario.toLowerCase(Locale.ROOT))) {
            throw new BitacoraBloqueadaException();
        }
    }

    private int intentosRecientes(String usuario) {
        Deque<Instant> intentos = fallidos.get(usuario);
        if (intentos == null) {
            return 0;
        }
        Instant desde = Instant.now().minus(VENTANA_INTENTOS);
        synchronized (intentos) {
            while (!intentos.isEmpty() && intentos.peekFirst().isBefore(desde)) {
                intentos.pollFirst();
            }
            return intentos.size();
        }
    }

    private boolean esClaveDeAcceso(String texto) {
        return accesoHash != null && texto != null
                && MessageDigest.isEqual(accesoHash, sha256(texto.trim().getBytes(StandardCharsets.UTF_8)));
    }

    private static byte[] decodificar(String texto) {
        if (texto == null) {
            return new byte[0];
        }
        try {
            return Base64.getDecoder().decode(texto.trim());
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    private String firmar(String carga) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(llaveFirma, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(carga.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo firmar el pase de la bitácora", e);
        }
    }

    private static byte[] sha256(byte[] datos) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(datos);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** El pase falta, venció o no es válido: la bitácora de la empresa sigue cerrada. */
    public static class BitacoraBloqueadaException extends RuntimeException {
        public BitacoraBloqueadaException() {
            super("Abre la bitácora con su clave para ver los registros de las empresas.");
        }
    }
}
