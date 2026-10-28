package bo.edu.uagrm.nexomrp.saas.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.ConteoPlataforma;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.ReportePlataformaResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.TenantResumenDto;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;

/**
 * Reportes generales de la plataforma, exclusivos del Super Admin: empresas, planes, suscripciones e
 * indicadores globales, con los mismos filtros en pantalla y en la exportación a Excel y PDF.
 */
@Service
@Transactional(readOnly = true)
public class ReportePlataformaService {

    private static final List<String> ORDEN_PLANES = List.of("GRATIS", "BASICO", "INTERMEDIO", "AVANZADO");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<String> COLUMNAS = List.of(
            "Empresa", "NIT", "Ciudad", "Correo", "Teléfono", "Administrador", "Correo del administrador",
            "Plan", "Periodicidad", "Estado", "Vence", "Usuarios", "Artículos", "Registrada");

    private final SaasService saasService;
    private final SuscripcionEmpresaRepository suscripcionRepository;

    public ReportePlataformaService(SaasService saasService, SuscripcionEmpresaRepository suscripcionRepository) {
        this.saasService = saasService;
        this.suscripcionRepository = suscripcionRepository;
    }

    /** Filtros del reporte; los vacíos no filtran. El texto busca en la razón social, el NIT y la ciudad. */
    public record Filtro(String plan, String estado, String texto) {

        boolean incluye(TenantResumenDto t) {
            return coincide(plan, t.planActual()) && coincide(estado, t.estadoSuscripcion()) && contieneTexto(t);
        }

        private static boolean coincide(String filtro, String valor) {
            return filtro == null || filtro.isBlank() || filtro.trim().equalsIgnoreCase(valor);
        }

        private boolean contieneTexto(TenantResumenDto t) {
            if (texto == null || texto.isBlank()) {
                return true;
            }
            String buscado = texto.trim().toLowerCase(Locale.ROOT);
            return contiene(t.razonSocial(), buscado) || contiene(t.nit(), buscado) || contiene(t.ciudad(), buscado);
        }

        private static boolean contiene(String valor, String buscado) {
            return valor != null && valor.toLowerCase(Locale.ROOT).contains(buscado);
        }

        String descripcion() {
            List<String> partes = new ArrayList<>();
            if (plan != null && !plan.isBlank()) partes.add("plan " + plan.trim());
            if (estado != null && !estado.isBlank()) partes.add("estado " + estado.trim());
            if (texto != null && !texto.isBlank()) partes.add("texto \"" + texto.trim() + "\"");
            return partes.isEmpty() ? "Sin filtros" : "Filtros: " + String.join(", ", partes);
        }
    }

    public List<TenantResumenDto> empresas(Filtro filtro) {
        return saasService.listarTenantsSuperAdmin().stream().filter(filtro::incluye).toList();
    }

    public ReportePlataformaResponse resumen(Filtro filtro) {
        List<TenantResumenDto> empresas = empresas(filtro);
        LocalDate hoy = LocalDate.now();
        long activas = empresas.stream().filter(t -> "ACTIVA".equals(t.estadoSuscripcion())).count();
        long vencenPronto = empresas.stream()
                .filter(t -> "ACTIVA".equals(t.estadoSuscripcion()) && t.fechaVencimiento() != null)
                .filter(t -> !t.fechaVencimiento().isBefore(hoy) && !t.fechaVencimiento().isAfter(hoy.plusDays(30)))
                .count();
        long nuevas = empresas.stream()
                .filter(t -> t.fechaRegistro() != null && !t.fechaRegistro().isBefore(hoy.minusDays(30)))
                .count();
        return new ReportePlataformaResponse(
                hoy,
                empresas.size(),
                activas,
                empresas.stream().mapToLong(TenantResumenDto::totalUsuarios).sum(),
                empresas.stream().mapToLong(TenantResumenDto::totalArticulos).sum(),
                ingresoMensualEstimado(empresas),
                vencenPronto,
                nuevas,
                contar(empresas, t -> t.planActual() == null ? "SIN_PLAN" : t.planActual(), true),
                contar(empresas, TenantResumenDto::estadoSuscripcion, false));
    }

