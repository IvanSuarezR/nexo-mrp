package bo.edu.uagrm.nexomrp.config;

import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import bo.edu.uagrm.nexomrp.auditoria.AuditoriaFilter;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaService;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContextFilter;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtConverter,
            UsuarioRepository usuarioRepository,
            AuditoriaService auditoriaService,
            tools.jackson.databind.json.JsonMapper jsonMapper) throws Exception {
        // HU-50: antes de la autenticación por token para registrar también los 401 y 403.
        http.addFilterBefore(new AuditoriaFilter(auditoriaService, jsonMapper), BearerTokenAuthenticationFilter.class);
        http.addFilterAfter(new TenantContextFilter(usuarioRepository), BearerTokenAuthenticationFilter.class);
        return http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> { })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/auth/login",
                                "/api/auth/recuperar-password",
                                "/api/auth/confirmar-recuperacion",
                                "/api/auth/recuperacion",
                                "/api/saas/planes",
                                "/api/saas/plataforma",
                                "/api/saas/registro",
                                "/api/saas/pagos/config",
                                "/api/saas/pagos/crear-intent",
                                "/api/saas/pagos/info-qr",
                                "/api/system/info",
                                "/api/public/tenant-ui-config",
                                "/api/public/tenant-ui-config/logo",
                                // Cloud Scheduler: se valida con X-Programador-Token en el controlador.
                                "/api/plataforma/respaldos/programados",
                                "/actuator/health/**"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/users/**").hasAnyRole("ADMINISTRADOR", "SUPER_ADMIN")
                        .requestMatchers("/api/users/**").hasAnyRole("ADMINISTRADOR", "SUPER_ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter)))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    SecretKey jwtSecretKey(AppProperties properties) {
        String secret = properties.jwt().secret();
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 caracteres");
        }
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey key) {
        return NimbusJwtEncoder.withSecretKey(key).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey key, AppProperties properties, UsuarioActivoTokenValidator usuarioActivoValidator) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        OAuth2TokenValidator<Jwt> issuerValidator =
                JwtValidators.createDefaultWithIssuer(properties.jwt().issuer());
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(issuerValidator, usuarioActivoValidator));
        return decoder;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter rolesConverter = new JwtGrantedAuthoritiesConverter();
        rolesConverter.setAuthoritiesClaimName("roles");
        rolesConverter.setAuthorityPrefix("ROLE_");

        JwtGrantedAuthoritiesConverter permisosConverter = new JwtGrantedAuthoritiesConverter();
        permisosConverter.setAuthoritiesClaimName("permisos");
        permisosConverter.setAuthorityPrefix("PERMISO_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            java.util.Set<org.springframework.security.core.GrantedAuthority> authorities = new java.util.HashSet<>();
            authorities.addAll(rolesConverter.convert(jwt));
            authorities.addAll(permisosConverter.convert(jwt));

            List<String> rawPermisos = jwt.getClaimAsStringList("permisos");
            if (rawPermisos != null) {
                for (String p : rawPermisos) {
                    authorities.add(new org.springframework.security.core.authority.SimpleGrantedAuthority(p));
                    if (!p.startsWith("PERMISO_")) {
                        authorities.add(new org.springframework.security.core.authority.SimpleGrantedAuthority("PERMISO_" + p));
                    }
                }
            }

            List<String> rawRoles = jwt.getClaimAsStringList("roles");
            if (rawRoles != null) {
                for (String r : rawRoles) {
                    authorities.add(new org.springframework.security.core.authority.SimpleGrantedAuthority(r));
                    if (!r.startsWith("ROLE_")) {
                        authorities.add(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + r));
                    }
                }
            }

            return authorities;
        });
        return converter;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(AppProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.cors().allowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Tenant-Id", "X-Bitacora-Pase"));
        configuration.setExposedHeaders(List.of("Location", "X-ABC-Criterio", "X-ABC-Sin-Costo"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
