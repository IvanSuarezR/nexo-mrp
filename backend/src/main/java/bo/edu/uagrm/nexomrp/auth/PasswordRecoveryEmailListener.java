package bo.edu.uagrm.nexomrp.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class PasswordRecoveryEmailListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(PasswordRecoveryEmailListener.class);
    private final ObjectProvider<PasswordRecoveryEmailSender> emailSenderProvider;

    public PasswordRecoveryEmailListener(ObjectProvider<PasswordRecoveryEmailSender> emailSenderProvider) {
        this.emailSenderProvider = emailSenderProvider;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void enviar(PasswordRecoveryRequestedEvent event) {
        PasswordRecoveryEmailSender sender = emailSenderProvider.getIfAvailable();
        if (sender == null) return;
        try {
            sender.enviarCodigo(event.correoDestino(), event.codigo());
        } catch (RuntimeException exception) {
            LOGGER.warn("No se pudo enviar el correo de recuperacion de contrasena.");
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void enviarAviso(PasswordChangedEvent event) {
        PasswordRecoveryEmailSender sender = emailSenderProvider.getIfAvailable();
        if (sender == null) return;
        try {
            sender.enviarAvisoCambioPassword(event.correoDestino());
        } catch (RuntimeException exception) {
            LOGGER.warn("No se pudo enviar el aviso de cambio de contrasena.");
        }
    }
}
