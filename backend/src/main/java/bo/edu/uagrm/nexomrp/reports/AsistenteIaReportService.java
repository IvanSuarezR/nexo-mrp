package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AsistenteIaConsultaRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AsistenteIaConsultaResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.BiDashboardResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.FaltanteCriticoItem;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

@Service
@Transactional(readOnly = true)
public class AsistenteIaReportService {

    @PersistenceContext
    private EntityManager entityManager;

    private final SuscripcionEmpresaRepository suscripcionEmpresaRepository;
    private final BiReportService biReportService;
    private final ReportService reportService;
    private final ValoracionInventarioService valoracionInventario;

    public AsistenteIaReportService(
            SuscripcionEmpresaRepository suscripcionEmpresaRepository,
            BiReportService biReportService,
            ReportService reportService,
            ValoracionInventarioService valoracionInventario) {
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
        this.biReportService = biReportService;
        this.reportService = reportService;
        this.valoracionInventario = valoracionInventario;
    }

    public AsistenteIaConsultaResponse procesarConsulta(AsistenteIaConsultaRequest request) {
        Long tenantId = TenantContext.requireTenantId();

        // 1. Gating por Plan SaaS (reportes_voz_ia)
        Optional<SuscripcionEmpresa> suscripcionOpt = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(tenantId);
        boolean habilitado = suscripcionOpt
                .map(s -> s.getPlan() != null && s.getPlan().isReportesVozIa())
                .orElse(false);

        String pregunta = request.pregunta() != null ? request.pregunta().trim() : "";

        if (!habilitado) {
            return new AsistenteIaConsultaResponse(
                    false,
                    "BLOQUEADO_POR_PLAN",
                    pregunta,
                    "**Función de Plan Avanzado:** Las consultas analíticas por voz están habilitadas exclusivamente para empresas con **Plan Avanzado**. Puedes solicitar un Upgrade inmediato desde el panel de suscripción.",
                    "Esta función analítica por voz requiere una suscripción con Plan Avanzado activo.",
                    "TEXTO",
                    Map.of("planRequerido", "AVANZADO"),
                    List.of()
            );
        }

        // 2. Procesamiento de Lenguaje Natural (Intenciones)
        String textoLimpio = normalizar(pregunta);
        String intencion;
        String mensajeTexto;
        String mensajeVoz;
        String tipoVisualizacion = "TABLA";
        Map<String, Object> metadata = new HashMap<>();
        List<Map<String, Object>> datos = new ArrayList<>();

        if (contieneAlguno(textoLimpio, "quiebre", "faltante", "desabastecimiento", "stockout", "urgente", "deficit", "rotura")) {
            intencion = "QUIEBRES_STOCK";
            List<FaltanteCriticoItem> faltantes = reportService.obtenerFaltantesCriticos(null, null, null, 0, 10);
            if (faltantes.isEmpty()) {
                mensajeTexto = "**Estado Saludable:** No se detectan quiebres de inventario ni faltantes críticos en las próximas 12 semanas. Las existencias cubren los requerimientos del MPS.";
                mensajeVoz = "Tu inventario está en orden. No se detectan quiebres de stock en las próximas doce semanas.";
                tipoVisualizacion = "TEXTO";
            } else {
                FaltanteCriticoItem top = faltantes.get(0);
                mensajeTexto = String.format(
                        "**Alerta de Abastecimiento:** Se detectaron **%d artículos** con peligro inminente de quiebre. El caso más prioritario es **%s** (%s) con un faltante de **%s %s** en la semana **%d** (%s).",
                        faltantes.size(),
                        top.codigo(),
                        top.descripcion(),
                        top.cantidadFaltante().stripTrailingZeros().toPlainString(),
                        top.unidad(),
                        top.semanaPrimerQuiebre(),
                        top.fechaEstimada() != null ? top.fechaEstimada().toString() : "próxima"
                );
                mensajeVoz = String.format(
                        "Atención: se han detectado %d artículos en riesgo de quiebre. El artículo más urgente es %s con un faltante de %s unidades.",
                        faltantes.size(),
                        top.codigo(),
                        top.cantidadFaltante().stripTrailingZeros().toPlainString()
                );
                for (FaltanteCriticoItem item : faltantes) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("codigo", item.codigo());
                    row.put("descripcion", item.descripcion());
                    row.put("claseAbc", item.clasificacionAbc());
                    row.put("semanaQuiebre", item.semanaPrimerQuiebre());
                    row.put("cantidadFaltante", item.cantidadFaltante());
                    row.put("accion", item.tipoAccionRecomendada());
                    datos.add(row);
                }
            }
        } else if (contieneAlguno(textoLimpio, "valor", "cuanto vale", "costo", "dinero", "capital", "plata", "inversion", "monto")) {
            intencion = "VALOR_INVENTARIO";
            BiDashboardResponse bi = biReportService.obtenerDashboardBi();
            ValoracionInventarioService.Valoracion valoracion = valoracionInventario.valorarExistencias(tenantId);
            BigDecimal totalArt = bi.kpis().stream()
                    .filter(k -> "ARTICULOS_TOTAL".equals(k.clave()))
                    .map(ReportDtos.BiKpiItem::valor)
                    .findFirst()
                    .orElse(BigDecimal.ZERO);

            mensajeTexto = String.format(Locale.US,
                    "**Valorización de Stock:** El inventario físico disponible en planta tiene un valor estimado de **%s %,.2f**, correspondiente a **%s artículos** activos monitoreados. Se calcula con el precio del proveedor para lo comprado y el costo de materiales de la BOM para lo fabricado.",
                    valoracion.moneda(),
                    valoracion.valorTotal(),
                    totalArt
            );
            if (valoracion.articulosSinCosto() == 1) {
                mensajeTexto += " **1 artículo** con existencias no tiene costo registrado y no suma a este valor.";
            } else if (valoracion.articulosSinCosto() > 1) {
                mensajeTexto += String.format(
                        " **%d artículos** con existencias no tienen costo registrado y no suman a este valor.",
                        valoracion.articulosSinCosto()
                );
            }
            mensajeVoz = String.format(
                    "El valor estimado de tus existencias físicas es de %s %s distribuidos en almacenes.",
                    valoracion.valorTotal().setScale(0, RoundingMode.HALF_UP).toPlainString(),
                    nombreMoneda(valoracion.moneda())
            );
            tipoVisualizacion = "LISTA";
            bi.inventarioPorClaseAbc().forEach(s -> {
                Map<String, Object> row = new HashMap<>();
                row.put("concepto", s.etiqueta());
                row.put("cantidad", s.valor());
                row.put("detalle", s.detalle());
                datos.add(row);
            });
        } else if (contieneAlguno(textoLimpio, "pedido", "cliente", "demanda", "entrega", "comprometido", "ventas")) {
            intencion = "DEMANDA_PEDIDOS";
            Query qPedidos = entityManager.createNativeQuery(
                    "SELECT p.codigo_pedido, p.cliente, p.fecha_comprometida, p.estado, COALESCE(SUM(d.cantidad), 0) " +
                    "FROM pedido_cliente p " +
                    "LEFT JOIN pedido_cliente_detalle d ON d.id_pedido = p.id_pedido " +
                    "WHERE p.id_empresa = :tenantId AND p.estado NOT IN ('COMPLETADO', 'CANCELADO') " +
                    "GROUP BY p.id_pedido, p.codigo_pedido, p.cliente, p.fecha_comprometida, p.estado " +
                    "ORDER BY p.fecha_comprometida ASC");
            qPedidos.setParameter("tenantId", tenantId);
            qPedidos.setMaxResults(8);
            @SuppressWarnings("unchecked")
            List<Object[]> rawList = qPedidos.getResultList();

            if (rawList.isEmpty()) {
                mensajeTexto = "**Cartera de Pedidos:** No tienes pedidos de clientes pendientes de entrega en este momento.";
                mensajeVoz = "No tienes pedidos de clientes pendientes de entrega en este momento.";
                tipoVisualizacion = "TEXTO";
            } else {
                mensajeTexto = String.format(
                        "**Compromisos Comerciales:** Tienes **%d pedidos activos** en curso. La entrega más próxima está agendada para el cliente **%s**.",
                        rawList.size(),
                        String.valueOf(rawList.get(0)[1])
                );
                mensajeVoz = String.format(
                        "Tienes %d pedidos en curso. La entrega más próxima corresponde al cliente %s.",
                        rawList.size(),
                        String.valueOf(rawList.get(0)[1])
                );
                for (Object[] r : rawList) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("codigo", r[0]);
                    row.put("cliente", r[1]);
                    row.put("fechaComprometida", r[2]);
                    row.put("estado", r[3]);
                    row.put("cantidadTotal", r[4]);
                    datos.add(row);
                }
            }
        } else if (contieneAlguno(textoLimpio, "mps", "produccion", "fabricar", "meta", "maestro")) {
            intencion = "PLAN_MPS";
            Query qMps = entityManager.createNativeQuery(
                    "SELECT a.codigo, a.descripcion, m.semana_periodo, m.cantidad_mps_final, m.disponible_para_prometer " +
                    "FROM plan_maestro_produccion m " +
                    "JOIN articulo a ON a.id_articulo = m.id_articulo " +
                    "WHERE m.id_empresa = :tenantId AND m.cantidad_mps_final > 0 " +
                    "ORDER BY m.semana_periodo ASC");
            qMps.setParameter("tenantId", tenantId);
            qMps.setMaxResults(8);
            @SuppressWarnings("unchecked")
            List<Object[]> rawList = qMps.getResultList();

            if (rawList.isEmpty()) {
                mensajeTexto = "**Plan Maestro (MPS):** No hay lotes de fabricación programados en el horizonte activo.";
                mensajeVoz = "No hay órdenes de producción programadas en el Plan Maestro actualmente.";
                tipoVisualizacion = "TEXTO";
            } else {
                mensajeTexto = String.format(
                        "**Programa de Fabricación:** Se identificaron **%d programas semanales de producción** en el Plan Maestro de Producción (MPS).",
                        rawList.size()
                );
                mensajeVoz = String.format(
                        "El Plan Maestro tiene %d líneas de producción programadas para las próximas semanas.",
                        rawList.size()
                );
                for (Object[] r : rawList) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("producto", r[0]);
                    row.put("descripcion", r[1]);
                    row.put("semana", r[2]);
                    row.put("mpsFinal", r[3]);
                    row.put("atpDisponible", r[4]);
                    datos.add(row);
                }
            }
        } else if (contieneAlguno(textoLimpio, "clase a", "abc", "pareto", "estrategico", "prioritario")) {
            intencion = "ARTICULOS_ABC";
            Query qArt = entityManager.createNativeQuery(
                    "SELECT a.codigo, a.descripcion, a.origen, a.lead_time, COALESCE(SUM(s.cantidad_disponible), 0) " +
                    "FROM articulo a " +
                    "LEFT JOIN stock s ON s.id_articulo = a.id_articulo AND s.id_empresa = :tenantId " +
                    "WHERE a.id_empresa = :tenantId AND a.clasificacion_abc = 'A' AND a.activo = true " +
                    "GROUP BY a.id_articulo, a.codigo, a.descripcion, a.origen, a.lead_time " +
                    "ORDER BY a.codigo ASC");
            qArt.setParameter("tenantId", tenantId);
            qArt.setMaxResults(8);
            @SuppressWarnings("unchecked")
            List<Object[]> rawList = qArt.getResultList();

            mensajeTexto = String.format(
                    "**Materiales Estratégicos Clase A:** Se listan los **%d artículos de mayor valor e impacto fabril** (Principio de Pareto 80/20) registrados en tu catálogo.",
                    rawList.size()
            );
            mensajeVoz = String.format(
                    "Se encontraron %d artículos de Clase A con alta prioridad operativa.",
                    rawList.size()
            );
            for (Object[] r : rawList) {
                Map<String, Object> row = new HashMap<>();
                row.put("codigo", r[0]);
                row.put("descripcion", r[1]);
                row.put("origen", r[2]);
                row.put("leadTime", r[3]);
                row.put("stockDisponible", r[4]);
                datos.add(row);
            }
        } else {
            intencion = "RESUMEN_GENERAL";
            BiDashboardResponse bi = biReportService.obtenerDashboardBi();
            mensajeTexto = "**Asistente NexoMRP:** Hola, puedo responder consultas operativas y estratégicas sobre tu planta. Puedes preguntarme:\n" +
                    "- *'¿Cuáles son los productos con quiebre de stock en las próximas semanas?'*\n" +
                    "- *'¿Cuál es el valor total del inventario?'*\n" +
                    "- *'¿Qué pedidos de clientes están pendientes de entrega?'*\n" +
                    "- *'¿Cuáles son los artículos estratégicos de Clase A?'*\n" +
                    "- *'Muéstrame el plan de producción del MPS'*\n\n" +
                    String.format("**Resumen actual:** %s artículos activos, tasa de riesgo de quiebre en **%s%%**.",
                            bi.kpis().get(0).valor(),
                            bi.kpis().get(3).valor()
                    );
            mensajeVoz = "Hola, soy tu asistente de analítica. Puedes consultarme por voz sobre quiebres de inventario, valor de existencias o pedidos pendientes.";
            tipoVisualizacion = "TEXTO";
        }

        metadata.put("tenantId", tenantId);
        metadata.put("totalResultados", datos.size());

        return new AsistenteIaConsultaResponse(
                true,
                intencion,
                pregunta,
                mensajeTexto,
                mensajeVoz,
                tipoVisualizacion,
                metadata,
                datos
        );
    }

    /** La voz dice el nombre de la moneda: "BOB" leído letra por letra no se entiende. */
    private String nombreMoneda(String moneda) {
        return switch (moneda) {
            case "BOB" -> "bolivianos";
            case "USD" -> "dólares";
            default -> moneda;
        };
    }

    private String normalizar(String str) {
        if (str == null) return "";
        return Normalizer.normalize(str, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase();
    }

    private boolean contieneAlguno(String texto, String... palabras) {
        for (String p : palabras) {
            if (texto.contains(p)) {
                return true;
            }
        }
        return false;
    }
}
