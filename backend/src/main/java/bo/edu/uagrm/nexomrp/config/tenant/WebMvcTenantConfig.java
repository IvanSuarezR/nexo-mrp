package bo.edu.uagrm.nexomrp.config.tenant;

import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcTenantConfig implements WebMvcConfigurer {

    private final TenantInterceptor tenantInterceptor;
    private final bo.edu.uagrm.nexomrp.saas.security.SuscripcionInterceptor suscripcionInterceptor;

    public WebMvcTenantConfig(
            TenantInterceptor tenantInterceptor,
            bo.edu.uagrm.nexomrp.saas.security.SuscripcionInterceptor suscripcionInterceptor) {
        this.tenantInterceptor = tenantInterceptor;
        this.suscripcionInterceptor = suscripcionInterceptor;
    }

    @Override
    public void addInterceptors(@NonNull InterceptorRegistry registry) {
        registry.addInterceptor(tenantInterceptor)
                .addPathPatterns("/api/**");
        registry.addInterceptor(suscripcionInterceptor)
                .addPathPatterns("/api/**");
    }
}
