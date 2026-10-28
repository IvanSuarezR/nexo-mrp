package bo.edu.uagrm.nexomrp.saas.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.PaymentIntentResponse;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;

class StripePaymentServiceTest {

    private static final BigDecimal MONTO = new BigDecimal("9.00");
    private static final String OWNER = "empresa:1";

    @Test
    @DisplayName("El arranque falla si el mock está habilitado sin autorización explícita")
    void arranque_fallaConMockSinAutorizacionExplicita() {
        assertThatThrownBy(() -> new StripePaymentService(
                "sk_test_demo", "pk_test_demo", "usd",
                true, false, Duration.ofMinutes(30), 100))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("STRIPE_MOCK_ALLOWED");
    }

    @Test
    @DisplayName("La configuración refleja el modo simulado y la clave pública recibida")
    void configuracion_reflejaModoSimuladoYClavePublica() {
        StripePaymentService service = servicioMock(Duration.ofMinutes(30), 10);

        var config = service.obtenerConfiguracion();

        assertThat(config.simulated()).isTrue();
        assertThat(config.publicKey()).isEqualTo("pk_test_demo");
        assertThat(config.currency()).isEqualTo("USD");
    }

    @Test
    @DisplayName("La configuración en modo real expone la clave pública de Stripe")
    void configuracion_modoRealExponeClavePublica() {
        StripePaymentService service = new StripePaymentService(
                "sk_test_demo", "pk_test_demo", "usd",
                false, false, Duration.ofMinutes(30), 100);

        var config = service.obtenerConfiguracion();

        assertThat(config.simulated()).isFalse();
        assertThat(config.publicKey()).isEqualTo("pk_test_demo");
        assertThat(config.currency()).isEqualTo("USD");
    }

    @Test
    @DisplayName("Un intento simulado expira y deja de ser verificable")
    void intentoSimulado_expira() throws Exception {
        StripePaymentService service = servicioMock(Duration.ofMillis(20), 10);
        PaymentIntentResponse intent = service.crearIntento(plan(), "MENSUAL", OWNER, MONTO);

        Thread.sleep(80);

        assertThatThrownBy(() -> service.verificarIntento(
                intent.paymentIntentId(), 1L, "MENSUAL", OWNER, MONTO))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("no existe");
    }

    @Test
    @DisplayName("El mapa de intents simulados respeta el tamaño máximo y desaloja el más antiguo")
    void intentsSimulados_restringenTamanoMaximo() throws Exception {
        StripePaymentService service = servicioMock(Duration.ofMinutes(30), 2);
        PaymentIntentResponse primero = service.crearIntento(plan(), "MENSUAL", OWNER, MONTO);
        Thread.sleep(5);
        service.crearIntento(plan(), "MENSUAL", OWNER, MONTO);
        Thread.sleep(5);
        PaymentIntentResponse tercero = service.crearIntento(plan(), "MENSUAL", OWNER, MONTO);

        assertThatThrownBy(() -> service.verificarIntento(
                primero.paymentIntentId(), 1L, "MENSUAL", OWNER, MONTO))
                .isInstanceOf(BadRequestException.class);
        assertThatCode(() -> service.verificarIntento(
                tercero.paymentIntentId(), 1L, "MENSUAL", OWNER, MONTO))
                .doesNotThrowAnyException();
    }

    private StripePaymentService servicioMock(Duration ttl, int maxIntents) {
        return new StripePaymentService(
                "sk_test_demo", "pk_test_demo", "usd",
                true, true, ttl, maxIntents);
    }

    private PlanSuscripcion plan() {
        PlanSuscripcion plan = new PlanSuscripcion(
                "BASICO", 5, 1000, 5, false, false, MONTO);
        plan.setId(1L);
        return plan;
    }
}
