package bo.edu.uagrm.nexomrp.reports;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** Los archivos exportados se leen como la pantalla: 04/11/2026 y 1.505,00. */
class TextoLegibleTest {

    @Test
    void lasFechasYLosNumerosSeLeenComoEnLaPantalla() {
        assertEquals("04/11/2026", TextoLegible.dato(LocalDate.of(2026, 11, 4)));
        assertEquals("03/11/2026 20:54", TextoLegible.dato(Instant.parse("2026-11-04T00:54:24.721Z")));
        assertEquals("1.505,50", TextoLegible.dato(new BigDecimal("1505.5000")));
        assertEquals("33", TextoLegible.dato(33));
        assertEquals("-", TextoLegible.dato(null));
    }

    @Test
    void losCamposSeNombranComoEnUnaFrase() {
        assertEquals("almacén", QbeReportService.nombreNatural("Nombre Almacén"));
        assertEquals("cliente", QbeReportService.nombreNatural("Nombre de Cliente"));
        assertEquals("artículo", QbeReportService.nombreNatural("Descripción Artículo"));
        assertEquals("descripción", QbeReportService.nombreNatural("Descripción"));
        assertEquals("cantidad disponible", QbeReportService.nombreNatural("Cantidad Disponible"));
        assertEquals("clase ABC", QbeReportService.nombreNatural("Clase ABC"));
        assertEquals("programa MPS final", QbeReportService.nombreNatural("Programa MPS Final"));
    }

    @Test
    void lasFechasQueLlegaronComoTextoTambien() {
        assertEquals("04/11/2026", TextoLegible.fecha("2026-11-04"));
        assertEquals("03/11/2026 20:54", TextoLegible.fecha("2026-11-04T00:54:24.721107Z"));
        assertEquals("-", TextoLegible.fecha(null));
    }
}
