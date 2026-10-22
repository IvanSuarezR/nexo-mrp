package bo.edu.uagrm.nexomrp.saas.service;

import java.math.BigDecimal;

public interface PagoGateway {

    ResultadoPago procesarPago(String referencia, BigDecimal monto, String metodoPago);

    record ResultadoPago(boolean exitoso, String mensaje, String transaccionId) {
    }
}
