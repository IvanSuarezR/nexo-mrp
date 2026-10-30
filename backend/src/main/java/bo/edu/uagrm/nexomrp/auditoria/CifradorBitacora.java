package bo.edu.uagrm.nexomrp.auditoria;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Cifra cada línea de la bitácora con AES-256-GCM. Formato de línea: {@code v1:} + Base64 de
 * (nonce de 12 bytes | texto cifrado | etiqueta de 16 bytes), el mismo que descifra
 * {@code scripts/leer-bitacora.py} con la librería {@code cryptography}.
 */
public class CifradorBitacora {

    private static final String PREFIJO = "v1:";
    private static final int NONCE = 12;
    private static final int ETIQUETA_BITS = 128;

    private final SecretKeySpec clave;
    private final SecureRandom aleatorio = new SecureRandom();

    public CifradorBitacora(String claveBase64) {
        byte[] bytes = Base64.getDecoder().decode(claveBase64.trim());
        if (bytes.length != 32) {
            throw new IllegalArgumentException("La clave de la bitácora debe tener 32 bytes (AES-256) en Base64.");
        }
        this.clave = new SecretKeySpec(bytes, "AES");
    }

    public String cifrar(String texto) {
        try {
            byte[] nonce = new byte[NONCE];
            aleatorio.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, clave, new GCMParameterSpec(ETIQUETA_BITS, nonce));
            byte[] cifrado = cipher.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            byte[] salida = new byte[NONCE + cifrado.length];
            System.arraycopy(nonce, 0, salida, 0, NONCE);
            System.arraycopy(cifrado, 0, salida, NONCE, cifrado.length);
            return PREFIJO + Base64.getEncoder().encodeToString(salida);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo cifrar la bitácora", e);
        }
    }

    public String descifrar(String linea) {
        if (!linea.startsWith(PREFIJO)) {
            throw new IllegalArgumentException("Formato de línea desconocido");
        }
        try {
            byte[] datos = Base64.getDecoder().decode(linea.substring(PREFIJO.length()));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, clave, new GCMParameterSpec(ETIQUETA_BITS, datos, 0, NONCE));
            return new String(cipher.doFinal(datos, NONCE, datos.length - NONCE), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("La línea no se puede descifrar: clave incorrecta o línea alterada", e);
        }
    }
}
