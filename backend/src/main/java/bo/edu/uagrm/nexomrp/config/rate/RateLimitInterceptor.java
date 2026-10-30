package bo.edu.uagrm.nexomrp.config.rate;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.servlet.HandlerInterceptor;

import bo.edu.uagrm.nexomrp.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final Set<String> LIMITED_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/recuperar-password",
            "/api/auth/confirmar-recuperacion",
            "/api/saas/registro",
            "/api/saas/pagos/crear-intent",
            "/api/saas/pagos/info-qr");

    private static final int MAX_CLEANUP_SIZE = 10_000;
    private static final String RATE_LIMIT_MESSAGE =
            "Demasiadas solicitudes. Intente nuevamente más tarde.";

    private final boolean enabled;
    private final int maxRequests;
    private final long windowMillis;
    private final int recoveryMaxRequests;
    private final long recoveryWindowMillis;
    private final ConcurrentMap<String, Counter> counters = new ConcurrentHashMap<>();

    public RateLimitInterceptor(
            AppProperties properties,
            @Value("${app.password-recovery.rate-limit.max-requests:5}") int recoveryMaxRequests,
            @Value("${app.password-recovery.rate-limit.window:PT15M}") Duration recoveryWindow) {
        AppProperties.RateLimit config = properties.rateLimit();
        this.enabled = config != null && config.enabled();
        this.maxRequests = config != null && config.maxRequests() > 0
                ? config.maxRequests()
                : 30;
        Duration window = config != null ? config.window() : null;
        this.windowMillis = window != null && !window.isZero() && !window.isNegative()
                ? Math.max(1L, window.toMillis())
                : Duration.ofMinutes(1).toMillis();
        this.recoveryMaxRequests = recoveryMaxRequests > 0 ? recoveryMaxRequests : 5;
        this.recoveryWindowMillis = recoveryWindow != null && !recoveryWindow.isZero() && !recoveryWindow.isNegative()
                ? Math.max(1L, recoveryWindow.toMillis())
                : Duration.ofMinutes(15).toMillis();
    }

    @Override
    public boolean preHandle(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull Object handler) throws Exception {
        if (!enabled
                || HttpMethod.OPTIONS.matches(request.getMethod())
                || !LIMITED_PATHS.contains(request.getRequestURI())) {
            return true;
        }

        long now = System.currentTimeMillis();
        String requestPath = request.getRequestURI();
        boolean recoveryRequest = requestPath.equals("/api/auth/recuperar-password")
                || requestPath.equals("/api/auth/confirmar-recuperacion");
        int requestLimit = recoveryRequest ? recoveryMaxRequests : maxRequests;
        long requestWindow = recoveryRequest ? recoveryWindowMillis : windowMillis;
        String key = clientIp(request) + "|" + requestPath;
        Counter counter = counters.compute(key, (ignored, current) -> {
            if (current == null || now - current.windowStart() >= requestWindow) {
                return new Counter(now, 1);
            }
            return new Counter(current.windowStart(), current.count() + 1);
        });

        if (counter.count() > requestLimit) {
            long retryAfterSeconds = Math.max(
                    1L,
                    (counter.windowStart() + requestWindow - now + 999L) / 1000L);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("""
                    {"timestamp":"%s","status":429,"error":"Too Many Requests","message":"%s","details":[]}
                    """.formatted(Instant.now(), RATE_LIMIT_MESSAGE).trim());
            return false;
        }

        if (counters.size() > MAX_CLEANUP_SIZE) {
            counters.entrySet().removeIf(entry -> now - entry.getValue().windowStart() >= windowMillis);
        }
        return true;
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String candidate = forwarded.split(",")[0].trim();
            if (!candidate.isEmpty()) {
                return truncate(candidate);
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return truncate(realIp.trim());
        }
        String remote = request.getRemoteAddr();
        return remote == null || remote.isBlank() ? "desconocida" : truncate(remote);
    }

    private String truncate(String value) {
        return value.length() <= 64 ? value : value.substring(0, 64);
    }

    private record Counter(long windowStart, int count) {
    }
}
