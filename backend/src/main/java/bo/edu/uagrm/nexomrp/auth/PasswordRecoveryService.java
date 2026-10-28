package bo.edu.uagrm.nexomrp.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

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
    private static final Duration CODE_TTL = Duration.ofMinutes(10);
    private static final Duration SEND_COOLDOWN = Duration.ofSeconds(60);
    private static final String GENERIC_FAILURE = "Código inválido o expirado";
    private static final Pattern PASSWORD_LETTER = Pattern.compile(".*\\p{L}.*");
    private static final Pattern PASSWORD_DIGIT = Pattern.compile(".*\\d.*");
    private static final Set<String> COMMON_PASSWORDS = Set.of(
            "password", "password1", "12345678", "123456789", "qwerty123", "admin123");

    private final UsuarioRepository usuarioRepository;
    private final PasswordRecoveryTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<PasswordRecoveryEmailSender> emailSenderProvider;
    private final ApplicationEventPublisher eventPublisher;
    private final PasswordRecoveryCodeSupport codeSupport;

    public PasswordRecoveryService(UsuarioRepository usuarioRepository,
            PasswordRecoveryTokenRepository tokenRepository, PasswordEncoder passwordEncoder,
            ObjectProvider<PasswordRecoveryEmailSender> emailSenderProvider,
            ApplicationEventPublisher eventPublisher, PasswordRecoveryCodeSupport codeSupport) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailSenderProvider = emailSenderProvider;
        this.eventPublisher = eventPublisher;
        this.codeSupport = codeSupport;
    }

    @Transactional
    public void solicitar(String correo) {
        String email = normalizar(correo);
        if (email == null) {
            codeSupport.hashCodigo("000000", "");
            return;
        }
        boolean allowed = codeSupport.permitirEmail(email, "request");
        List<Usuario> usuarios = usuarioRepository.findByEmailIgnoreCaseParaRecuperacion(email);
        if (!allowed || usuarios.size() != 1 || !usuarios.get(0).isActivo()
                || emailSenderProvider.getIfAvailable() == null) {
            codeSupport.hashCodigo("000000", email);
            return;
        }

        Usuario usuario = usuarios.get(0);
        Instant ahora = Instant.now();
        PasswordRecoveryToken token = tokenRepository.findLockedByIdUsuario(usuario.getId()).orElse(null);
        if (token != null && token.getUltimoEnvioEn().isAfter(ahora.minus(SEND_COOLDOWN))) {
            codeSupport.hashCodigo("000000", email);
            return;
        }

        String codigo = codeSupport.generarCodigo();
        String hash = java.util.HexFormat.of().formatHex(codeSupport.hashCodigo(codigo, email));
        if (token == null) {
            tokenRepository.save(new PasswordRecoveryToken(hash, usuario, ahora, ahora.plus(CODE_TTL)));
        } else {
            token.reemplazarCodigo(hash, ahora, ahora.plus(CODE_TTL));
        }
        eventPublisher.publishEvent(new PasswordRecoveryRequestedEvent(usuario.getEmail(), codigo));
    }

    @Transactional
    public void confirmar(String correo, String codigo, String nuevaPassword) {
        String email = normalizar(correo);
        byte[] suppliedHash = codeSupport.hashCodigo(codigo, email == null ? "" : email);
        if (email == null || !codeSupport.permitirEmail(email, "confirm")) {
            codeSupport.comparar(suppliedHash, codeSupport.hashCodigo("999999", email == null ? "" : email));
            throw tokenInvalido();
        }

        List<Usuario> usuarios = usuarioRepository.findByEmailIgnoreCaseParaRecuperacion(email);
        if (usuarios.size() != 1 || !usuarios.get(0).isActivo()) {
            codeSupport.comparar(suppliedHash, codeSupport.hashCodigo("999999", email));
            throw tokenInvalido();
        }
        Usuario usuario = usuarios.get(0);
        PasswordRecoveryToken token = tokenRepository.findById(usuario.getId()).orElse(null);
        Instant ahora = Instant.now();
        boolean valido = token != null && token.getConsumidoEn() == null
                && token.getExpiraEn().isAfter(ahora) && token.getIntentos() < 5
                && codeSupport.comparar(
                        java.util.HexFormat.of().parseHex(token.getCodigoHash()), suppliedHash);
        if (!valido) {
            if (token != null) tokenRepository.registrarIntentoFallido(usuario.getId(), ahora);
            throw tokenInvalido();
        }
        validarPassword(nuevaPassword);
        if (tokenRepository.consumirSiVigente(usuario.getId(), ahora) != 1) throw tokenInvalido();

        usuario.cambiarPasswordHashYRevocarTokens(passwordEncoder.encode(nuevaPassword));
        usuario.setCredencialInicial(false);
        usuario.setIntentosFallidos(0);
        usuario.setBloqueadoHasta(null);
        tokenRepository.invalidar(usuario.getId(), ahora);
        eventPublisher.publishEvent(new PasswordChangedEvent(usuario.getEmail()));
    }

    private static void validarPassword(String password) {
        String value = password == null ? "" : password;
        if (value.length() < 8 || value.length() > 100 || !PASSWORD_LETTER.matcher(value).matches()
                || !PASSWORD_DIGIT.matcher(value).matches()
                || COMMON_PASSWORDS.contains(value.toLowerCase(Locale.ROOT))) {
            throw new BadRequestException("La contraseña debe tener 8-100 caracteres, incluir una letra y un número, y no ser común.");
        }
    }

    private static String normalizar(String correo) {
        return correo == null ? null : correo.trim().toLowerCase(Locale.ROOT);
    }

    private static BadRequestException tokenInvalido() {
        return new BadRequestException(GENERIC_FAILURE);
    }
}
