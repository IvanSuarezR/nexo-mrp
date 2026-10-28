package bo.edu.uagrm.nexomrp.security;

import org.springframework.core.env.Environment;

/** Resuelve la configuración del superadmin, priorizando los nombres usados por Compose. */
final class SuperAdminConfiguration {

    static final String EMAIL_PREDETERMINADO = "superadmin@nexomrp.com";

    private SuperAdminConfiguration() {
    }

    static String email(Environment environment) {
        // SUPER_ADMIN_* es el nombre actual; SUPERADMIN_* se conserva como alias histórico.
        return primerValorNoVacio(
                environment.getProperty("SUPER_ADMIN_EMAIL"),
                environment.getProperty("SUPERADMIN_EMAIL"),
                EMAIL_PREDETERMINADO);
    }

    static String password(Environment environment) {
        // SUPER_ADMIN_* es el nombre actual; SUPERADMIN_* se conserva como alias histórico.
        return primerValorNoVacio(
                environment.getProperty("SUPER_ADMIN_PASSWORD"),
                environment.getProperty("SUPERADMIN_PASSWORD"),
                "");
    }

    private static String primerValorNoVacio(String primero, String segundo, String predeterminado) {
        if (primero != null && !primero.isBlank()) {
            return primero;
        }
        if (segundo != null && !segundo.isBlank()) {
            return segundo;
        }
        return predeterminado;
    }
}
