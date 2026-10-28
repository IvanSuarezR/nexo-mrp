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

    public SmtpPasswordRecoveryEmailSender(JavaMailSender mailSender,
            @Value("${app.password-recovery.from:}") String remitente,
            @Value("${spring.mail.host:}") String smtpHost) {
        if (remitente.isBlank() || smtpHost.isBlank()) {
            throw new IllegalStateException("SMTP_HOST y PASSWORD_RECOVERY_FROM son obligatorios al habilitar el correo.");
        }
        this.mailSender = mailSender;
        this.remitente = remitente;
    }

    @Override
    public void enviarCodigo(String correoDestino, String codigo) {
        enviar(correoDestino, "Tu codigo de recuperacion de NexoMRP",
                "Tu codigo de recuperacion es: " + codigo + "\n\nVence en 10 minutos. Si no solicitaste este cambio, ignora este mensaje.");
    }

    @Override
    public void enviarAvisoCambioPassword(String correoDestino) {
        enviar(correoDestino, "Tu contrasena fue cambiada",
                "La contrasena de tu cuenta NexoMRP fue cambiada. Si no fuiste tu, contacta al administrador de tu organizacion.");
    }

    private void enviar(String destino, String asunto, String contenido) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(remitente);
        message.setTo(destino);
        message.setSubject(asunto);
        message.setText(contenido);
        mailSender.send(message);
    }
}
