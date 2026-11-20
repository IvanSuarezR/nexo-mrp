package bo.edu.uagrm.nexomrp.reports;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacion;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpCorrida;
import bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpMatrizPeriodo;
import bo.edu.uagrm.nexomrp.mrp.MrpMatrizPeriodoRepository;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.ArticuloInventarioItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.FaltanteCriticoItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.InventarioProyectadoReportResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.PeriodoInventarioItem;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private final MrpCorridaRepository corridaRepository;
    private final MrpMatrizPeriodoRepository matrizRepository;
    private final ParametroPlanificacionRepository parametroPlanificacionRepository;
    private final StockRepository stockRepository;

    public ReportService(
            MrpCorridaRepository corridaRepository,
            MrpMatrizPeriodoRepository matrizRepository,
            ParametroPlanificacionRepository parametroPlanificacionRepository,
            StockRepository stockRepository) {
        this.corridaRepository = corridaRepository;
        this.matrizRepository = matrizRepository;
        this.parametroPlanificacionRepository = parametroPlanificacionRepository;
        this.stockRepository = stockRepository;
    }

    private Long resolveTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
            throw new IllegalStateException("No se pueden generar reportes sin un contexto de tenant activo");
        }
        return TenantContext.requireTenantId();
    }

    public MrpCorrida resolveCorrida(Long corridaId) {
        Long empresaId = resolveTenantId();
        if (corridaId != null) {
            return corridaRepository.findByIdAndEmpresaId(corridaId, empresaId)
                    .orElseThrow(() -> new NotFoundException("Corrida MRP no encontrada: " + corridaId));
        }

        return corridaRepository.corridaVigente(empresaId)
                .orElseThrow(() -> new NotFoundException("No se encontró ninguna corrida MRP completada para la empresa"));
    }

    public InventarioProyectadoReportResponse obtenerInventarioProyectado(
            Long corridaId, String clasificacionAbc, String origen, Integer page, Integer size) {

        MrpCorrida corrida = resolveCorrida(corridaId);
        List<ArticuloInventarioItem> allItems = generarItemsInventarioProyectado(corrida, clasificacionAbc, origen);

        int totalArticulos = allItems.size();
        Integer paginaActual = null;
        Integer totalPaginas = null;
        List<ArticuloInventarioItem> paginatedItems = allItems;

        if (page != null && size != null && size > 0) {
            paginaActual = Math.max(0, page);
            totalPaginas = (int) Math.ceil((double) totalArticulos / size);
            int fromIndex = Math.min(paginaActual * size, totalArticulos);
            int toIndex = Math.min(fromIndex + size, totalArticulos);
            paginatedItems = allItems.subList(fromIndex, toIndex);
        }

        return new InventarioProyectadoReportResponse(
                corrida.getId(),
                corrida.getCodigo(),
                corrida.getFechaEjecucion(),
                totalArticulos,
                paginaActual,
                totalPaginas,
                paginatedItems
        );
    }

    public List<FaltanteCriticoItem> obtenerFaltantesCriticos(
            Long corridaId, String clasificacionAbc, String origen, Integer page, Integer size) {

        MrpCorrida corrida = resolveCorrida(corridaId);
        List<MrpMatrizPeriodo> matriz = matrizRepository.findByCorridaIdWithArticulo(corrida.getId(), corrida.getEmpresaId());
        List<ArticuloInventarioItem> itemsInventario = generarItemsInventarioProyectado(corrida, matriz, clasificacionAbc, origen);

        // El inventario proyectado ya incluye las órdenes planificadas, que lo llevan justo al stock de
        // seguridad; lo que faltaría sin ellas es la necesidad neta de la semana.
        Map<String, BigDecimal> necesidadNeta = new HashMap<>();
        for (MrpMatrizPeriodo m : matriz) {
            if (m.getNecesidadesNetas() != null) {
                necesidadNeta.put(claveSemana(m.getArticulo().getId(), m.getAnio(), m.getPeriodoSemana()),
                        m.getNecesidadesNetas());
            }
        }

        List<FaltanteCriticoItem> faltantes = new ArrayList<>();

        for (ArticuloInventarioItem item : itemsInventario) {
            // Buscar el primer periodo en alerta QUIEBRE o SEGURIDAD en el que realmente falte algo
            for (PeriodoInventarioItem p : item.periodos()) {
                if ("QUIEBRE".equals(p.alerta()) || "SEGURIDAD".equals(p.alerta())) {
                    BigDecimal deficit = item.stockSeguridad().subtract(p.inventarioProyectado()).max(BigDecimal.ZERO);
                    BigDecimal cantidadFaltante = deficit.max(necesidadNeta.getOrDefault(
                            claveSemana(item.articuloId(), p.anio(), p.semana()), BigDecimal.ZERO));
                    if ("QUIEBRE".equals(p.alerta()) && p.inventarioProyectado().compareTo(BigDecimal.ZERO) < 0) {
                        cantidadFaltante = cantidadFaltante.max(p.inventarioProyectado().abs().add(item.stockSeguridad()));
                    }
                    if (cantidadFaltante.signum() <= 0) {
                        continue; // en el stock de seguridad sin necesidad neta: no falta nada
                    }

                    // Determinar acción recomendada según origen del artículo
                    String accion = "FABRICADO".equals(item.origen()) ? "PRODUCCION" : "COMPRA";

                    faltantes.add(new FaltanteCriticoItem(
                            item.articuloId(),
                            item.codigo(),
                            item.descripcion(),
                            item.unidad(),
                            item.clasificacionAbc(),
                            item.stockActual(),
                            item.stockSeguridad(),
                            p.semana(),
                            p.fechaInicio(),
                            cantidadFaltante,
                            accion
                    ));
                    break; // Solo el primer quiebre de este artículo
                }
            }
        }

        // Ordenar por fecha del primer quiebre ASC (la semana sola no basta si el horizonte cruza
        // el fin de año), luego por cantidad faltante DESC
        faltantes.sort(Comparator.comparing(FaltanteCriticoItem::fechaEstimada)
                .thenComparing(FaltanteCriticoItem::cantidadFaltante, Comparator.reverseOrder()));

        if (page != null && size != null && size > 0) {
            int fromIndex = Math.min(Math.max(0, page) * size, faltantes.size());
            int toIndex = Math.min(fromIndex + size, faltantes.size());
            return faltantes.subList(fromIndex, toIndex);
        }

        return faltantes;
    }

    private static String claveSemana(Long articuloId, int anio, int semana) {
        return articuloId + "-" + anio + "-" + semana;
    }

    private List<ArticuloInventarioItem> generarItemsInventarioProyectado(
            MrpCorrida corrida, String clasificacionAbc, String origen) {
        return generarItemsInventarioProyectado(corrida,
                matrizRepository.findByCorridaIdWithArticulo(corrida.getId(), corrida.getEmpresaId()),
                clasificacionAbc, origen);
    }

    private List<ArticuloInventarioItem> generarItemsInventarioProyectado(
            MrpCorrida corrida, List<MrpMatrizPeriodo> matriz, String clasificacionAbc, String origen) {

        Long empresaId = corrida.getEmpresaId();

        // 1. Cargar mapa de stock físico actual por artículo filtrado por empresa
        List<Stock> allStocks = stockRepository.findAllByEmpresaIdWithArticuloAndAlmacen(empresaId);
        Map<Long, BigDecimal> stockMap = new HashMap<>();
        for (Stock s : allStocks) {
            if (s.getArticulo() != null) {
                stockMap.merge(s.getArticulo().getId(), s.getCantidadDisponible(), BigDecimal::add);
            }
        }

        // 2. Cargar parámetros de planificación por artículo filtrados por empresa
        List<ParametroPlanificacion> allParams = parametroPlanificacionRepository.findAllByEmpresaIdWithArticulo(empresaId);
        Map<Long, BigDecimal> ssMap = new HashMap<>();
        for (ParametroPlanificacion p : allParams) {
            if (p.getArticulo() != null) {
                ssMap.put(p.getArticulo().getId(), p.getStockSeguridad() != null ? p.getStockSeguridad() : BigDecimal.ZERO);
            }
        }

        // 3. Agrupar registros de la matriz por artículo
        Map<Articulo, List<MrpMatrizPeriodo>> agrupadoPorArticulo = matriz.stream()
                .collect(Collectors.groupingBy(MrpMatrizPeriodo::getArticulo, LinkedHashMap::new, Collectors.toList()));

        List<ArticuloInventarioItem> resultado = new ArrayList<>();
        WeekFields wf = WeekFields.ISO;

        for (Map.Entry<Articulo, List<MrpMatrizPeriodo>> entry : agrupadoPorArticulo.entrySet()) {
            Articulo a = entry.getKey();

            // Filtrado opcional
            if (clasificacionAbc != null && !clasificacionAbc.isBlank()) {
                if (a.getClasificacionAbc() == null || !a.getClasificacionAbc().name().equalsIgnoreCase(clasificacionAbc.trim())) {
                    continue;
                }
            }
            if (origen != null && !origen.isBlank()) {
                if (a.getOrigen() == null || !a.getOrigen().name().equalsIgnoreCase(origen.trim())) {
                    continue;
                }
            }

            BigDecimal stockActual = stockMap.getOrDefault(a.getId(), BigDecimal.ZERO);
            BigDecimal ss = ssMap.getOrDefault(a.getId(), BigDecimal.ZERO);

            List<MrpMatrizPeriodo> periodosArticulo = entry.getValue();
            periodosArticulo.sort(Comparator.comparing(MrpMatrizPeriodo::getAnio)
                    .thenComparing(MrpMatrizPeriodo::getPeriodoSemana));

            List<PeriodoInventarioItem> periodosItems = new ArrayList<>();

            for (MrpMatrizPeriodo m : periodosArticulo) {
                BigDecimal ip = m.getInventarioProyectado() != null ? m.getInventarioProyectado() : BigDecimal.ZERO;
                String alerta;
                if (ip.compareTo(BigDecimal.ZERO) < 0) {
                    alerta = "QUIEBRE";
                } else if (ip.compareTo(ss) <= 0) {
                    alerta = "SEGURIDAD";
                } else {
                    alerta = "NORMAL";
                }

                LocalDate lunesSemana = LocalDate.of(m.getAnio(), 1, 4)
                        .with(wf.weekOfWeekBasedYear(), m.getPeriodoSemana())
                        .with(wf.dayOfWeek(), 1);

                periodosItems.add(new PeriodoInventarioItem(
                        m.getPeriodoSemana(),
                        m.getAnio(),
                        lunesSemana,
                        ip,
                        alerta
                ));
            }

            resultado.add(new ArticuloInventarioItem(
                    a.getId(),
                    a.getCodigo(),
                    a.getDescripcion(),
                    a.getUnidadMedida() != null ? a.getUnidadMedida().getSimbolo() : "U",
                    a.getClasificacionAbc() != null ? a.getClasificacionAbc().name() : "-",
                    a.getOrigen() != null ? a.getOrigen().name() : null,
                    stockActual,
                    ss,
                    periodosItems
            ));
        }

        return resultado;
    }

    // =========================================================================
    // EXPORTACIÓN A EXCEL (.XLSX)
    // =========================================================================

    public byte[] exportarInventarioProyectadoExcel(Long corridaId, String clasificacionAbc, String origen) {
        MrpCorrida corrida = resolveCorrida(corridaId);
        List<ArticuloInventarioItem> items = generarItemsInventarioProyectado(corrida, clasificacionAbc, origen);

        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Inventario Proyectado");

            // Estilos
            XSSFCellStyle headerStyle = workbook.createCellStyle();
            XSSFFont headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(new XSSFColor(new Color(30, 58, 138), null)); // Azul corporativo
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            XSSFCellStyle titleStyle = workbook.createCellStyle();
            XSSFFont titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleStyle.setFont(titleFont);

            XSSFCellStyle normalNumStyle = workbook.createCellStyle();
            normalNumStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            normalNumStyle.setAlignment(HorizontalAlignment.RIGHT);

            // Estilos para semáforo de inventario
            XSSFCellStyle cellNormal = workbook.createCellStyle();
            cellNormal.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            cellNormal.setFillForegroundColor(new XSSFColor(new Color(220, 252, 231), null)); // Verde suave
            cellNormal.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            cellNormal.setAlignment(HorizontalAlignment.RIGHT);

            XSSFCellStyle cellSeguridad = workbook.createCellStyle();
            cellSeguridad.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            cellSeguridad.setFillForegroundColor(new XSSFColor(new Color(254, 249, 195), null)); // Amarillo suave
            cellSeguridad.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            cellSeguridad.setAlignment(HorizontalAlignment.RIGHT);

            XSSFCellStyle cellQuiebre = workbook.createCellStyle();
            cellQuiebre.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            cellQuiebre.setFillForegroundColor(new XSSFColor(new Color(254, 226, 226), null)); // Rojo suave
            cellQuiebre.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            cellQuiebre.setAlignment(HorizontalAlignment.RIGHT);

            // Fila 0: Título
            Row titleRow = sheet.createRow(0);
            titleRow.createCell(0).setCellValue("NexoMRP - Reporte de Inventario Proyectado Semanal");
            titleRow.getCell(0).setCellStyle(titleStyle);

            // Fila 1: Metadatos
            Row metaRow = sheet.createRow(1);
            metaRow.createCell(0).setCellValue("Corrida: " + corrida.getCodigo() + " | Fecha: " + TextoLegible.dato(corrida.getFechaEjecucion()));

            // Determinar columnas de semanas
            List<Integer> semanas = items.isEmpty() ? Collections.emptyList() :
                    items.get(0).periodos().stream().map(PeriodoInventarioItem::semana).toList();

            // Fila 3: Encabezados de tabla
            Row headerRow = sheet.createRow(3);
            String[] baseCols = {"Código", "Descripción", "Unidad", "ABC", "Stock Actual", "Stock Seg."};
            int colIdx = 0;
            for (String col : baseCols) {
                var cell = headerRow.createCell(colIdx++);
                cell.setCellValue(col);
                cell.setCellStyle(headerStyle);
            }
            for (Integer sem : semanas) {
                var cell = headerRow.createCell(colIdx++);
                cell.setCellValue("Sem " + sem);
                cell.setCellStyle(headerStyle);
            }

            // Datos
            int rowIdx = 4;
            for (ArticuloInventarioItem item : items) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(item.codigo());
                row.createCell(1).setCellValue(item.descripcion());
                row.createCell(2).setCellValue(item.unidad());
                row.createCell(3).setCellValue(item.clasificacionAbc());

                var cStock = row.createCell(4);
                cStock.setCellValue(item.stockActual().doubleValue());
                cStock.setCellStyle(normalNumStyle);

                var cSs = row.createCell(5);
                cSs.setCellValue(item.stockSeguridad().doubleValue());
                cSs.setCellStyle(normalNumStyle);

                int cIdx = 6;
                for (PeriodoInventarioItem p : item.periodos()) {
                    var cell = row.createCell(cIdx++);
                    cell.setCellValue(p.inventarioProyectado().doubleValue());
                    if ("QUIEBRE".equals(p.alerta())) {
                        cell.setCellStyle(cellQuiebre);
                    } else if ("SEGURIDAD".equals(p.alerta())) {
                        cell.setCellStyle(cellSeguridad);
                    } else {
                        cell.setCellStyle(cellNormal);
                    }
                }
            }

            // Auto-ajustar columnas
            for (int i = 0; i < colIdx; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error al generar reporte Excel de inventario proyectado", e);
        }
    }

    public byte[] exportarFaltantesCriticosExcel(Long corridaId, String clasificacionAbc, String origen) {
        MrpCorrida corrida = resolveCorrida(corridaId);
        List<FaltanteCriticoItem> faltantes = obtenerFaltantesCriticos(corrida.getId(), clasificacionAbc, origen, null, null);

        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Faltantes Críticos");

            XSSFCellStyle headerStyle = workbook.createCellStyle();
            XSSFFont headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(new XSSFColor(new Color(185, 28, 28), null)); // Rojo alerta
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);

            XSSFCellStyle numStyle = workbook.createCellStyle();
            numStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            numStyle.setAlignment(HorizontalAlignment.RIGHT);

            Row titleRow = sheet.createRow(0);
            titleRow.createCell(0).setCellValue("NexoMRP - Tablero de Faltantes Críticos y Quiebres de Stock");

            Row metaRow = sheet.createRow(1);
            metaRow.createCell(0).setCellValue("Corrida: " + corrida.getCodigo() + " | Total Faltantes: " + faltantes.size());

            Row headerRow = sheet.createRow(3);
            String[] cols = {"Código", "Descripción", "Unidad", "ABC", "Stock Actual", "Stock Seg.", "Sem. Quiebre", "Fecha Est.", "Cant. Faltante", "Acción Recomendada"};
            for (int i = 0; i < cols.length; i++) {
                var cell = headerRow.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 4;
            for (FaltanteCriticoItem f : faltantes) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(f.codigo());
                row.createCell(1).setCellValue(f.descripcion());
                row.createCell(2).setCellValue(f.unidad());
                row.createCell(3).setCellValue(f.clasificacionAbc());

                var c4 = row.createCell(4);
                c4.setCellValue(f.stockActual().doubleValue());
                c4.setCellStyle(numStyle);

                var c5 = row.createCell(5);
                c5.setCellValue(f.stockSeguridad().doubleValue());
                c5.setCellStyle(numStyle);

                row.createCell(6).setCellValue("Sem " + f.semanaPrimerQuiebre());
                row.createCell(7).setCellValue(TextoLegible.dato(f.fechaEstimada()));

                var c8 = row.createCell(8);
                c8.setCellValue(f.cantidadFaltante().doubleValue());
                c8.setCellStyle(numStyle);

                row.createCell(9).setCellValue(TextoLegible.de(f.tipoAccionRecomendada()));
            }

            for (int i = 0; i < cols.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error al generar reporte Excel de faltantes críticos", e);
        }
    }

    // =========================================================================
    // EXPORTACIÓN A PDF (.PDF)
    // =========================================================================

    public byte[] exportarInventarioProyectadoPdf(Long corridaId, String clasificacionAbc, String origen) {
        MrpCorrida corrida = resolveCorrida(corridaId);
        List<ArticuloInventarioItem> items = generarItemsInventarioProyectado(corrida, clasificacionAbc, origen);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // Formato Horizontal (Landscape) para albergar 12 semanas + metadatos
            Document document = new Document(PageSize.A4.rotate(), 15, 15, 20, 36);
            PdfWriter writer = PdfWriter.getInstance(document, out);
            PdfPiePaginaHelper.instalar(writer);
            document.open();

            // Tipografías
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, new Color(30, 58, 138));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
            Font thFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
            Font tdFont = FontFactory.getFont(FontFactory.HELVETICA, 7, Color.BLACK);

            document.add(new Paragraph("NexoMRP - Reporte de Inventario Proyectado Semanal", titleFont));
            document.add(new Paragraph("Corrida: " + corrida.getCodigo() + " | Fecha de ejecución: " + TextoLegible.dato(corrida.getFechaEjecucion())
                    + " | Generado: " + TextoLegible.dato(Instant.now()), subFont));
            document.add(new Paragraph(" "));

            List<Integer> semanas = items.isEmpty() ? Collections.emptyList() :
                    items.get(0).periodos().stream().map(PeriodoInventarioItem::semana).toList();

            int totalCols = 6 + semanas.size();
            PdfPTable table = new PdfPTable(totalCols);
            table.setWidthPercentage(100f);
            // La descripción se lleva lo que sobra: con columnas iguales, "Descripción" se partía en dos líneas.
            float[] anchos = new float[totalCols];
            System.arraycopy(new float[]{3.2f, 6.5f, 1.1f, 1.4f, 2f, 2f}, 0, anchos, 0, 6);
            java.util.Arrays.fill(anchos, 6, totalCols, 2f);
            table.setWidths(anchos);

            // Encabezados
            String[] baseCols = {"Código", "Descripción", "U", "ABC", "Stock", "SS"};
            for (String col : baseCols) {
                PdfPCell th = new PdfPCell(new Phrase(col, thFont));
                th.setBackgroundColor(new Color(30, 58, 138));
                th.setHorizontalAlignment(Element.ALIGN_CENTER);
                th.setPadding(4f);
                table.addCell(th);
            }
            for (Integer sem : semanas) {
                PdfPCell th = new PdfPCell(new Phrase("S" + sem, thFont));
                th.setBackgroundColor(new Color(30, 58, 138));
                th.setHorizontalAlignment(Element.ALIGN_CENTER);
                th.setPadding(4f);
                table.addCell(th);
            }

            // Datos
            for (ArticuloInventarioItem item : items) {
                table.addCell(createCell(item.codigo(), tdFont, Element.ALIGN_CENTER, Color.WHITE));
                table.addCell(createCell(item.descripcion(), tdFont, Element.ALIGN_LEFT, Color.WHITE));
                table.addCell(createCell(item.unidad(), tdFont, Element.ALIGN_CENTER, Color.WHITE));
                table.addCell(createCell(item.clasificacionAbc(), tdFont, Element.ALIGN_CENTER, Color.WHITE));
                table.addCell(createCell(TextoLegible.dato(item.stockActual()), tdFont, Element.ALIGN_RIGHT, Color.WHITE));
                table.addCell(createCell(TextoLegible.dato(item.stockSeguridad()), tdFont, Element.ALIGN_RIGHT, Color.WHITE));

                for (PeriodoInventarioItem p : item.periodos()) {
                    Color bg = Color.WHITE;
                    if ("QUIEBRE".equals(p.alerta())) {
                        bg = new Color(254, 226, 226); // Rojo
                    } else if ("SEGURIDAD".equals(p.alerta())) {
                        bg = new Color(254, 249, 195); // Amarillo
                    } else {
                        bg = new Color(220, 252, 231); // Verde
                    }
                    table.addCell(createCell(TextoLegible.dato(p.inventarioProyectado()), tdFont, Element.ALIGN_RIGHT, bg));
                }
            }

            document.add(table);
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error al generar PDF de inventario proyectado", e);
        }
    }

    public byte[] exportarFaltantesCriticosPdf(Long corridaId, String clasificacionAbc, String origen) {
        MrpCorrida corrida = resolveCorrida(corridaId);
        List<FaltanteCriticoItem> faltantes = obtenerFaltantesCriticos(corrida.getId(), clasificacionAbc, origen, null, null);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // Formato Vertical (Portrait) para faltantes críticos
            Document document = new Document(PageSize.A4, 20, 20, 25, 36);
            PdfWriter writer = PdfWriter.getInstance(document, out);
            PdfPiePaginaHelper.instalar(writer);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, new Color(185, 28, 28));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
            Font thFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
            Font tdFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);

            document.add(new Paragraph("NexoMRP - Tablero de Faltantes Críticos y Quiebres de Stock", titleFont));
            document.add(new Paragraph("Corrida: " + corrida.getCodigo() + " | Total Faltantes: " + faltantes.size()
                    + " | Generado: " + TextoLegible.dato(Instant.now()), subFont));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(8);
            table.setWidthPercentage(100f);
            table.setWidths(new float[]{2f, 3.5f, 1f, 1.5f, 1.5f, 1.8f, 1.8f, 2f});

            String[] cols = {"Código", "Descripción", "U", "Stock Act.", "Stock Seg.", "Sem. Quiebre", "Faltante", "Acción"};
            for (String col : cols) {
                PdfPCell th = new PdfPCell(new Phrase(col, thFont));
                th.setBackgroundColor(new Color(185, 28, 28));
                th.setHorizontalAlignment(Element.ALIGN_CENTER);
                th.setPadding(4f);
                table.addCell(th);
            }

            for (FaltanteCriticoItem f : faltantes) {
                table.addCell(createCell(f.codigo(), tdFont, Element.ALIGN_CENTER, Color.WHITE));
                table.addCell(createCell(f.descripcion(), tdFont, Element.ALIGN_LEFT, Color.WHITE));
                table.addCell(createCell(f.unidad(), tdFont, Element.ALIGN_CENTER, Color.WHITE));
                table.addCell(createCell(TextoLegible.dato(f.stockActual()), tdFont, Element.ALIGN_RIGHT, Color.WHITE));
                table.addCell(createCell(TextoLegible.dato(f.stockSeguridad()), tdFont, Element.ALIGN_RIGHT, Color.WHITE));
                table.addCell(createCell("Sem " + f.semanaPrimerQuiebre(), tdFont, Element.ALIGN_CENTER, new Color(254, 226, 226)));
                table.addCell(createCell(TextoLegible.dato(f.cantidadFaltante()), tdFont, Element.ALIGN_RIGHT, new Color(254, 226, 226)));

                Color accionColor = "PRODUCCION".equalsIgnoreCase(f.tipoAccionRecomendada())
                        ? new Color(219, 234, 254) : new Color(254, 243, 199);
                table.addCell(createCell(TextoLegible.de(f.tipoAccionRecomendada()), tdFont, Element.ALIGN_CENTER, accionColor));
            }

            document.add(table);
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error al generar PDF de faltantes críticos", e);
        }
    }

    private PdfPCell createCell(String text, Font font, int alignment, Color bg) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "", font));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(bg);
        cell.setPadding(3f);
        return cell;
    }
}
