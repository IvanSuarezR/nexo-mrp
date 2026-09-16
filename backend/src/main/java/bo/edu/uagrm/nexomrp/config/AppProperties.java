package bo.edu.uagrm.nexomrp.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cors cors, BootstrapAdmin bootstrapAdmin) {

    public record Jwt(String issuer, String secret, Duration expiration) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record BootstrapAdmin(boolean enabled, String name, String email, String password) {
    }
}

