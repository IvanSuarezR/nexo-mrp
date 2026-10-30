package bo.edu.uagrm.nexomrp.settings;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.ConfigResponse;
import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.PublicConfigResponse;
import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.UpdateRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
public class TenantUiConfigController {

    /** El Admin y los roles propios con el permiso de personalizar la empresa. */
    static final String PUEDE_PERSONALIZAR =
            "hasRole('ADMINISTRADOR') or hasAuthority('PERMISO_PERSONALIZACION_EDITAR')";

    private final TenantUiConfigService configService;

    public TenantUiConfigController(TenantUiConfigService configService) {
        this.configService = configService;
    }

    @GetMapping("/api/tenant/ui-config")
    public ConfigResponse getCurrent() {
        return configService.getCurrent();
    }

    @PutMapping("/api/tenant/ui-config")
    @PreAuthorize(PUEDE_PERSONALIZAR)
    public ConfigResponse update(
            @Valid @RequestBody UpdateRequest request,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest httpRequest) {
        return configService.updateCurrent(request, jwt, httpRequest.getRemoteAddr());
    }

    @PostMapping("/api/tenant/ui-config/logo")
    @PreAuthorize(PUEDE_PERSONALIZAR)
    public ConfigResponse uploadLogo(
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest httpRequest) {
        return configService.uploadLogo(file, jwt, httpRequest.getRemoteAddr());
    }

    @DeleteMapping("/api/tenant/ui-config/logo")
    @PreAuthorize(PUEDE_PERSONALIZAR)
    public ConfigResponse resetLogo(@AuthenticationPrincipal Jwt jwt, HttpServletRequest httpRequest) {
        return configService.resetLogo(jwt, httpRequest.getRemoteAddr());
    }

    @PostMapping("/api/tenant/ui-config/reset")
    @PreAuthorize(PUEDE_PERSONALIZAR)
    public ConfigResponse reset(@AuthenticationPrincipal Jwt jwt, HttpServletRequest httpRequest) {
        return configService.resetCurrent(jwt, httpRequest.getRemoteAddr());
    }

    @GetMapping("/api/tenant/ui-config/logo")
    public ResponseEntity<byte[]> getLogo() {
        return logoResponse(configService.getCurrentLogo());
    }

    @GetMapping("/api/public/tenant-ui-config")
    public PublicConfigResponse getPublic(HttpServletRequest request) {
        return configService.getPublicByHost(request.getServerName());
    }

    @GetMapping("/api/public/tenant-ui-config/logo")
    public ResponseEntity<byte[]> getPublicLogo(HttpServletRequest request) {
        return logoResponse(configService.getPublicLogo(request.getServerName()));
    }

    private ResponseEntity<byte[]> logoResponse(TenantUiConfigService.LogoContent logo) {
        MediaType mediaType = MediaType.parseMediaType(logo.contentType());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentLength(logo.bytes().length);
        headers.setCacheControl(CacheControl.noCache().cachePrivate());
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; sandbox");
        return new ResponseEntity<>(logo.bytes(), headers, HttpStatus.OK);
    }
}