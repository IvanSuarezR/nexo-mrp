package bo.edu.uagrm.nexomrp.inventory;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import bo.edu.uagrm.nexomrp.common.Formato;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.notification.NotificacionService;
import bo.edu.uagrm.nexomrp.notification.SeveridadNotificacion;
import bo.edu.uagrm.nexomrp.notification.TipoNotificacion;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;

/**
 * Sp3-21: avisa de los lotes con existencias que vencen dentro de 30 días (una vez por lote) y de los que ya vencieron
 * (otra vez). Corre cada hora; el aviso no se repite gracias a su clave.
 */
@Service
public class AlertaVencimientoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AlertaVencimientoService.class);
    static final int DIAS_AVISO = 30;
    private static final ZoneId ZONA = ZoneId.of("America/La_Paz");

    private final EmpresaRepository empresas;
    private final LoteStockRepository lotes;
    private final NotificacionService notificaciones;
    private final TransactionTemplate transaccion;

    public AlertaVencimientoService(EmpresaRepository empresas, LoteStockRepository lotes,
            NotificacionService notificaciones, PlatformTransactionManager transactionManager) {
        this.empresas = empresas;
        this.lotes = lotes;
        this.notificaciones = notificaciones;
        this.transaccion = new TransactionTemplate(transactionManager);
    }

    @Scheduled(cron = "${app.lotes.cron:0 5 * * * *}")
    public void alReloj() {
        empresas.findAll().forEach(e -> {
            try {
                TenantContext.runAs(e.getId(), () -> transaccion.executeWithoutResult(t -> revisar()));
            } catch (RuntimeException ex) {
                LOGGER.warn("No se revisaron los vencimientos de la empresa {}: {}", e.getId(), ex.getMessage());
            }
        });
    }

    /** @return cuántos lotes por vencer o vencidos tiene la empresa del contexto. */
    public int revisar() {
        LocalDate hoy = LocalDate.now(ZONA);
        List<LoteStock> proximos = lotes.porVencer(hoy.plusDays(DIAS_AVISO));
        for (LoteStock l : proximos) {
            boolean vencido = l.getFechaVencimiento().isBefore(hoy);
            String articulo = l.getArticulo().getCodigo();
            String titulo = (vencido ? "Lote vencido: " : "Lote por vencer: ") + articulo + " · " + l.getLote();
            String detalle = "Quedan " + Formato.numero(l.getCantidad())
                    + (l.getArticulo().getUnidadMedida() != null ? " " + l.getArticulo().getUnidadMedida().getSimbolo() : "")
                    + " en " + l.getAlmacen().getNombre() + (vencido ? "; venció el " : "; vence el ")
                    + Formato.fecha(l.getFechaVencimiento()) + ".";
            notificaciones.notificar(TipoNotificacion.LOTE_POR_VENCER,
                    vencido ? SeveridadNotificacion.CRITICA : SeveridadNotificacion.ADVERTENCIA, titulo, detalle,
                    "INVENTARIO", "LOTE:" + l.getId() + (vencido ? ":VENCIDO" : ":POR_VENCER"),
                    "/inventario/saldos?pestana=lotes", "INVENTARIO_CONSULTAR", true);
        }
        return proximos.size();
    }
}