    /** Ingreso recurrente mensual de las suscripciones pagadas y activas (las anuales cuentan 1/12). */
    private BigDecimal ingresoMensualEstimado(List<TenantResumenDto> empresas) {
        BigDecimal total = BigDecimal.ZERO;
        for (TenantResumenDto empresa : empresas) {
            if (!"ACTIVA".equals(empresa.estadoSuscripcion()) || "GRATIS".equalsIgnoreCase(empresa.planActual())) {
                continue;
            }
            SuscripcionEmpresa suscripcion = suscripcionRepository
                    .findFirstByEmpresaIdOrderByIdDesc(empresa.idEmpresa())
                    .orElse(null);
            if (suscripcion == null || suscripcion.getMontoPagado() == null) {
                continue;
            }
            BigDecimal monto = suscripcion.getMontoPagado();
            total = total.add("ANUAL".equalsIgnoreCase(suscripcion.getPeriodicidad())
                    ? monto.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP)
                    : monto);
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private static List<ConteoPlataforma> contar(
            List<TenantResumenDto> empresas, Function<TenantResumenDto, String> clave, boolean ordenarPorPlan) {
        Map<String, Long> conteo = new LinkedHashMap<>();
        for (TenantResumenDto empresa : empresas) {
            conteo.merge(clave.apply(empresa), 1L, Long::sum);
        }
        Comparator<ConteoPlataforma> orden = ordenarPorPlan
                ? Comparator.comparingInt((ConteoPlataforma c) -> {
                    int i = ORDEN_PLANES.indexOf(c.clave());
                    return i < 0 ? ORDEN_PLANES.size() : i;
                }).thenComparing(ConteoPlataforma::clave)
                : Comparator.comparingLong(ConteoPlataforma::empresas).reversed().thenComparing(ConteoPlataforma::clave);
        return conteo.entrySet().stream()
                .map(e -> new ConteoPlataforma(e.getKey(), e.getValue()))
                .sorted(orden)
                .toList();
    }

    private static List<Object> fila(TenantResumenDto t) {
        List<Object> valores = new ArrayList<>();
        valores.add(t.razonSocial());
        valores.add(t.nit());
        valores.add(t.ciudad());
        valores.add(t.correoContacto());
        valores.add(t.telefono());
        valores.add(t.adminNombre());
        valores.add(t.adminEmail());
        valores.add(t.planActual());
        valores.add(t.periodicidad());
        valores.add(t.estadoSuscripcion());
        valores.add(t.fechaVencimiento() == null ? null : FECHA.format(t.fechaVencimiento()));
        valores.add(t.totalUsuarios());
        valores.add(t.totalArticulos());
        valores.add(t.fechaRegistro() == null ? null : FECHA.format(t.fechaRegistro()));
        return valores;
    }

    private static List<String[]> indicadores(ReportePlataformaResponse r) {
        return List.of(
                new String[] {"Empresas", String.valueOf(r.empresas())},
                new String[] {"Suscripciones activas", String.valueOf(r.empresasActivas())},
                new String[] {"Usuarios", String.valueOf(r.usuarios())},
                new String[] {"Artículos", String.valueOf(r.articulos())},
                new String[] {"Ingreso mensual estimado (USD)", r.ingresoMensualEstimado().toPlainString()},
                new String[] {"Vencen en los próximos 30 días", String.valueOf(r.vencenEn30Dias())},
                new String[] {"Registradas en los últimos 30 días", String.valueOf(r.nuevasEn30Dias())});
    }

    public byte[] exportarExcel(Filtro filtro) {
        ReportePlataformaResponse resumen = resumen(filtro);
        List<TenantResumenDto> empresas = empresas(filtro);
        try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            CellStyle titulo = libro.createCellStyle();
            Font fuenteTitulo = libro.createFont();
            fuenteTitulo.setBold(true);
            fuenteTitulo.setFontHeightInPoints((short) 14);
            titulo.setFont(fuenteTitulo);
            CellStyle cabecera = libro.createCellStyle();
            Font fuenteCabecera = libro.createFont();
            fuenteCabecera.setBold(true);
            fuenteCabecera.setColor(IndexedColors.WHITE.getIndex());
            cabecera.setFont(fuenteCabecera);
            cabecera.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
            cabecera.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Sheet hojaResumen = libro.createSheet("Resumen");
            int r = 0;
            celda(hojaResumen.createRow(r++), 0, "NexoMRP · Reporte de la plataforma", titulo);
            celda(hojaResumen.createRow(r++), 0, "Generado el " + FECHA.format(resumen.fecha()) + " · " + filtro.descripcion(), null);
            r++;
            Row filaCabecera = hojaResumen.createRow(r++);
            celda(filaCabecera, 0, "Indicador", cabecera);
            celda(filaCabecera, 1, "Valor", cabecera);
            for (String[] indicador : indicadores(resumen)) {
                Row fila = hojaResumen.createRow(r++);
                celda(fila, 0, indicador[0], null);
                celda(fila, 1, indicador[1], null);
            }
            r = tablaConteo(hojaResumen, r + 1, "Plan", resumen.porPlan(), cabecera);
            tablaConteo(hojaResumen, r + 1, "Estado de la suscripción", resumen.porEstado(), cabecera);
            hojaResumen.setColumnWidth(0, 36 * 256);
            hojaResumen.setColumnWidth(1, 16 * 256);

            Sheet hojaEmpresas = libro.createSheet("Empresas");
            Row cabeceraEmpresas = hojaEmpresas.createRow(0);
            for (int i = 0; i < COLUMNAS.size(); i++) {
                celda(cabeceraEmpresas, i, COLUMNAS.get(i), cabecera);
                hojaEmpresas.setColumnWidth(i, (i < 7 ? 26 : 14) * 256);
            }
            int n = 1;
            for (TenantResumenDto empresa : empresas) {
                Row fila = hojaEmpresas.createRow(n++);
                List<Object> valores = fila(empresa);
                for (int i = 0; i < valores.size(); i++) {
                    Object valor = valores.get(i);
                    if (valor instanceof Number numero) {
                        fila.createCell(i).setCellValue(numero.doubleValue());
                    } else {
                        celda(fila, i, valor == null ? "" : valor.toString(), null);
                    }
                }
            }
            hojaEmpresas.createFreezePane(0, 1);
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el reporte de la plataforma en Excel.", e);
        }
    }

