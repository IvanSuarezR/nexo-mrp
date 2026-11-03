package bo.edu.uagrm.nexomrp.reports;

/** Convierte los códigos internos en texto para las personas: MATERIA_PRIMA → Materia prima. */
final class TextoLegible {

    private TextoLegible() {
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
