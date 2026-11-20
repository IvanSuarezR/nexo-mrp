package bo.edu.uagrm.nexomrp.reports;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;

class PdfPiePaginaHelperTest {

    @Test
    @DisplayName("Incluye fecha de generación y paginación 'Página X de Y' en todas las páginas")
    void incluyeFechaYPaginacion() throws IOException {
        List<String> titulos = List.of("Código", "Descripción", "Stock");
        List<List<String>> filas = new ArrayList<>();
        for (int i = 1; i <= 80; i++) {
            filas.add(List.of("ART-" + i, "Artículo de prueba " + i, String.valueOf(i * 5)));
        }

        byte[] pdf = QbeExportador.pdf("Artículos", "Prueba multipágina", titulos, filas);

        try (PdfReader reader = new PdfReader(pdf)) {
            int paginas = reader.getNumberOfPages();
            assertThat(paginas).isGreaterThanOrEqualTo(2);

            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int p = 1; p <= paginas; p++) {
                String texto = extractor.getTextFromPage(p).replaceAll("\\s+", " ");
                assertThat(texto).contains("Generado:");
                assertThat(texto).contains("Página " + p + " de " + paginas);
            }
        }
    }
}
