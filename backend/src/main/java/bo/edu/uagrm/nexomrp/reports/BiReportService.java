package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.BiArticuloDemandaItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.BiDashboardResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.BiKpiItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.BiSerieDato;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.FaltanteCriticoItem;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

@Service
@Transactional(readOnly = true)
public class BiReportService {

    @PersistenceContext
    private EntityManager entityManager;

    private final ReportService reportService;
    private final bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository corridaRepository;

    public BiReportService(ReportService reportService, bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository corridaRepository) {
        this.reportService = reportService;
        this.corridaRepository = corridaRepository;
    }

    public BiDashboardResponse obtenerDashboardBi() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = TenantContext.DEFAULT_TENANT_ID;
        }

        // 1. KPI Total Artículos Monitoreados
        Query qTotalArticulos = entityManager.createNativeQuery(
                "SELECT COUNT(a.id_articulo) FROM articulo a WHERE a.id_empresa = :tenantId AND a.activo = true");
        qTotalArticulos.setParameter("tenantId", tenantId);
        long totalArticulos = ((Number) qTotalArticulos.getSingleResult()).longValue();

        // 2. KPI Stock Total Disponible
        Query qStockTotal = entityManager.createNativeQuery(
                "SELECT COALESCE(SUM(s.cantidad_disponible), 0) FROM stock s WHERE s.id_empresa = :tenantId");
        qStockTotal.setParameter("tenantId", tenantId);
        BigDecimal stockTotal = new BigDecimal(qStockTotal.getSingleResult().toString());

        // 3. KPI Demanda Pedidos del Mes Vigente
        LocalDate inicioMes = LocalDate.now().withDayOfMonth(1);
        Query qDemandaMes = entityManager.createNativeQuery(
                "SELECT COALESCE(SUM(d.cantidad), 0) " +
                "FROM pedido_cliente p " +
                "JOIN pedido_cliente_detalle d ON d.id_pedido = p.id_pedido " +
                "WHERE p.id_empresa = :tenantId AND p.fecha_emision >= :inicioMes AND p.estado != 'CANCELADO'");
        qDemandaMes.setParameter("tenantId", tenantId);
        qDemandaMes.setParameter("inicioMes", inicioMes);
        BigDecimal demandaMes = new BigDecimal(qDemandaMes.getSingleResult().toString());

        // 4. Faltantes Críticos y Tasa de Riesgo (solo si existe corrida MRP previa completada)
        List<FaltanteCriticoItem> faltantes = List.of();
        if (corridaRepository.findFirstByEmpresaIdAndEstadoOrderByFechaEjecucionDesc(tenantId, bo.edu.uagrm.nexomrp.mrp.EstadoCorrida.COMPLETADA).isPresent()) {
            faltantes = reportService.obtenerFaltantesCriticos(null, null, null, 0, 10);
        }
        long cantFaltantes = faltantes.size();
        BigDecimal tasaRiesgo = BigDecimal.ZERO;
        if (totalArticulos > 0) {
            tasaRiesgo = BigDecimal.valueOf(cantFaltantes)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(totalArticulos), 1, RoundingMode.HALF_UP);
        }

        // Estimación de Valorización Monetaria de Stock (Demanda anual ponderada)
        Query qValorEstimado = entityManager.createNativeQuery(
                "SELECT COALESCE(SUM(s.cantidad_disponible * CASE WHEN a.clasificacion_abc = 'A' THEN 150.0 WHEN a.clasificacion_abc = 'B' THEN 50.0 ELSE 15.0 END), 0) " +
                "FROM stock s JOIN articulo a ON a.id_articulo = s.id_articulo WHERE s.id_empresa = :tenantId");
        qValorEstimado.setParameter("tenantId", tenantId);
        BigDecimal valorTotal = new BigDecimal(qValorEstimado.getSingleResult().toString()).setScale(2, RoundingMode.HALF_UP);

        // Lista de KPIs Ejecutivos
        List<BiKpiItem> kpis = List.of(
                new BiKpiItem(
                        "ARTICULOS_TOTAL",
                        "Artículos Activos Monitoreados",
                        BigDecimal.valueOf(totalArticulos),
                        "SKUs",
                        "NEUTRA",
                        "NORMAL"
                ),
                new BiKpiItem(
                        "VALOR_INVENTARIO",
                        "Valor Estimado de Existencias",
                        valorTotal,
                        "USD",
                        "POSITIVA",
                        "EXCELENTE"
                ),
                new BiKpiItem(
                        "DEMANDA_MES",
                        "Demanda Total del Mes",
                        demandaMes.setScale(0, RoundingMode.HALF_UP),
                        "Uds",
                        "POSITIVA",
                        "NORMAL"
                ),
                new BiKpiItem(
                        "TASA_RIESGO_QUIEBRE",
                        "Tasa de Riesgo de Quiebre",
                        tasaRiesgo,
                        "%",
                        tasaRiesgo.compareTo(BigDecimal.valueOf(15)) > 0 ? "ATENCION" : "POSITIVA",
                        tasaRiesgo.compareTo(BigDecimal.valueOf(15)) > 0 ? "ALERTA" : "EXCELENTE"
                )
        );

        // 5. Serie Distribución de Stock por Clase ABC
        Query qAbc = entityManager.createNativeQuery(
                "SELECT a.clasificacion_abc, COALESCE(SUM(s.cantidad_disponible), 0), COUNT(DISTINCT a.id_articulo) " +
                "FROM articulo a LEFT JOIN stock s ON s.id_articulo = a.id_articulo AND s.id_empresa = :tenantId " +
                "WHERE a.id_empresa = :tenantId AND a.activo = true " +
                "GROUP BY a.clasificacion_abc ORDER BY a.clasificacion_abc ASC");
        qAbc.setParameter("tenantId", tenantId);
        @SuppressWarnings("unchecked")
        List<Object[]> rawAbc = qAbc.getResultList();
        List<BiSerieDato> inventarioPorClaseAbc = new ArrayList<>();
        for (Object[] r : rawAbc) {
            String abc = String.valueOf(r[0]);
            BigDecimal cant = new BigDecimal(r[1].toString());
            long count = ((Number) r[2]).longValue();
            String color = switch (abc) {
                case "A" -> "#EF4444"; // Rojo (Alto valor / vitales)
                case "B" -> "#F59E0B"; // Amarillo/Ámbar (Medio)
                default -> "#3B82F6";  // Azul (Clase C / rutina)
            };
            inventarioPorClaseAbc.add(new BiSerieDato("Clase " + abc, cant, color, count + " artículos registrados"));
        }

        // 6. Serie Stock por Almacén
        Query qAlmacenes = entityManager.createNativeQuery(
                "SELECT alm.nombre, COALESCE(SUM(s.cantidad_disponible), 0), CAST(alm.id_almacen AS VARCHAR(20)) " +
                "FROM almacen alm " +
                "LEFT JOIN stock s ON s.id_almacen = alm.id_almacen AND s.id_empresa = :tenantId " +
                "WHERE alm.id_empresa = :tenantId AND alm.activo = true " +
                "GROUP BY alm.id_almacen, alm.nombre ORDER BY 2 DESC");
        qAlmacenes.setParameter("tenantId", tenantId);
        @SuppressWarnings("unchecked")
        List<Object[]> rawAlmacenes = qAlmacenes.getResultList();
        List<BiSerieDato> stockPorAlmacen = new ArrayList<>();
        String[] palette = {"#6366F1", "#10B981", "#F59E0B", "#EC4899", "#8B5CF6"};
        int colorIdx = 0;
        for (Object[] r : rawAlmacenes) {
            String nom = String.valueOf(r[0]);
            BigDecimal cant = new BigDecimal(r[1].toString());
            String idAlm = String.valueOf(r[2]);
            String col = palette[colorIdx % palette.length];
            colorIdx++;
            stockPorAlmacen.add(new BiSerieDato(nom, cant, col, "Almacén ID: " + idAlm));
        }

        // 7. Serie Demanda vs MPS por Período
        Query qMps = entityManager.createNativeQuery(
                "SELECT m.semana_periodo, COALESCE(SUM(m.cantidad_pedidos_firmes), 0), COALESCE(SUM(m.cantidad_mps_final), 0) " +
                "FROM plan_maestro_produccion m " +
                "WHERE m.id_empresa = :tenantId AND m.anio = :anio " +
                "GROUP BY m.semana_periodo ORDER BY m.semana_periodo ASC");
        qMps.setParameter("tenantId", tenantId);
        qMps.setParameter("anio", LocalDate.now().getYear());
        @SuppressWarnings("unchecked")
        List<Object[]> rawMps = qMps.getResultList();
        List<BiSerieDato> demandaVsMps = new ArrayList<>();
        for (Object[] r : rawMps) {
            int semana = ((Number) r[0]).intValue();
            BigDecimal pedidos = new BigDecimal(r[1].toString());
            BigDecimal mps = new BigDecimal(r[2].toString());
            demandaVsMps.add(new BiSerieDato("Sem " + semana, mps, "#2563EB", "Pedidos: " + pedidos + " | MPS: " + mps));
        }

        // 8. Top 5 Artículos con Mayor Demanda
        Query qTopDemanda = entityManager.createNativeQuery(
                "SELECT a.id_articulo, a.codigo, a.descripcion, a.clasificacion_abc, COALESCE(SUM(d.cantidad), 0) " +
                "FROM articulo a " +
                "JOIN pedido_cliente_detalle d ON d.id_articulo = a.id_articulo " +
                "JOIN pedido_cliente p ON p.id_pedido = d.id_pedido " +
                "WHERE a.id_empresa = :tenantId AND p.id_empresa = :tenantId AND p.estado != 'CANCELADO' " +
                "GROUP BY a.id_articulo, a.codigo, a.descripcion, a.clasificacion_abc " +
                "ORDER BY 5 DESC");
        qTopDemanda.setParameter("tenantId", tenantId);
        qTopDemanda.setMaxResults(5);
        @SuppressWarnings("unchecked")
        List<Object[]> rawTop = qTopDemanda.getResultList();
        List<BiArticuloDemandaItem> topArticulosDemanda = new ArrayList<>();
        for (Object[] r : rawTop) {
            Long artId = ((Number) r[0]).longValue();
            String cod = String.valueOf(r[1]);
            String desc = String.valueOf(r[2]);
            String abc = String.valueOf(r[3]);
            BigDecimal cant = new BigDecimal(r[4].toString());
            BigDecimal mult = switch (abc) {
                case "A" -> BigDecimal.valueOf(150);
                case "B" -> BigDecimal.valueOf(50);
                default -> BigDecimal.valueOf(15);
            };
            BigDecimal valEst = cant.multiply(mult);
            topArticulosDemanda.add(new BiArticuloDemandaItem(artId, cod, desc, abc, cant, valEst));
        }

        // Top faltantes (máximo 5)
        List<FaltanteCriticoItem> topFaltantes = faltantes.stream().limit(5).toList();

        return new BiDashboardResponse(
                kpis,
                inventarioPorClaseAbc,
                stockPorAlmacen,
                demandaVsMps,
                topFaltantes,
                topArticulosDemanda
        );
    }
}
