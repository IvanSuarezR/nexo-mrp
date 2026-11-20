package bo.edu.uagrm.nexomrp.notification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

import bo.edu.uagrm.nexomrp.common.Formato;
import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush.MensajePush;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

/**
 * HU-46: avisos del Super Admin en el teléfono. No son de ninguna empresa: una empresa nueva y un pago que espera su
 * aprobación (QR o transferencia). Llegan a todas las cuentas activas de la plataforma.
 */
@Service
public class AvisosPlataforma {

    public static final String RUTA_PAGOS = "/saas-admin/pagos";
    public static final String RUTA_EMPRESAS = "/saas-admin/tenants";

    private final UsuarioRepository usuarios;
    private final PushService push;

    public AvisosPlataforma(UsuarioRepository usuarios, PushService push) {
        this.usuarios = usuarios;
        this.push = push;
    }

    /** Una empresa se registró; si pagó con QR o transferencia y falta aprobarlo, el aviso lo dice. */
    public void empresaNueva(String empresa, String plan, BigDecimal monto, String metodo, boolean pagoPorVerificar) {
        if (pagoPorVerificar) {
            avisar("Pago por verificar: " + empresa,
                    "Empresa nueva en el plan " + plan + ", " + importe(monto) + " por " + metodo(metodo)
                            + ". Apruébalo en Pagos.",
                    RUTA_PAGOS);
        } else {
            avisar("Empresa nueva: " + empresa, "Se registró en el plan " + plan + " y ya está activa.", RUTA_EMPRESAS);
        }
    }

    /** Una empresa pidió un plan mayor y pagó con un comprobante que espera la aprobación. */
    public void mejoraPorVerificar(String empresa, String plan, BigDecimal monto, String metodo) {
        avisar("Pago por verificar: " + empresa,
                "Mejora al plan " + plan + ", " + importe(monto) + " por " + metodo(metodo) + ". Apruébalo en Pagos.",
                RUTA_PAGOS);
    }

    void avisar(String titulo, String detalle, String ruta) {
        List<Long> ids = usuarios.findCuentasPlataforma().stream()
                .filter(Usuario::isActivo)
                .map(Usuario::getId)
                .toList();
        push.enviarA(ids, new MensajePush(titulo, detalle, ruta, false));
    }

    /** "BASICO" → "Básico", como lo muestra la consola. */
    public static String plan(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return "";
        }
        return switch (nombre.trim().toUpperCase(Locale.ROOT)) {
            case "BASICO" -> "Básico";
            case "GRATIS" -> "Gratis";
            case "INTERMEDIO" -> "Intermedio";
            case "AVANZADO" -> "Avanzado";
            default -> nombre.substring(0, 1).toUpperCase(Locale.ROOT) + nombre.substring(1).toLowerCase(Locale.ROOT);
        };
    }

    private static String importe(BigDecimal monto) {
        return monto == null ? "" : Formato.importe(monto) + " BOB";
    }

    private static String metodo(String metodo) {
        if (metodo == null) {
            return "comprobante";
        }
        return switch (metodo.toUpperCase(Locale.ROOT)) {
            case "QR" -> "QR";
            case "TRANSFERENCIA" -> "transferencia";
            case "TARJETA" -> "tarjeta";
            default -> metodo.toLowerCase(Locale.ROOT);
        };
    }
}
