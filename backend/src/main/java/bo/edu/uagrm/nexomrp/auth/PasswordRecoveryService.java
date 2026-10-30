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
import org.springframework.beans.factory.annotation.Value;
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
    private final String urlFrontendConfigurada;

    public PasswordRecoveryService(
            UsuarioRepository usuarioRepository,
            PasswordRecoveryTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            ObjectProvider<PasswordRecoveryEmailSender> emailSenderProvider,
            ApplicationEventPublisher eventPublisher,
            @Value("${app.password-recovery.frontend-url:}") String urlFrontendConfigurada) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailSenderProvider = emailSenderProvider;
        this.eventPublisher = eventPublisher;
        this.urlFrontendConfigurada = urlFrontendConfigurada == null ? "" : urlFrontendConfigurada.trim();
    }

    /**
     * Página de recuperación de la web: la configurada en {@code PASSWORD_RECOVERY_FRONTEND_URL} o, si
     * no hay, la del sitio desde el que el Admin pidió el enlace (cabecera {@code Origin}).
     */
    public String urlRecuperacion(String origen) {
        if (!urlFrontendConfigurada.isBlank()) {
            return urlFrontendConfigurada;
        }
        if (origen != null && origen.matches("https?://[A-Za-z0-9.\\-]+(:\\d+)?/?")) {
            return origen.replaceAll("/+$", "") + "/recuperar-password";
        }
        throw new BadRequestException(
                "No se pudo armar el enlace: configura PASSWORD_RECOVERY_FRONTEND_URL con la página de recuperación.");
    }

    /** Sin servidor de correo configurado nadie recibe el enlace: el Admin lo genera desde Usuarios. */
    public boolean correoHabilitado() {
        return emailSenderProvider.getIfAvailable() != null;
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

        String token = emitirToken(usuario);
        eventPublisher.publishEvent(new PasswordRecoveryRequestedEvent(usuario.getEmail(), token));
    }

    /**
     * Enlace de un solo uso que el Admin (o el Super Admin) entrega a la persona por un medio seguro
     * cuando el correo no está configurado. Anula los enlaces anteriores de esa cuenta.
     *
     * @param urlFrontend dirección de la página {@code /recuperar-password} de la web.
     */
    @Transactional
    public AuthDtos.EnlaceRecuperacionResponse generarEnlace(Long idUsuario, String urlFrontend) {
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new BadRequestException("La cuenta no existe."));
        if (!usuario.isActivo()) {
            throw new BadRequestException("La cuenta está desactivada: actívala antes de generar el enlace.");
        }
        String token = emitirToken(usuario);
        return new AuthDtos.EnlaceRecuperacionResponse(enlace(urlFrontend, token), Instant.now().plus(TOKEN_TTL));
    }

    private String emitirToken(Usuario usuario) {
        Instant ahora = Instant.now();
        tokenRepository.invalidarNoConsumidos(usuario.getId(), ahora);
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokenRepository.save(new PasswordRecoveryToken(hashToken(token), usuario, ahora, ahora.plus(TOKEN_TTL)));
        return token;
    }

    /**
     * La página de la web lee el token del fragmento ({@code #token=...}): el fragmento no viaja al
     * servidor ni queda en los registros de acceso.
     */
    static String enlace(String urlFrontend, String token) {
        String base = urlFrontend.replaceAll("#.*$", "");
        return base + "#token=" + java.net.URLEncoder.encode(token, StandardCharsets.UTF_8);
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
