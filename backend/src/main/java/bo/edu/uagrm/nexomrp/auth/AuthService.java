package bo.edu.uagrm.nexomrp.auth;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

import bo.edu.uagrm.nexomrp.auth.AuthDtos.CurrentUserResponse;
import bo.edu.uagrm.nexomrp.auth.AuthDtos.LoginRequest;
import bo.edu.uagrm.nexomrp.auth.AuthDtos.LoginResponse;
import bo.edu.uagrm.nexomrp.auth.AuthDtos.UpdateProfileRequest;
import bo.edu.uagrm.nexomrp.auth.JwtTokenService.IssuedToken;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioService;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UsuarioService usuarioService;
    private final JwtTokenService tokenService;
    private final TokenRevocadoRepository tokenRevocadoRepository;
    private final bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository suscripcionEmpresaRepository;
    private final PasswordRecoveryService passwordRecoveryService;

    public AuthService(AuthenticationManager authenticationManager, UsuarioService usuarioService,
            JwtTokenService tokenService, TokenRevocadoRepository tokenRevocadoRepository,
            bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository suscripcionEmpresaRepository,
            PasswordRecoveryService passwordRecoveryService) {
        this.authenticationManager = authenticationManager;
        this.usuarioService = usuarioService;
        this.tokenService = tokenService;
        this.tokenRevocadoRepository = tokenRevocadoRepository;
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
        this.passwordRecoveryService = passwordRecoveryService;
    }

    public LoginResponse login(LoginRequest request) {
        if (usuarioService.isLoginBlocked(request.email())) {
            throw new LockedException("Acceso temporalmente bloqueado");
        }
        try {
            authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
        } catch (BadCredentialsException exception) {
            usuarioService.recordFailedLogin(request.email());
            throw exception;
        }
        usuarioService.resetFailedLogins(request.email());
        Usuario user = usuarioService.findWithRolesAndPermisosByEmail(request.email());
        IssuedToken token = tokenService.issue(user);
        return new LoginResponse(token.value(), "Bearer", token.expiresAt(),
                CurrentUserResponse.from(user, obtenerModulosEmpresa(user.getEmpresaId())));
    }

    /**
     * Emite un token con los permisos y módulos vigentes, por ejemplo después de cambiar de plan.
     * El token anterior sigue válido hasta vencer para no cortar las peticiones en curso.
     */
    public LoginResponse refresh(String email) {
        Usuario user = usuarioService.findWithRolesAndPermisosByEmail(email);
        if (!user.isActivo()) {
            throw new DisabledException("La cuenta está desactivada");
        }
        IssuedToken token = tokenService.issue(user);
        return new LoginResponse(token.value(), "Bearer", token.expiresAt(),
                CurrentUserResponse.from(user, obtenerModulosEmpresa(user.getEmpresaId())));
    }

    public void logout(Jwt jwt) {
        if (jwt.getId() != null && jwt.getExpiresAt() != null) {
            tokenRevocadoRepository.save(new TokenRevocado(jwt.getId(), jwt.getExpiresAt()));
        }
    }

    public CurrentUserResponse currentUser(String email) {
        Usuario user = usuarioService.findWithRolesAndPermisosByEmail(email);
        return CurrentUserResponse.from(user, obtenerModulosEmpresa(user.getEmpresaId()));
    }

    private java.util.Set<String> obtenerModulosEmpresa(Long empresaId) {
        if (empresaId == null) {
            return java.util.Set.of();
        }
        return suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresaId)
                .map(bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa::getPlan)
                .map(bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion::getModulos)
                .orElse(java.util.Set.of());
    }

    public CurrentUserResponse updateCurrentUser(String email, UpdateProfileRequest request) {
        return usuarioService.updateOwnProfile(email, request);
    }

    public CurrentUserResponse actualizarPreferencias(String email, AuthDtos.PreferenciasRequest request) {
        usuarioService.actualizarTema(email, request.tema());
        return currentUser(email);
    }

    public AuthDtos.RecuperacionEstadoResponse estadoRecuperacion() {
        return new AuthDtos.RecuperacionEstadoResponse(passwordRecoveryService.correoHabilitado());
    }
    public void solicitarRecuperacion(AuthDtos.RequestPasswordRecovery request) {
        passwordRecoveryService.solicitar(request.email());
    }

    public void confirmarRecuperacion(AuthDtos.ConfirmPasswordRecovery request) {
        passwordRecoveryService.confirmar(request.token(), request.nuevaPassword());
    }
}
