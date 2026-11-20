package bo.edu.uagrm.nexomrp.reports;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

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

/** Archivos de una consulta QBE ya resuelta: títulos legibles y filas como texto. */
final class QbeExportador {

    private static final Color AZUL = new Color(30, 58, 138);

    private QbeExportador() {
    }

    /** Separado por punto y coma, con BOM para que Excel lea bien las tildes. */
    static byte[] csv(List<String> titulos, List<List<String>> filas) {
        StringBuilder texto = new StringBuilder("﻿");
        texto.append(String.join(";", titulos.stream().map(QbeExportador::celdaCsv).toList())).append("\r\n");
        for (List<String> fila : filas) {
            texto.append(String.join(";", fila.stream().map(QbeExportador::celdaCsv).toList())).append("\r\n");
        }
        return texto.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String celdaCsv(String valor) {
        String texto = valor == null ? "" : valor;
        return texto.contains(";") || texto.contains("\n") || texto.contains("\"")
                ? "\"" + texto.replace("\"", "\"\"") + "\""
                : texto;
    }

    static byte[] excel(String hoja, List<String> titulos, List<List<String>> filas) {
        try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Sheet sheet = libro.createSheet(hoja.length() > 31 ? hoja.substring(0, 31) : hoja);
            XSSFCellStyle estiloTitulo = libro.createCellStyle();
            estiloTitulo.setFillForegroundColor(new XSSFColor(AZUL, null));
            estiloTitulo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            XSSFFont fuente = libro.createFont();
            fuente.setBold(true);
            fuente.setColor(new XSSFColor(Color.WHITE, null));
            estiloTitulo.setFont(fuente);

            Row cabecera = sheet.createRow(0);
            for (int i = 0; i < titulos.size(); i++) {
                var celda = cabecera.createCell(i);
                celda.setCellValue(titulos.get(i));
                celda.setCellStyle(estiloTitulo);
            }
            for (int r = 0; r < filas.size(); r++) {
                Row row = sheet.createRow(r + 1);
                List<String> fila = filas.get(r);
                for (int c = 0; c < fila.size(); c++) {
                    var celda = row.createCell(c);
                    String valor = fila.get(c);
                    // Los números quedan como números para poder sumarlos en la planilla.
                    if (valor != null && valor.matches("-?\\d+(\\.\\d+)?")) {
                        celda.setCellValue(Double.parseDouble(valor));
                    } else {
                        celda.setCellValue(valor == null ? "" : valor);
                    }
                }
            }
            for (int i = 0; i < titulos.size(); i++) {
                sheet.autoSizeColumn(i);
            }
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el Excel de la consulta", e);
        }
    }

    static byte[] pdf(String titulo, String descripcion, List<String> titulos, List<List<String>> filas) {
        Document documento = new Document(PageSize.A4.rotate(), 20, 20, 25, 36);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        PdfWriter writer = PdfWriter.getInstance(documento, salida);
        PdfPiePaginaHelper.instalar(writer);
        documento.open();
        Font fuenteTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, new Color(15, 23, 42));
        Font fuenteDescripcion = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(71, 85, 105));
        Font fuenteCabecera = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
        Font fuenteDato = FontFactory.getFont(FontFactory.HELVETICA, 8, new Color(51, 65, 85));

        documento.add(new Paragraph("NexoMRP — Consulta: " + titulo, fuenteTitulo));
        Paragraph detalle = new Paragraph(descripcion, fuenteDescripcion);
        detalle.setSpacingAfter(8);
        documento.add(detalle);

        PdfPTable tabla = new PdfPTable(Math.max(titulos.size(), 1));
        tabla.setWidthPercentage(100);
        for (String t : titulos) {
            PdfPCell celda = new PdfPCell(new Phrase(t, fuenteCabecera));
            celda.setBackgroundColor(AZUL);
            celda.setHorizontalAlignment(Element.ALIGN_CENTER);
            celda.setPadding(5);
            tabla.addCell(celda);
        }
        for (List<String> fila : filas) {
            for (String valor : fila) {
                PdfPCell celda = new PdfPCell(new Phrase(valor == null || valor.isEmpty() ? "-" : valor, fuenteDato));
                celda.setPadding(4);
                tabla.addCell(celda);
            }
        }
        documento.add(tabla);
        documento.close();
        return salida.toByteArray();
    }
}
