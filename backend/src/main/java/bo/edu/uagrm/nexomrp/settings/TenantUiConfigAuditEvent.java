package bo.edu.uagrm.nexomrp.settings;

import java.time.Instant;

public record TenantUiConfigAuditEvent(
        Long empresaId,
        Long usuarioId,
        String usuario,
        String operacion,
        String ip,
        Instant fecha) {
}