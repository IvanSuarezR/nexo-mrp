package bo.edu.uagrm.nexomrp.saas.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.PaymentIntentResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.StripeConfigResponse;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;

@Service
public class StripePaymentService {

    private static final String MOCK_PUBLIC = "pk_test_mock";
    private static final Set<String> SUPPORTED_CURRENCIES = Set.of("usd", "bob");

    private final String secretKey;
    private final String publicKey;
    private final String currency;
    private final boolean simulated;
    private final boolean production;
    private final Duration mockTtl;
    private final int mockMaxIntents;
    private final ConcurrentMap<String, MockIntent> mockIntents = new ConcurrentHashMap<>();

    public StripePaymentService(
            @Value("${stripe.secret-key}") String secretKey,
            @Value("${stripe.public-key}") String publicKey,
            @Value("${stripe.currency:USD}") String currency,
            @Value("${stripe.mock-enabled:false}") boolean mockEnabled,
            @Value("${stripe.mock-allowed:false}") boolean mockAllowed,
            @Value("${stripe.mock-ttl:PT30M}") Duration mockTtl,
            @Value("${stripe.mock-max-intents:10000}") int mockMaxIntents) {
        this(secretKey, publicKey, currency, mockEnabled, mockAllowed, mockTtl, mockMaxIntents, false);
    }

    @Autowired
    public StripePaymentService(
            Environment environment,
            @Value("${stripe.secret-key}") String secretKey,
            @Value("${stripe.public-key}") String publicKey,
            @Value("${stripe.currency:USD}") String currency,
            @Value("${stripe.mock-enabled:false}") boolean mockEnabled,
            @Value("${stripe.mock-allowed:false}") boolean mockAllowed,
            @Value("${stripe.mock-ttl:PT30M}") Duration mockTtl,
            @Value("${stripe.mock-max-intents:10000}") int mockMaxIntents) {
        this(secretKey, publicKey, currency, mockEnabled, mockAllowed, mockTtl, mockMaxIntents,
                environment.acceptsProfiles(Profiles.of("prod")));
    }

    private StripePaymentService(
            String secretKey,
            String publicKey,
            String currency,
            boolean mockEnabled,
            boolean mockAllowed,
            Duration mockTtl,
            int mockMaxIntents,
            boolean production) {
        this.secretKey = secretKey == null ? "" : secretKey.trim();
        this.publicKey = publicKey == null ? "" : publicKey.trim();
        this.currency = currency == null ? "" : currency.trim().toLowerCase();
        this.simulated = mockEnabled;
        this.production = production;

        if (production && simulated) {
            throw new IllegalStateException("STRIPE_MOCK_ENABLED no puede ser true en el perfil prod.");
        }
        if (production && (!this.secretKey.startsWith("sk_live_") || !this.publicKey.startsWith("pk_live_"))) {
            throw new IllegalStateException(
                    "En el perfil prod configure STRIPE_SECRET_KEY (sk_live_...) y STRIPE_PUBLIC_KEY (pk_live_...).");
        }

        if (!SUPPORTED_CURRENCIES.contains(this.currency)) {
            throw new IllegalStateException("STRIPE_CURRENCY debe ser USD o BOB.");
        }
        if (simulated && !mockAllowed) {
            throw new IllegalStateException(
                    "STRIPE_MOCK_ENABLED=true requiere STRIPE_MOCK_ALLOWED=true y solo se permite en desarrollo.");
        }
        if (simulated && (mockTtl == null || mockTtl.isZero() || mockTtl.isNegative())) {
            throw new IllegalStateException("STRIPE_MOCK_TTL debe ser una duración positiva.");
        }
        if (simulated && mockMaxIntents <= 0) {
            throw new IllegalStateException("STRIPE_MOCK_MAX_INTENTS debe ser mayor que cero.");
        }
        this.mockTtl = mockTtl != null ? mockTtl : Duration.ofMinutes(30);
        this.mockMaxIntents = mockMaxIntents;
        if (!production && !simulated && (!this.secretKey.startsWith("sk_test_") || MOCK_PUBLIC.equals(this.publicKey)
                || !this.publicKey.startsWith("pk_test_"))) {
            throw new IllegalStateException(
                    "Configure una clave secreta y pública de Stripe Sandbox (sk_test_... y pk_test_...).");
        }
    }

    public StripeConfigResponse obtenerConfiguracion() {
        return new StripeConfigResponse(simulated, publicKey, currency.toUpperCase());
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
            long createdAt = System.currentTimeMillis();
            registrarMockIntent(intentId, new MockIntent(
                    plan.getId(), periodicidad, owner, amountMinor, currency,
                    createdAt, createdAt + mockTtl.toMillis()));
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
            long now = System.currentTimeMillis();
            MockIntent intent = mockIntents.get(paymentIntentId);
            if (intent != null && intent.expirado(now)) {
                mockIntents.remove(paymentIntentId, intent);
                intent = null;
            }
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

    private synchronized void registrarMockIntent(String paymentIntentId, MockIntent intent) {
        purgarExpirados(intent.createdAtMillis());
        if (mockIntents.size() >= mockMaxIntents) {
            mockIntents.entrySet().stream()
                    .min(Comparator.comparingLong(entry -> entry.getValue().createdAtMillis()))
                    .ifPresent(entry -> mockIntents.remove(entry.getKey(), entry.getValue()));
        }
        mockIntents.put(paymentIntentId, intent);
    }

    private void purgarExpirados(long now) {
        mockIntents.entrySet().removeIf(entry -> entry.getValue().expirado(now));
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
            String currency,
            long createdAtMillis,
            long expiresAtMillis) {

        boolean expirado(long now) {
            return now >= expiresAtMillis;
        }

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
