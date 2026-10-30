package bo.edu.uagrm.nexomrp.config.tenant;

import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcTenantConfig implements WebMvcConfigurer {

    private final TenantInterceptor tenantInterceptor;
    private final PlataformaAccesoInterceptor plataformaAccesoInterceptor;
    private final bo.edu.uagrm.nexomrp.saas.security.SuscripcionInterceptor suscripcionInterceptor;
    private final bo.edu.uagrm.nexomrp.saas.security.PlanModuleInterceptor planModuleInterceptor;
    private final bo.edu.uagrm.nexomrp.config.rate.RateLimitInterceptor rateLimitInterceptor;

    public WebMvcTenantConfig(
            TenantInterceptor tenantInterceptor,
            PlataformaAccesoInterceptor plataformaAccesoInterceptor,
            bo.edu.uagrm.nexomrp.saas.security.SuscripcionInterceptor suscripcionInterceptor,
            bo.edu.uagrm.nexomrp.saas.security.PlanModuleInterceptor planModuleInterceptor,
            bo.edu.uagrm.nexomrp.config.rate.RateLimitInterceptor rateLimitInterceptor) {
        this.tenantInterceptor = tenantInterceptor;
        this.plataformaAccesoInterceptor = plataformaAccesoInterceptor;
        this.suscripcionInterceptor = suscripcionInterceptor;
        this.planModuleInterceptor = planModuleInterceptor;
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    @Override
    public void addInterceptors(@NonNull InterceptorRegistry registry) {
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/**");
        registry.addInterceptor(tenantInterceptor)
                .addPathPatterns("/api/**");
        registry.addInterceptor(plataformaAccesoInterceptor)
                .addPathPatterns("/api/**");
        registry.addInterceptor(suscripcionInterceptor)
                .addPathPatterns("/api/**");
        registry.addInterceptor(planModuleInterceptor)
                .addPathPatterns("/api/**");
    }
}
