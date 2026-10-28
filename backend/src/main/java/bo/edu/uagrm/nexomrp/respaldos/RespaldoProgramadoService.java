package bo.edu.uagrm.nexomrp.respaldos;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import bo.edu.uagrm.nexomrp.auditoria.AuditoriaService;
import bo.edu.uagrm.nexomrp.auditoria.EventoAuditoria;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.service.SaasService;

/**
 * Respaldos automáticos (HU-53). Cada 15 minutos revisa qué empresas tienen un respaldo pendiente según
 * su programación y si su plan lo permite. En Cloud Run, sin instancias activas no corre el reloj
 * interno: por eso también lo puede disparar Cloud Scheduler mediante {@link RespaldoController}.
 */
@Service
public class RespaldoProgramadoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RespaldoProgramadoService.class);

    private final ProgramacionRespaldoRepository programaciones;
    private final RespaldoService respaldoService;
    private final SaasService saasService;
    private final AuditoriaService auditoria;

    public RespaldoProgramadoService(
            ProgramacionRespaldoRepository programaciones,
            RespaldoService respaldoService,
            SaasService saasService,
            AuditoriaService auditoria) {
        this.programaciones = programaciones;
        this.respaldoService = respaldoService;
        this.saasService = saasService;
        this.auditoria = auditoria;
    }

    @Scheduled(cron = "${app.respaldos.cron:0 */15 * * * *}")
    public void alReloj() {
        ejecutarPendientes();
    }

    /** @return cantidad de respaldos automáticos generados. */
    public synchronized int ejecutarPendientes() {
        Instant ahora = Instant.now();
        List<ProgramacionRespaldo> activas = programaciones.findByActivoTrue();
        int generados = 0;
        for (ProgramacionRespaldo programacion : activas) {
            Long empresa = programacion.getIdEmpresa();
            if (!programacion.tocaRespaldar(ahora)) {
                continue;
            }
            try {
                boolean[] hecho = {false};
                TenantContext.runAs(empresa, () -> {
                    if (!saasService.permiteRespaldosAutomaticos(empresa)) {
                        return;
                    }
                    var respaldo = respaldoService.generar(empresa, List.of(), RespaldoEmpresa.AUTOMATICO, "sistema");
                    programacion.registrarRespaldo(ahora);
                    programaciones.save(programacion);
                    respaldoService.podarAutomaticos(empresa, programacion.getRetener());
                    registrar(empresa, respaldo.id(), 201);
                    hecho[0] = true;
                });
                generados += hecho[0] ? 1 : 0;
            } catch (RuntimeException e) {
                LOGGER.error("Falló el respaldo automático de la empresa {}", empresa, e);
                registrar(empresa, null, 500);
            }
        }
        return generados;
    }

    private void registrar(Long empresa, Long idRespaldo, int resultado) {
        auditoria.registrar(new EventoAuditoria(empresa, "sistema", Instant.now().truncatedTo(ChronoUnit.MILLIS),
                "interno", "programador de respaldos", "POST", "/interno/respaldos/automatico",
                "RESPALDO_AUTOMATICO", "RespaldoProgramadoService.ejecutarPendientes", "respaldos",
                idRespaldo == null ? null : String.valueOf(idRespaldo), resultado, null));
    }
}
