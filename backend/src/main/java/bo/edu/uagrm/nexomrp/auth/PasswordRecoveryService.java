package bo.edu.uagrm.nexomrp.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Service
public class PasswordRecoveryService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration TOKEN_TTL = Duration.ofMinutes(30);

    private final UsuarioRepository usuarioRepository;
    private final PasswordRecoveryTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<PasswordRecoveryEmailSender> emailSenderProvider;
    private final ApplicationEventPublisher eventPublisher;

    public PasswordRecoveryService(
            UsuarioRepository usuarioRepository,
            PasswordRecoveryTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            ObjectProvider<PasswordRecoveryEmailSender> emailSenderProvider,
            ApplicationEventPublisher eventPublisher) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailSenderProvider = emailSenderProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void solicitar(String correo) {
        if (emailSenderProvider.getIfAvailable() == null || correo == null || correo.isBlank()) {
            return;
        }

        String correoNormalizado = correo.trim().toLowerCase(Locale.ROOT);
        Usuario usuario = usuarioRepository.findByEmailIgnoreCaseParaRecuperacion(correoNormalizado).orElse(null);
        if (usuario == null || !usuario.isActivo()) {
            return;
        }

        Instant ahora = Instant.now();
        tokenRepository.invalidarNoConsumidos(usuario.getId(), ahora);
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String tokenHash = hashToken(token);
        tokenRepository.save(new PasswordRecoveryToken(tokenHash, usuario, ahora, ahora.plus(TOKEN_TTL)));
        eventPublisher.publishEvent(new PasswordRecoveryRequestedEvent(usuario.getEmail(), token));
    }

    @Transactional
    public void confirmar(String token, String nuevaPassword) {
        String tokenHash = hashToken(token);
        Instant ahora = Instant.now();
        PasswordRecoveryToken recoveryToken = tokenRepository.findVigente(tokenHash, ahora)
                .orElseThrow(PasswordRecoveryService::tokenInvalido);

        if (tokenRepository.consumirSiVigente(tokenHash, ahora) != 1) {
            throw tokenInvalido();
        }

        Usuario usuario = recoveryToken.getUsuario();
        usuario.cambiarPasswordHashYRevocarTokens(passwordEncoder.encode(nuevaPassword));
        usuario.setCredencialInicial(false);
        usuario.setIntentosFallidos(0);
        usuario.setBloqueadoHasta(null);
    }

    static String hashToken(String token) {
        if (token == null || token.isBlank()) {
            throw tokenInvalido();
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("No está disponible SHA-256 para validar tokens de recuperación.", exception);
        }
    }

    private static BadRequestException tokenInvalido() {
        return new BadRequestException("El enlace de recuperación no es válido o expiró.");
    }
}
