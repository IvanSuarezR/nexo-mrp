package bo.edu.uagrm.nexomrp.reports;

import java.awt.Color;
import java.time.Instant;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;

/**
 * Pie de página común para los PDFs de reportes: fecha de generación a la izquierda y "Página X de Y" a la derecha.
 */
final class PdfPiePaginaHelper extends PdfPageEventHelper {

    private static final Font FUENTE_PIE = FontFactory.getFont(FontFactory.HELVETICA, 8, new Color(100, 116, 139));
    private static final Color COLOR_LINEA = new Color(203, 213, 225);

    private final String textoFecha;
    private PdfTemplate totalPaginas;
    private BaseFont baseFont;

    private PdfPiePaginaHelper(Instant fechaGeneracion) {
        this.textoFecha = "Generado: " + TextoLegible.dato(fechaGeneracion);
    }

    static void instalar(PdfWriter writer) {
        writer.setPageEvent(new PdfPiePaginaHelper(Instant.now()));
    }

    @Override
    public void onOpenDocument(PdfWriter writer, Document document) {
        totalPaginas = writer.getDirectContent().createTemplate(30, 14);
        try {
            baseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
        } catch (Exception e) {
            baseFont = null;
        }
    }

    @Override
    public void onEndPage(PdfWriter writer, Document document) {
        PdfContentByte cb = writer.getDirectContent();
        Rectangle page = document.getPageSize();
        float left = document.leftMargin();
        float right = page.getWidth() - document.rightMargin();
        float y = document.bottomMargin() - 16;

        cb.saveState();
        cb.setColorStroke(COLOR_LINEA);
        cb.setLineWidth(0.5f);
        cb.moveTo(left, y + 10);
        cb.lineTo(right, y + 10);
        cb.stroke();
        cb.restoreState();

        ColumnText.showTextAligned(
                cb,
                Element.ALIGN_LEFT,
                new Phrase(textoFecha, FUENTE_PIE),
                left,
                y,
                0);

        String etiquetaPagina = "Página " + writer.getPageNumber() + " de ";
        float anchoTotal = 14f;

        ColumnText.showTextAligned(
                cb,
                Element.ALIGN_RIGHT,
                new Phrase(etiquetaPagina, FUENTE_PIE),
                right - anchoTotal,
                y,
                0);

        cb.addTemplate(totalPaginas, right - anchoTotal + 2, y);
    }

    @Override
    public void onCloseDocument(PdfWriter writer, Document document) {
        if (totalPaginas == null || baseFont == null) {
            return;
        }
        String total = String.valueOf(writer.getPageNumber() - 1);
        totalPaginas.beginText();
        totalPaginas.setFontAndSize(baseFont, 8);
        totalPaginas.setColorFill(new Color(100, 116, 139));
        totalPaginas.setTextMatrix(0, 0);
        totalPaginas.showText(total);
        totalPaginas.endText();
    }
}
