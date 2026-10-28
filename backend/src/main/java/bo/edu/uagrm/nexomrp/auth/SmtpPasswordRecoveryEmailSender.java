package bo.edu.uagrm.nexomrp.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.password-recovery", name = "mail-enabled", havingValue = "true")
public class SmtpPasswordRecoveryEmailSender implements PasswordRecoveryEmailSender {

    private final JavaMailSender mailSender;
    private final String remitente;
    private final String urlFrontend;

    public SmtpPasswordRecoveryEmailSender(
            JavaMailSender mailSender,
            @Value("${app.password-recovery.from:}") String remitente,
            @Value("${app.password-recovery.frontend-url:}") String urlFrontend,
            @Value("${spring.mail.host:}") String smtpHost) {
        if (remitente.isBlank() || urlFrontend.isBlank() || smtpHost.isBlank()) {
            throw new IllegalStateException(
                    "SMTP_HOST, PASSWORD_RECOVERY_FROM y PASSWORD_RECOVERY_FRONTEND_URL son obligatorios al habilitar el correo.");
        }
        this.mailSender = mailSender;
        this.remitente = remitente;
        this.urlFrontend = urlFrontend;
    }

    @Override
    public void enviar(String correoDestino, String token) {
        String base = urlFrontend.replaceAll("#.*$", "");
        String enlace = base + "#" + java.net.URLEncoder.encode(token, java.nio.charset.StandardCharsets.UTF_8);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(remitente);
        message.setTo(correoDestino);
        message.setSubject("Restablece tu contraseña de NexoMRP");
        message.setText("Usa este enlace para definir una nueva contraseña. El enlace vence en 30 minutos:\n\n"
                + enlace
                + "\n\nSi no solicitaste este cambio, ignora este mensaje.");
        mailSender.send(message);
    }
}
