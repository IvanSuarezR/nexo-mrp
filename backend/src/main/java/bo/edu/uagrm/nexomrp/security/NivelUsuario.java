package bo.edu.uagrm.nexomrp.security;

/**
 * Los tres niveles de usuario de la plataforma (HU-49).
 *
 * <p>El nivel no se guarda: se deriva del tipo de cuenta y de los roles, así un cambio de rol
 * cambia el nivel sin estados que sincronizar.
 */
public enum NivelUsuario {

    /** Dueños del software: administran empresas, planes y suscripciones, no los datos operativos. */
    SUPER_ADMIN,

    /** Cliente que contrató la suscripción: administra usuarios y roles de su propia empresa. */
    ADMIN,

    /** Usuario creado por el Admin; accede solo a lo que permiten sus roles. */
    USUARIO;

    public static NivelUsuario de(Usuario usuario) {
        if (RolBaseService.SUPER_ADMIN.equalsIgnoreCase(usuario.getTipoUsuario())) {
            return SUPER_ADMIN;
        }
        boolean esAdmin = usuario.getRoles().stream()
                .anyMatch(rol -> RolBaseService.ADMINISTRADOR.equalsIgnoreCase(rol.getNombre()));
        return esAdmin ? ADMIN : USUARIO;
    }
}
