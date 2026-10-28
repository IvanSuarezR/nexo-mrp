package bo.edu.uagrm.nexomrp.config;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import bo.edu.uagrm.nexomrp.auth.TokenRevocadoRepository;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Component
public class UsuarioActivoTokenValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error ERROR = new OAuth2Error(
            "invalid_token",
            "El usuario está desactivado o ya no existe",
            null);

    private final UsuarioRepository usuarioRepository;
    private final TokenRevocadoRepository tokenRevocadoRepository;

    public UsuarioActivoTokenValidator(UsuarioRepository usuarioRepository,
            TokenRevocadoRepository tokenRevocadoRepository) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRevocadoRepository = tokenRevocadoRepository;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        String email = token.getSubject();
        Integer versionActual = email == null
                ? null
                : usuarioRepository.findTokenVersionActivoPorEmail(email).orElse(null);
        Object versionClaim = token.getClaim("tokenVersion");
        Integer versionToken = versionClaim == null
                ? 0
                : versionClaim instanceof Number number ? number.intValue() : null;
        if (versionActual == null || versionToken == null || !versionActual.equals(versionToken)
                || token.getId() == null || tokenRevocadoRepository.existsById(token.getId())) {
            return OAuth2TokenValidatorResult.failure(ERROR);
        }
        return OAuth2TokenValidatorResult.success();
    }
}
