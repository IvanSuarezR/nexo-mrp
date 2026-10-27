package bo.edu.uagrm.nexomrp.auth;

import org.springframework.security.authentication.BadCredentialsException;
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

    public AuthService(AuthenticationManager authenticationManager, UsuarioService usuarioService,
            JwtTokenService tokenService, TokenRevocadoRepository tokenRevocadoRepository,
            bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository suscripcionEmpresaRepository) {
        this.authenticationManager = authenticationManager;
        this.usuarioService = usuarioService;
        this.tokenService = tokenService;
        this.tokenRevocadoRepository = tokenRevocadoRepository;
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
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
    @org.springframework.transaction.annotation.Transactional
    public void resetPassword(AuthDtos.ResetPasswordRequest request) {
        usuarioService.resetPasswordDirecto(request.email(), request.nuevaPassword());
    }
}