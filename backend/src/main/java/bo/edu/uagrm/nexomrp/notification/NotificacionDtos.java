package bo.edu.uagrm.nexomrp.notification;

import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public final class NotificacionDtos {
    private NotificacionDtos() {
    }

    public record NotificacionResponse(
            Long id, TipoNotificacion tipo, SeveridadNotificacion severidad,
            String titulo, String detalle, Long articuloId, String articuloCodigo,
            String origen, String referenciaEvento, String rutaDestino,
            boolean leida, Instant creadaEn, Instant leidaEn) {
        static NotificacionResponse from(Notificacion n) {
            return new NotificacionResponse(n.getId(), n.getTipo(), n.getSeveridad(),
                    n.getTitulo(), n.getDetalle(),
                    n.getArticulo() == null ? null : n.getArticulo().getId(),
                    n.getArticulo() == null ? null : n.getArticulo().getCodigo(),
                    n.getOrigen(), n.getReferenciaEvento(), n.getRutaDestino(),
                    n.isLeida(), n.getCreadaEn(), n.getLeidaEn());
        }
    }

    public record ResumenResponse(long noLeidas) {
    }

    public record PreferenciaResponse(TipoNotificacion tipo, boolean habilitada) {
        static PreferenciaResponse from(PreferenciaNotificacion p) {
            return new PreferenciaResponse(p.getTipo(), p.isHabilitada());
        }
    }

    public record PreferenciaItemRequest(@NotNull TipoNotificacion tipo, boolean habilitada) {
    }

    public record ActualizarPreferenciasRequest(@NotNull List<@Valid PreferenciaItemRequest> preferencias) {
    }

    /** Token de Firebase Cloud Messaging del teléfono (HU-46). */
    public record DispositivoRequest(@NotNull @jakarta.validation.constraints.Size(min = 20, max = 512) String token,
            String plataforma) {
    }
}