    private static int tablaConteo(Sheet hoja, int inicio, String titulo, List<ConteoPlataforma> conteo, CellStyle cabecera) {
        int r = inicio;
        Row filaCabecera = hoja.createRow(r++);
        celda(filaCabecera, 0, titulo, cabecera);
        celda(filaCabecera, 1, "Empresas", cabecera);
        for (ConteoPlataforma c : conteo) {
            Row fila = hoja.createRow(r++);
            celda(fila, 0, c.clave(), null);
            fila.createCell(1).setCellValue(c.empresas());
        }
        return r;
    }

    private static void celda(Row fila, int columna, String valor, CellStyle estilo) {
        Cell celda = fila.createCell(columna);
        celda.setCellValue(valor);
        if (estilo != null) {
            celda.setCellStyle(estilo);
        }
    }

    public byte[] exportarPdf(Filtro filtro) {
        ReportePlataformaResponse resumen = resumen(filtro);
        List<TenantResumenDto> empresas = empresas(filtro);
        Document documento = new Document(PageSize.A4.rotate(), 24, 24, 28, 28);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        PdfWriter.getInstance(documento, salida);
        documento.open();
        com.lowagie.text.Font fuenteTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, new Color(15, 23, 42));
        com.lowagie.text.Font fuenteSubtitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, new Color(15, 23, 42));
        com.lowagie.text.Font fuenteNota = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(71, 85, 105));
        com.lowagie.text.Font fuenteCabecera = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
        com.lowagie.text.Font fuenteDato = FontFactory.getFont(FontFactory.HELVETICA, 8, new Color(30, 41, 59));

        documento.add(new Paragraph("NexoMRP · Reporte de la plataforma", fuenteTitulo));
        Paragraph nota = new Paragraph("Generado el " + FECHA.format(resumen.fecha()) + " · " + filtro.descripcion(), fuenteNota);
        nota.setSpacingAfter(10);
        documento.add(nota);

        PdfPTable tablaIndicadores = new PdfPTable(new float[] {3, 1});
        tablaIndicadores.setWidthPercentage(45);
        tablaIndicadores.setHorizontalAlignment(Element.ALIGN_LEFT);
        cabeceras(tablaIndicadores, List.of("Indicador", "Valor"), fuenteCabecera);
        for (String[] indicador : indicadores(resumen)) {
            tablaIndicadores.addCell(dato(indicador[0], fuenteDato));
            tablaIndicadores.addCell(dato(indicador[1], fuenteDato));
        }
        documento.add(tablaIndicadores);

        PdfPTable conteos = new PdfPTable(2);
        conteos.setWidthPercentage(70);
        conteos.setHorizontalAlignment(Element.ALIGN_LEFT);
        conteos.setSpacingBefore(10);
        conteos.addCell(sinBorde(tablaConteo("Plan", resumen.porPlan(), fuenteCabecera, fuenteDato)));
        conteos.addCell(sinBorde(tablaConteo("Estado de la suscripción", resumen.porEstado(), fuenteCabecera, fuenteDato)));
        documento.add(conteos);

        Paragraph subtitulo = new Paragraph("Empresas (" + empresas.size() + ")", fuenteSubtitulo);
        subtitulo.setSpacingBefore(12);
        subtitulo.setSpacingAfter(6);
        documento.add(subtitulo);
        PdfPTable tablaEmpresas = new PdfPTable(COLUMNAS.size());
        tablaEmpresas.setWidthPercentage(100);
        tablaEmpresas.setHeaderRows(1);
        cabeceras(tablaEmpresas, COLUMNAS, fuenteCabecera);
        for (TenantResumenDto empresa : empresas) {
            for (Object valor : fila(empresa)) {
                tablaEmpresas.addCell(dato(valor == null ? "—" : valor.toString(), fuenteDato));
            }
        }
        documento.add(tablaEmpresas);
        documento.close();
        return salida.toByteArray();
    }

    private static PdfPTable tablaConteo(
            String titulo, List<ConteoPlataforma> conteo, com.lowagie.text.Font cabecera, com.lowagie.text.Font dato) {
        PdfPTable tabla = new PdfPTable(new float[] {3, 1});
        cabeceras(tabla, List.of(titulo, "Empresas"), cabecera);
        for (ConteoPlataforma c : conteo) {
            tabla.addCell(dato(c.clave(), dato));
            tabla.addCell(dato(String.valueOf(c.empresas()), dato));
        }
        return tabla;
    }

    private static PdfPCell sinBorde(PdfPTable contenido) {
        PdfPCell celda = new PdfPCell(contenido);
        celda.setBorder(PdfPCell.NO_BORDER);
        celda.setPaddingRight(12);
        return celda;
    }

    private static void cabeceras(PdfPTable tabla, List<String> titulos, com.lowagie.text.Font fuente) {
        for (String titulo : titulos) {
            PdfPCell celda = new PdfPCell(new Phrase(titulo, fuente));
            celda.setBackgroundColor(new Color(37, 99, 235));
            celda.setPadding(4);
            tabla.addCell(celda);
        }
    }

    private static PdfPCell dato(String texto, com.lowagie.text.Font fuente) {
        PdfPCell celda = new PdfPCell(new Phrase(texto, fuente));
        celda.setPadding(3);
        return celda;
    }
}
