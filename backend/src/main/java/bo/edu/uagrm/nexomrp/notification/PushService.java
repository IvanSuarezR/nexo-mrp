package bo.edu.uagrm.nexomrp.notification;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush;
import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush.MensajePush;
import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush.Resultado;

/**
 * Teléfonos registrados y envío de avisos push (HU-46). El aviso sale después de confirmar la transacción que
 * lo originó y en otro hilo: una corrida MRP o un movimiento no esperan a Firebase ni fallan si no responde.
 */
@Service
public class PushService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PushService.class);
    private static final Set<String> PLATAFORMAS = Set.of("ANDROID", "IOS", "WEB");

    private final DispositivoPushRepository dispositivos;
    private final EnviadorPush enviador;
    private final Executor ejecutor;

    public PushService(DispositivoPushRepository dispositivos, EnviadorPush enviador,
            @Qualifier("taskExecutor") Executor ejecutor) {
        this.dispositivos = dispositivos;
        this.enviador = enviador;
        this.ejecutor = ejecutor;
    }

    /** Registra el teléfono para la cuenta; si el token ya era de otra cuenta, pasa a esta. */
    @Transactional
    public EstadoPush registrar(Long idUsuario, String token, String plataforma) {
        return registrarEn(TenantContext.requireTenantId(), idUsuario, token, plataforma);
    }

    /** El teléfono del Super Admin, que recibe los avisos de la plataforma y no es de ninguna empresa. */
    @Transactional
    public EstadoPush registrarPlataforma(Long idUsuario, String token, String plataforma) {
        return registrarEn(null, idUsuario, token, plataforma);
    }

    private EstadoPush registrarEn(Long empresa, Long idUsuario, String token, String plataforma) {
        String limpio = token == null ? "" : token.trim();
        if (limpio.length() < 20 || limpio.length() > 512) {
            throw new BadRequestException("El identificador del teléfono no es válido.");
        }
        String tipo = plataforma == null || plataforma.isBlank() ? "ANDROID" : plataforma.trim().toUpperCase();
        if (!PLATAFORMAS.contains(tipo)) {
            throw new BadRequestException("Plataforma no reconocida: " + plataforma);
        }
        dispositivos.findByToken(limpio).ifPresentOrElse(
                existente -> existente.reasignar(empresa, idUsuario, tipo),
                () -> dispositivos.save(new DispositivoPush(empresa, idUsuario, limpio, tipo)));
        return estado(idUsuario);
    }

    /** Al cerrar sesión en el teléfono deja de recibir avisos de esa cuenta. */
    @Transactional
    public EstadoPush quitar(Long idUsuario, String token) {
        if (token != null && !token.isBlank()) {
            dispositivos.quitar(token.trim(), idUsuario);
        }
        return estado(idUsuario);
    }

    @Transactional(readOnly = true)
    public EstadoPush estado(Long idUsuario) {
        return new EstadoPush(enviador.activo(), dispositivos.countByIdUsuario(idUsuario));
    }

    /** Aviso de prueba a los teléfonos de la propia cuenta; responde cuántos lo recibieron de Firebase. */
    public PruebaPush probar(Long idUsuario) {
        return probar(idUsuario, "Si lo ves, este teléfono recibe las alertas de quiebres y del MRP.", "/notificaciones");
    }

    public PruebaPush probar(Long idUsuario, String cuerpo, String ruta) {
        List<DispositivoPush> propios = dispositivos.findByIdUsuarioIn(List.of(idUsuario));
        if (!enviador.activo() || propios.isEmpty()) {
            return new PruebaPush(enviador.activo(), propios.size(), 0);
        }
        int enviados = entregar(propios, new MensajePush("Aviso de prueba de NexoMRP", cuerpo, ruta, true));
        return new PruebaPush(true, propios.size(), enviados);
    }

    /**
     * Envía el aviso a los teléfonos de esas cuentas cuando se confirme la transacción en curso (o enseguida si
     * no hay ninguna). Nunca lanza: un fallo de Firebase no deshace lo que originó el aviso.
     */
    public void enviarA(Collection<Long> idsUsuario, MensajePush mensaje) {
        if (!enviador.activo() || idsUsuario == null || idsUsuario.isEmpty()) {
            return;
        }
        List<Long> ids = List.copyOf(idsUsuario);
        Runnable envio = () -> ejecutor.execute(() -> {
            try {
                entregar(dispositivos.findByIdUsuarioIn(ids), mensaje);
            } catch (RuntimeException e) {
                LOGGER.warn("No se pudieron enviar los avisos push: {}", e.getMessage());
            }
        });
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    envio.run();
                }
            });
        } else {
            envio.run();
        }
    }

    private int entregar(List<DispositivoPush> destino, MensajePush mensaje) {
        int enviados = 0;
        List<String> invalidos = new ArrayList<>();
        for (DispositivoPush dispositivo : destino) {
            Resultado resultado = enviador.enviar(dispositivo.getToken(), mensaje);
            if (resultado == Resultado.ENVIADO) {
                enviados++;
            } else if (resultado == Resultado.TOKEN_INVALIDO) {
                invalidos.add(dispositivo.getToken());
            }
        }
        if (!invalidos.isEmpty()) {
            dispositivos.quitarTokens(invalidos);
            LOGGER.info("Se quitaron {} teléfonos que ya no reciben avisos", invalidos.size());
        }
        return enviados;
    }

    /** @param servicioActivo si el servidor tiene Firebase configurado. */
    public record EstadoPush(boolean servicioActivo, long dispositivos) {
    }

    public record PruebaPush(boolean servicioActivo, long dispositivos, int enviados) {
    }
}
