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
    private final QbeReportService qbe;

    public AsistenteIaReportService(
            SuscripcionEmpresaRepository suscripcionEmpresaRepository,
            BiReportService biReportService,
            ReportService reportService,
            ValoracionInventarioService valoracionInventario,
            QbeReportService qbe) {
        this.qbe = qbe;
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

        // 2. Lenguaje natural: primero el modelo, si hay; responde con una consulta o con un indicador.
        String textoLimpio = normalizar(pregunta);
        Optional<QbeTraductorIa.Interpretacion> interpretacion = qbe.interpretarParaAsistente(pregunta);
        if (interpretacion.isPresent() && interpretacion.get().consulta() != null) {
            return responderConConsulta(pregunta, interpretacion.get().consulta(), interpretacion.get().titulo());
        }
        String indicador = interpretacion.map(QbeTraductorIa.Interpretacion::indicador).orElse(null);
        boolean noEntendida = QbeTraductorIa.NO_ENTENDIDO.equals(indicador);

        // 3. Sin modelo: palabras clave de los indicadores y, si no, el intérprete local de consultas.
        String ruta = noEntendida ? "RESUMEN" : indicador != null ? indicador : indicadorPorPalabras(textoLimpio);
        if (ruta == null) {
            ReportDtos.QbeInterpretacionResponse local = qbe.interpretarSinModelo(pregunta);
            if (local.entendido()) {
                return responderConConsulta(pregunta, local.consulta(), "");
            }
            ruta = "RESUMEN";
        }

        String intencion;
        String mensajeTexto;
        String mensajeVoz;
        String tipoVisualizacion = "TABLA";
        Map<String, Object> metadata = new HashMap<>();
        List<Map<String, Object>> datos = new ArrayList<>();

        if ("QUIEBRES_STOCK".equals(ruta)) {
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
                        numero(top.cantidadFaltante()),
                        top.unidad(),
                        top.semanaPrimerQuiebre(),
                        top.fechaEstimada() != null
                                ? top.fechaEstimada().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                                : "próxima"
                );
                mensajeVoz = String.format(
                        "Atención: se han detectado %d artículos en riesgo de quiebre. El artículo más urgente es %s con un faltante de %s unidades.",
                        faltantes.size(),
                        top.codigo(),
                        numero(top.cantidadFaltante())
                );
                for (FaltanteCriticoItem item : faltantes) {
                    Map<String, Object> row = new java.util.LinkedHashMap<>();
                    row.put("codigo", item.codigo());
                    row.put("descripcion", item.descripcion());
                    row.put("claseAbc", item.clasificacionAbc());
                    row.put("semanaQuiebre", item.semanaPrimerQuiebre());
                    row.put("cantidadFaltante", item.cantidadFaltante());
                    row.put("accion", item.tipoAccionRecomendada());
                    datos.add(row);
                }
            }
        } else if ("VALOR_INVENTARIO".equals(ruta)) {
            intencion = "VALOR_INVENTARIO";
            BiDashboardResponse bi = biReportService.obtenerDashboardBi();
            ValoracionInventarioService.Valoracion valoracion = valoracionInventario.valorarExistencias(tenantId);
            BigDecimal totalArt = bi.kpis().stream()
                    .filter(k -> "ARTICULOS_TOTAL".equals(k.clave()))
                    .map(ReportDtos.BiKpiItem::valor)
                    .findFirst()
                    .orElse(BigDecimal.ZERO);

            mensajeTexto = String.format(
                    "**Valor del inventario:** tus existencias valen unos **%s %s**, en **%s artículos** activos. Se calcula con el precio del proveedor para lo comprado y el costo de materiales de la BOM para lo fabricado.",
                    valoracion.moneda(),
                    numero(valoracion.valorTotal()),
                    numero(totalArt)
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
                Map<String, Object> row = new java.util.LinkedHashMap<>();
                row.put("concepto", s.etiqueta());
                row.put("cantidad", s.valor());
                row.put("detalle", s.detalle());
                datos.add(row);
            });
        } else {
            intencion = "RESUMEN_GENERAL";
            BiDashboardResponse bi = biReportService.obtenerDashboardBi();
            mensajeTexto = (noEntendida
                    ? "**No entendí esa pregunta:** solo respondo sobre los datos de tu fábrica. Por ejemplo:\n"
                    : "**Asistente NexoMRP:** Hola, pregúntame como le preguntarías a tu equipo. Por ejemplo:\n") +
                    "- *'¿Qué me falta comprar esta semana?'*\n" +
                    "- *'¿Cuánto hay de barniz?'*\n" +
                    "- *'¿Qué pedidos están atrasados?'*\n" +
                    "- *'¿Quién me vende pino?'*\n" +
                    "- *'¿Cuánto vale el inventario?'*\n\n" +
                    String.format("**Resumen actual:** %s artículos activos, tasa de riesgo de quiebre en **%s%%**.",
                            numero(bi.kpis().get(0).valor()),
                            numero(bi.kpis().get(3).valor())
                    );
            mensajeVoz = "Hola, soy tu asistente. Pregúntame qué falta comprar, cuánto hay de un material, qué pedidos están atrasados o cuánto vale el inventario.";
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

    /** Sin modelo: las preguntas de cálculo general que se reconocen por sus palabras. */
    private String indicadorPorPalabras(String texto) {
        if (contieneAlguno(texto, "quiebre", "faltante", "desabastecimiento", "stockout", "urgente", "deficit", "rotura",
                "va a faltar", "van a faltar")) {
            return "QUIEBRES_STOCK";
        }
        boolean inventario = contieneAlguno(texto, "inventario", "existencia", "stock", "almacen", "tengo");
        if (contieneAlguno(texto, "cuanto vale", "valor del inventario", "valor total", "valorizacion")
                || (inventario && contieneAlguno(texto, "capital", "dinero", "plata", "inversion"))) {
            return "VALOR_INVENTARIO";
        }
        return null;
    }

    /** Cómo se nombra lo que devuelve cada consulta (uno, varios), y qué cantidad se suma al responder. */
    private static final Map<String, String[]> SUSTANTIVOS = Map.ofEntries(
            Map.entry("ARTICULOS", new String[] {"artículo", "artículos"}),
            Map.entry("INVENTARIO_STOCK", new String[] {"saldo de inventario", "saldos de inventario"}),
            Map.entry("PEDIDOS_CLIENTE", new String[] {"pedido", "pedidos"}),
            Map.entry("LINEAS_PEDIDO", new String[] {"línea de pedido", "líneas de pedido"}),
            Map.entry("PLAN_MPS", new String[] {"línea del plan maestro", "líneas del plan maestro"}),
            Map.entry("ORDENES_MRP", new String[] {"orden sugerida", "órdenes sugeridas"}),
            Map.entry("EXCEPCIONES_MRP", new String[] {"alerta", "alertas"}),
            Map.entry("MOVIMIENTOS_INVENTARIO", new String[] {"movimiento", "movimientos"}),
            Map.entry("PROVEEDORES", new String[] {"registro de proveedores", "registros de proveedores"}),
            Map.entry("ORDENES_COMPRA", new String[] {"orden de compra", "órdenes de compra"}),
            Map.entry("LINEAS_COMPRA", new String[] {"artículo comprado", "artículos comprados"}),
            Map.entry("ORDENES_PRODUCCION", new String[] {"orden de producción", "órdenes de producción"}),
            Map.entry("LOTES", new String[] {"lote", "lotes"}),
            Map.entry("LISTA_MATERIALES", new String[] {"componente", "componentes"}));
    private static final Map<String, String> CANTIDADES = QbeReportService.METRICAS;
    private static final int FILAS_EN_RESPUESTA = 25;

    /** Responde una consulta en palabras: cuántos hay, cuánto suman y las primeras filas. */
    private AsistenteIaConsultaResponse responderConConsulta(String pregunta, ReportDtos.QbeConsultaRequest consulta,
            String titulo) {
        int pedidas = consulta.tamano() != null ? consulta.tamano() : FILAS_EN_RESPUESTA;
        // Se traen todas (hasta el tope de la consulta) para sumar sobre el total, no sobre lo que se muestra.
        ReportDtos.QbeResultadoResponse resultado = qbe.ejecutarConsulta(new ReportDtos.QbeConsultaRequest(
                consulta.entidad(), consulta.filtros(), consulta.columnas(), consulta.ordenCampo(),
                consulta.ordenDireccion(), 0, 5000));
        long total = resultado.totalRegistros();
        String[] nombres = SUSTANTIVOS.getOrDefault(resultado.entidad(), new String[] {"registro", "registros"});
        String sustantivo = total == 1 ? nombres[0] : nombres[1];
        String nombre = titulo == null || titulo.isBlank() ? "Resultado" : titulo;
        String criterios = qbe.criteriosLegibles(consulta);
        String sinCriterios = "Sin criterios";

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("totalResultados", total);
        metadata.put("consulta", consulta);

        if (total == 0) {
            String texto = "**" + nombre + ":** no encontré " + nombres[1]
                    + (sinCriterios.equals(criterios) ? "." : " con esos criterios (" + criterios + ").");
            return new AsistenteIaConsultaResponse(true, "CONSULTA", pregunta, texto,
                    "No encontré " + nombres[1] + " con esos criterios.", "TEXTO", metadata, List.of());
        }
        if (consulta.agrupacion() != null) {
            return responderAgrupado(pregunta, consulta, resultado, nombre, nombres, criterios, metadata);
        }

        String suma = "";
        String campoSuma = CANTIDADES.get(resultado.entidad());
        if (campoSuma != null) {
            BigDecimal acumulado = resultado.filas().stream()
                    .map(f -> f.get(campoSuma))
                    .filter(Number.class::isInstance)
                    .map(v -> new BigDecimal(v.toString()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            suma = total > 1 ? ", que suman **" + numero(acumulado) + "**" : ", con **" + numero(acumulado) + "**";
        }
        int mostradas = Math.min(pedidas, FILAS_EN_RESPUESTA);
        boolean parcial = total > mostradas;
        String aviso = !parcial ? ""
                : pedidas < FILAS_EN_RESPUESTA
                        ? (mostradas == 1 ? " Aquí tienes el primero." : " Aquí tienes los primeros " + mostradas + ".")
                : " Te muestro los primeros " + mostradas + "; ábrelo en Consultas para ver y exportar todos.";
        String mensaje = "**" + nombre + ":** encontré **" + numero(BigDecimal.valueOf(total)) + " " + sustantivo + "**" + suma + "."
                + aviso + (sinCriterios.equals(criterios) ? "" : "\nCriterios: " + criterios + ".");
        String voz = "Encontré " + numero(BigDecimal.valueOf(total)) + " " + sustantivo + suma.replace("*", "") + ".";
        return new AsistenteIaConsultaResponse(true, "CONSULTA", pregunta, mensaje, voz, "TABLA", metadata,
                qbe.filasLegibles(resultado, mostradas));
    }

    /** "Stock por almacén": cada grupo con su total, de mayor a menor, en palabras y en una tabla corta. */
    private AsistenteIaConsultaResponse responderAgrupado(String pregunta, ReportDtos.QbeConsultaRequest consulta,
            ReportDtos.QbeResultadoResponse resultado, String nombre, String[] nombres, String criterios,
            Map<String, Object> metadata) {
        ReportDtos.QbeAgrupacion agrupacion = consulta.agrupacion();
        List<QbeReportService.Grupo> grupos = qbe.agrupar(resultado, agrupacion);
        String porCampo = qbe.etiquetaDe(resultado.entidad(), agrupacion.campo());
        String columnaValor = switch (agrupacion.tipo()) {
            case "SUMA" -> "Total de " + QbeReportService.nombreNatural(qbe.etiquetaDe(resultado.entidad(), agrupacion.metrica()));
            case "PROMEDIO" -> "Promedio de " + QbeReportService.nombreNatural(qbe.etiquetaDe(resultado.entidad(), agrupacion.metrica()));
            default -> null;
        };
        long total = resultado.totalRegistros();
        String primeros = grupos.stream().limit(3)
                .map(g -> "**" + g.etiqueta() + "** (" + numero(g.valor()) + ")")
                .collect(java.util.stream.Collectors.joining(", "));
        String mensaje = "**" + nombre + ":** " + numero(BigDecimal.valueOf(total)) + " " + (total == 1 ? nombres[0] : nombres[1])
                + " en **" + grupos.size() + (grupos.size() == 1 ? " grupo" : " grupos") + "** por " + QbeReportService.nombreNatural(porCampo)
                + (columnaValor != null ? " (" + columnaValor.toLowerCase() + ")" : "") + ". "
                + (grupos.size() == 1 ? "Es " : "Los mayores: ") + primeros + "."
                + (sinCriterios(criterios) ? "" : "\nCriterios: " + criterios + ".");
        QbeReportService.Grupo mayor = grupos.get(0);
        String voz = "Encontré " + grupos.size() + (grupos.size() == 1 ? " grupo" : " grupos") + " por "
                + QbeReportService.nombreNatural(porCampo) + ". El mayor es " + mayor.etiqueta() + " con " + numero(mayor.valor()) + ".";
        List<Map<String, Object>> filas = new ArrayList<>();
        for (QbeReportService.Grupo g : grupos.subList(0, Math.min(FILAS_EN_RESPUESTA, grupos.size()))) {
            Map<String, Object> fila = new java.util.LinkedHashMap<>();
            fila.put(porCampo, g.etiqueta());
            fila.put("Registros", g.registros());
            if (columnaValor != null) {
                fila.put(columnaValor, numero(g.valor()));
            }
            filas.add(fila);
        }
        metadata.put("grupos", grupos.size());
        return new AsistenteIaConsultaResponse(true, "CONSULTA", pregunta, mensaje, voz, "TABLA", metadata, filas);
    }

    private static boolean sinCriterios(String criterios) {
        return "Sin criterios".equals(criterios);
    }

    /** 432010.27 → 432.010,27: como se lee en Bolivia, también en voz alta. */
    private static String numero(BigDecimal valor) {
        java.text.NumberFormat formato = java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag("es-BO"));
        formato.setMaximumFractionDigits(2);
        return formato.format(valor == null ? BigDecimal.ZERO : valor);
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
