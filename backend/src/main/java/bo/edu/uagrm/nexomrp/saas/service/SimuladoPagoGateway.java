package bo.edu.uagrm.nexomrp.saas.service;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

@Component
public class SimuladoPagoGateway implements PagoGateway {

    @Override
    public ResultadoPago procesarPago(String referencia, BigDecimal monto, String metodoPago) {
        if (referencia != null && referencia.trim().equalsIgnoreCase("RECHAZAR")) {
            return new ResultadoPago(false, "El pago fue rechazado por la entidad emisora (referencia rechazada)", null);
        }
        String txId = "TX-SIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new ResultadoPago(true, "Pago procesado exitosamente", txId);
    }
}
