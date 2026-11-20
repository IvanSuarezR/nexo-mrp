package bo.edu.uagrm.nexomrp.common;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Números y fechas en los mensajes, como se leen en Bolivia: 1.505,5 y 04/11/2026. */
public final class Formato {

    private static final DecimalFormatSymbols SIMBOLOS = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-BO"));
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Formato() {
    }

    /** Hasta cuatro decimales, sin ceros de más: 12 · 1.505,5 · 0,125. */
    public static String numero(BigDecimal valor) {
        if (valor == null) {
            return "0";
        }
        return new DecimalFormat("#,##0.####", SIMBOLOS).format(valor);
    }

    /** Dinero o porcentajes: siempre dos decimales, 1.505,00. */
    public static String importe(BigDecimal valor) {
        return new DecimalFormat("#,##0.00", SIMBOLOS).format(valor == null ? BigDecimal.ZERO : valor);
    }

    public static String fecha(LocalDate fecha) {
        return fecha == null ? "-" : FECHA.format(fecha);
    }
}
