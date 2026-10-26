package bo.edu.uagrm.nexomrp.saas.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.PaymentIntentResponse;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;

@Service
public class StripePaymentService {

    private static final String MOCK_PUBLIC = "pk_test_mock";
    private static final Set<String> SUPPORTED_CURRENCIES = Set.of("usd", "bob");

    private final String secretKey;
    private final String publicKey;
    private final String currency;
    private final boolean simulated;
    private final ConcurrentMap<String, MockIntent> mockIntents = new ConcurrentHashMap<>();

    public StripePaymentService(
            @Value("${stripe.secret-key:sk_test_mock}") String secretKey,
            @Value("${stripe.public-key:pk_test_mock}") String publicKey,
            @Value("${stripe.currency:USD}") String currency,
            @Value("${stripe.mock-enabled:false}") boolean mockEnabled) {
        this.secretKey = secretKey == null ? "" : secretKey.trim();
        this.publicKey = publicKey == null ? "" : publicKey.trim();
        this.currency = currency == null ? "" : currency.trim().toLowerCase();
        this.simulated = mockEnabled;

        if (!SUPPORTED_CURRENCIES.contains(this.currency)) {
            throw new IllegalStateException("STRIPE_CURRENCY debe ser USD o BOB.");
        }
        if (!simulated && (!this.secretKey.startsWith("sk_test_") || MOCK_PUBLIC.equals(this.publicKey)
                || !this.publicKey.startsWith("pk_test_"))) {
            throw new IllegalStateException(
                    "Configure una clave secreta y pública de Stripe Sandbox (sk_test_... y pk_test_...).");
        }
    }

    public PaymentIntentResponse crearIntento(
            PlanSuscripcion plan,
            String periodicidad,
            String owner,
            BigDecimal amount) {
        long amountMinor = aUnidadMenor(amount);
        if (amountMinor <= 0) {
            throw new BadRequestException("El plan seleccionado no tiene un importe cobrable.");
        }

        if (simulated) {
            String suffix = UUID.randomUUID().toString().replace("-", "");
            String intentId = "pi_mock_" + suffix;
            String clientSecret = "pi_mock_secret_" + UUID.randomUUID().toString().replace("-", "");
            mockIntents.put(intentId, new MockIntent(
                    plan.getId(), periodicidad, owner, amountMinor, currency));
            return new PaymentIntentResponse(
                    intentId, clientSecret, amount, currency.toUpperCase(), true, MOCK_PUBLIC);
        }

        PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount(amountMinor)
                .setCurrency(currency)
                .addPaymentMethodType("card")
                .putMetadata("plan_id", plan.getId().toString())
                .putMetadata("periodicidad", periodicidad)
                .putMetadata("owner", owner)
                .build();

        try {
            PaymentIntent intent = PaymentIntent.create(params, requestOptions());
            return new PaymentIntentResponse(
                    intent.getId(),
                    intent.getClientSecret(),
                    amount,
                    currency.toUpperCase(),
                    false,
                    publicKey);
        } catch (StripeException exception) {
            throw new IllegalStateException("No se pudo crear el intento de pago en Stripe.", exception);
        }
    }

    public void verificarIntento(
            String paymentIntentId,
            Long planId,
            String periodicidad,
            String owner,
            BigDecimal amount) {
        long expectedAmount = aUnidadMenor(amount);
        if (simulated) {
            MockIntent intent = mockIntents.get(paymentIntentId);
            if (intent == null || !intent.coincide(planId, periodicidad, owner, expectedAmount, currency)) {
                throw new BadRequestException("El intento de pago simulado no existe o no corresponde a esta operación.");
            }
            return;
        }

        try {
            PaymentIntent intent = PaymentIntent.retrieve(paymentIntentId, requestOptions());
            Map<String, String> metadata = intent.getMetadata();
            boolean valido = "succeeded".equalsIgnoreCase(intent.getStatus())
                    && intent.getAmount() != null
                    && intent.getAmount() == expectedAmount
                    && currency.equalsIgnoreCase(intent.getCurrency())
                    && metadata != null
                    && planId.toString().equals(metadata.get("plan_id"))
                    && periodicidad.equals(metadata.get("periodicidad"))
                    && owner.equals(metadata.get("owner"));
            if (!valido) {
                throw new BadRequestException("Stripe no confirma un pago válido para este plan y titular.");
            }
        } catch (StripeException exception) {
            throw new IllegalStateException("No se pudo verificar el pago en Stripe.", exception);
        }
    }

    private long aUnidadMenor(BigDecimal amount) {
        try {
            return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
        } catch (ArithmeticException exception) {
            throw new BadRequestException("El importe del plan está fuera del rango admitido.");
        }
    }

    private RequestOptions requestOptions() {
        Stripe.apiKey = secretKey;
        return RequestOptions.builder().setApiKey(secretKey).build();
    }

    private record MockIntent(
            Long planId,
            String periodicidad,
            String owner,
            long amountMinor,
            String currency) {

        boolean coincide(
                Long expectedPlanId,
                String expectedPeriodicity,
                String expectedOwner,
                long expectedAmountMinor,
                String expectedCurrency) {
            return planId.equals(expectedPlanId)
                    && periodicidad.equals(expectedPeriodicity)
                    && owner.equals(expectedOwner)
                    && amountMinor == expectedAmountMinor
                    && currency.equalsIgnoreCase(expectedCurrency);
        }
    }
}
