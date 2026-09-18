package bo.edu.uagrm.nexomrp.config;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Component
public class UsuarioActivoTokenValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error ERROR = new OAuth2Error(
            "invalid_token",
            "El usuario está desactivado o ya no existe",
            null);

    private final UsuarioRepository usuarioRepository;

    public UsuarioActivoTokenValidator(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        String email = token.getSubject();
        if (email == null || !usuarioRepository.existsByEmailIgnoreCaseAndActivoTrue(email)) {
            return OAuth2TokenValidatorResult.failure(ERROR);
        }
        return OAuth2TokenValidatorResult.success();
    }
}
