package bo.edu.uagrm.nexomrp.auth;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

import bo.edu.uagrm.nexomrp.auth.AuthDtos.CurrentUserResponse;
import bo.edu.uagrm.nexomrp.auth.AuthDtos.LoginRequest;
import bo.edu.uagrm.nexomrp.auth.AuthDtos.LoginResponse;
import bo.edu.uagrm.nexomrp.auth.JwtTokenService.IssuedToken;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioService;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UsuarioService usuarioService;
    private final JwtTokenService tokenService;

    public AuthService(AuthenticationManager authenticationManager, UsuarioService usuarioService,
            JwtTokenService tokenService) {
        this.authenticationManager = authenticationManager;
        this.usuarioService = usuarioService;
        this.tokenService = tokenService;
    }

    public LoginResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
        Usuario user = usuarioService.findWithRolesAndPermisosByEmail(request.email());
        IssuedToken token = tokenService.issue(user);
        return new LoginResponse(token.value(), "Bearer", token.expiresAt(), CurrentUserResponse.from(user));
    }

    public CurrentUserResponse currentUser(String email) {
        return CurrentUserResponse.from(usuarioService.findWithRolesAndPermisosByEmail(email));
    }
}
