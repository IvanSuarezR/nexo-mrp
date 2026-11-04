package bo.edu.uagrm.nexomrp.reports;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Convierte los códigos internos en texto para las personas: MATERIA_PRIMA → Materia prima. */
final class TextoLegible {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("America/La_Paz"));
    private static final DecimalFormatSymbols SIMBOLOS = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-BO"));

    private TextoLegible() {
    }

    /** Un dato de un archivo exportado, como se lee en la pantalla: 04/11/2026 y 1.505,00. */
    static String dato(Object valor) {
        return switch (valor) {
            case null -> "-";
            case LocalDate fecha -> FECHA.format(fecha);
            case Instant instante -> FECHA_HORA.format(instante);
            case BigDecimal numero -> new DecimalFormat("#,##0.00", SIMBOLOS).format(numero);
            case Double numero -> new DecimalFormat("#,##0.00", SIMBOLOS).format(numero);
            default -> valor.toString();
        };
    }

    /** Las fechas que los reportes ya traen como texto ISO: 2026-11-04 o 2026-11-04T00:54:24Z. */
    static String fecha(String iso) {
        if (iso == null || iso.isBlank()) {
            return "-";
        }
        return iso.length() == 10 ? dato(LocalDate.parse(iso)) : dato(Instant.parse(iso));
    }

    static String de(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return "";
        }
        String texto = switch (codigo) {
            case "EN_PRODUCCION" -> "En producción";
            case "PRODUCCION" -> "Producción";
            default -> codigo.replace('_', ' ').toLowerCase();
        };
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
