package bo.edu.uagrm.nexomrp.settings;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.empresa.Empresa;
import bo.edu.uagrm.nexomrp.empresa.EmpresaRepository;
import bo.edu.uagrm.nexomrp.security.TenantContext;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.ConfigResponse;
import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.MenuPreference;
import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.PublicConfigResponse;
import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.UpdateRequest;

@Service
@Transactional
public class TenantUiConfigService {

    private static final int MAX_LOGO_BYTES = 2 * 1024 * 1024;
    private static final String PNG = "image/png";
    private static final String JPEG = "image/jpeg";
    private static final String SVG = "image/svg+xml";

    private final TenantUiConfigRepository configRepository;
    private final EmpresaRepository empresaRepository;
    private final UsuarioRepository usuarioRepository;
    private final TenantContext tenantContext;
    private final ApplicationEventPublisher eventPublisher;

    public TenantUiConfigService(
            TenantUiConfigRepository configRepository,
            EmpresaRepository empresaRepository,
            UsuarioRepository usuarioRepository,
            TenantContext tenantContext,
            ApplicationEventPublisher eventPublisher) {
        this.configRepository = configRepository;
        this.empresaRepository = empresaRepository;
        this.usuarioRepository = usuarioRepository;
        this.tenantContext = tenantContext;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public ConfigResponse getCurrent(Jwt jwt) {
        Empresa empresa = currentEmpresa();
        return configRepository.findByEmpresaId(empresa.getId())
                .map(this::toResponse)
                .orElseGet(() -> defaultResponse(null));
    }

    public ConfigResponse updateCurrent(UpdateRequest request, Jwt jwt, String ip) {
        validateContrast(request.colorPrimario(), request.colorSecundario(), request.colorAcento());
        TenantUiConfig config = getOrCreateCurrent();
        config.setColorPrimario(request.colorPrimario().toUpperCase());
        config.setColorSecundario(request.colorSecundario().toUpperCase());
        config.setColorAcento(request.colorAcento().toUpperCase());
        config.setModoTema(request.modoTema());
        config.setIdiomaDefecto(request.idiomaDefecto());
        config.setPosicionMenu(request.posicionMenu());
        config.setMenuColapsado(request.menuColapsado());
        config.setItemsMenu(new HashMap<>(request.itemsMenu()));
        return saveAndAudit(config, jwt, ip, "ACTUALIZAR_CONFIGURACION");
    }

    public ConfigResponse uploadLogo(MultipartFile file, Jwt jwt, String ip) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Debe seleccionar un archivo de logotipo.");
        }
        if (file.getSize() > MAX_LOGO_BYTES) {
            throw new BadRequestException("El logotipo no puede superar los 2 MB.");
        }

        byte[] content;
        try {
            content = file.getBytes();
        } catch (java.io.IOException exception) {
            throw new BadRequestException("No se pudo leer el archivo de logotipo.");
        }
        String mimeType = detectLogoType(content);

        TenantUiConfig config = getOrCreateCurrent();
        config.setLogo(content);
        config.setLogoMimeType(mimeType);
        return saveAndAudit(config, jwt, ip, "SUBIR_LOGO");
    }

    public ConfigResponse resetLogo(Jwt jwt, String ip) {
        TenantUiConfig config = getOrCreateCurrent();
        config.setLogo(null);
        config.setLogoMimeType(null);
        return saveAndAudit(config, jwt, ip, "RESTABLECER_LOGO");
    }

    public ConfigResponse resetCurrent(Jwt jwt, String ip) {
        TenantUiConfig config = getOrCreateCurrent();
        config.setColorPrimario("#2563EB");
        config.setColorSecundario("#0F172A");
        config.setColorAcento("#F59E0B");
        config.setModoTema("CLARO");
        config.setIdiomaDefecto("es");
        config.setPosicionMenu("LATERAL");
        config.setMenuColapsado(false);
        config.setItemsMenu(new HashMap<>());
        config.setLogo(null);
        config.setLogoMimeType(null);
        return saveAndAudit(config, jwt, ip, "RESTABLECER_CONFIGURACION");
    }

    @Transactional(readOnly = true)
    public PublicConfigResponse getPublicByHost(String hostName) {
        String slug = slugFromHost(hostName);
        Empresa empresa = empresaRepository.findByDominioSlug(slug)
                .or(() -> empresaRepository.findByDominioSlug("demo"))
                .orElseThrow(() -> new NotFoundException("No existe configuración pública para este dominio."));
        return configRepository.findByEmpresaId(empresa.getId())
                .map(config -> new PublicConfigResponse(
                        config.getColorPrimario(), config.getColorSecundario(), config.getColorAcento(),
                        config.getModoTema(), config.getIdiomaDefecto(), config.getLogo() != null,
                        config.getLogo() != null ? "/api/public/tenant-ui-config/logo" : null))
                .orElseGet(() -> new PublicConfigResponse(
                        "#2563EB", "#0F172A", "#F59E0B", "CLARO", "es", false, null));
    }

    @Transactional(readOnly = true)
    public LogoContent getCurrentLogo() {
        Empresa empresa = currentEmpresa();
        return configRepository.findByEmpresaId(empresa.getId())
                .filter(config -> config.getLogo() != null)
                .map(config -> new LogoContent(config.getLogo(), config.getLogoMimeType()))
                .orElseThrow(() -> new NotFoundException("El tenant no tiene un logotipo personalizado."));
    }

    @Transactional(readOnly = true)
    public LogoContent getPublicLogo(String hostName) {
        String slug = slugFromHost(hostName);
        Empresa empresa = empresaRepository.findByDominioSlug(slug)
                .or(() -> empresaRepository.findByDominioSlug("demo"))
                .orElseThrow(() -> new NotFoundException("No existe configuración pública para este dominio."));
        return configRepository.findByEmpresaId(empresa.getId())
                .filter(config -> config.getLogo() != null)
                .map(config -> new LogoContent(config.getLogo(), config.getLogoMimeType()))
                .orElseThrow(() -> new NotFoundException("El tenant no tiene un logotipo personalizado."));
    }

    private TenantUiConfig getOrCreateCurrent() {
        Empresa empresa = currentEmpresa();
        return configRepository.findByEmpresaId(empresa.getId()).orElseGet(() -> {
            TenantUiConfig config = new TenantUiConfig();
            config.setEmpresa(empresa);
            return config;
        });
    }

    private Empresa currentEmpresa() {
        tenantContext.requireTenantAccess();
        Long empresaId = tenantContext.getCurrentEmpresaId();
        return empresaRepository.findById(empresaId)
                .orElseThrow(() -> new NotFoundException("Empresa del tenant no encontrada."));
    }

    private void setAudit(TenantUiConfig config, Jwt jwt, String ip) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new AccessDeniedException("Se requiere una sesión autenticada para modificar la configuración.");
        }
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(jwt.getSubject())
                .orElseThrow(() -> new AccessDeniedException("Usuario autenticado no encontrado."));
        if (usuario.getIdEmpresa() == null
                || !usuario.getIdEmpresa().getId().equals(config.getEmpresa().getId())) {
            throw new AccessDeniedException("El usuario no pertenece al tenant de la configuración.");
        }
        config.setActualizadoPor(usuario);
        config.setActualizadoIp(ip);
    }

    private ConfigResponse saveAndAudit(TenantUiConfig config, Jwt jwt, String ip, String operation) {
        setAudit(config, jwt, ip);
        TenantUiConfig saved = configRepository.save(config);
        Usuario user = saved.getActualizadoPor();
        eventPublisher.publishEvent(new TenantUiConfigAuditEvent(
                saved.getEmpresa().getId(), user.getId(), user.getEmail(), operation, ip,
                saved.getActualizadoEn()));
        return toResponse(saved);
    }

    private ConfigResponse toResponse(TenantUiConfig config) {
        String user = config.getActualizadoPor() != null ? config.getActualizadoPor().getEmail() : null;
        return new ConfigResponse(
                config.getColorPrimario(), config.getColorSecundario(), config.getColorAcento(),
                config.getModoTema(), config.getIdiomaDefecto(), config.getPosicionMenu(),
                config.isMenuColapsado(), config.getItemsMenu(), config.getLogo() != null,
                config.getLogo() != null ? "/api/tenant/ui-config/logo" : null,
                config.getActualizadoEn(), user);
    }

    private ConfigResponse defaultResponse(TenantUiConfig ignored) {
        return new ConfigResponse("#2563EB", "#0F172A", "#F59E0B", "CLARO", "es", "LATERAL",
                false, Map.of(), false, null, null, null);
    }

    private String detectLogoType(byte[] bytes) {
        if (bytes.length >= 8
                && (bytes[0] & 0xff) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4e
                && bytes[3] == 0x47 && bytes[4] == 0x0d && bytes[5] == 0x0a
                && bytes[6] == 0x1a && bytes[7] == 0x0a) {
            return PNG;
        }
        if (bytes.length >= 3 && (bytes[0] & 0xff) == 0xff
                && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff) {
            return JPEG;
        }
        String text = new String(bytes, StandardCharsets.UTF_8).stripLeading();
        if (text.startsWith("<svg") || (text.startsWith("<?xml") && text.contains("<svg"))) {
            return SVG;
        }
        throw new BadRequestException("Formato de logotipo inválido. Use PNG, JPG o SVG.");
    }

    private String slugFromHost(String hostName) {
        if (hostName == null || hostName.isBlank() || "localhost".equalsIgnoreCase(hostName)) {
            return "demo";
        }
        String host = hostName.toLowerCase().replaceFirst(":\\d+$", "");
        int firstDot = host.indexOf('.');
        return firstDot > 0 ? host.substring(0, firstDot) : host;
    }

    private void validateContrast(String primary, String secondary, String accent) {
        if (!hasReadableForeground(primary) || !hasReadableForeground(secondary) || !hasReadableForeground(accent)) {
            throw new BadRequestException("Cada color debe permitir texto legible con contraste mínimo WCAG AA.");
        }
    }

    private boolean hasReadableForeground(String hexColor) {
        double luminance = luminance(hexColor);
        double contrastWithBlack = (luminance + 0.05) / 0.05;
        double contrastWithWhite = 1.05 / (luminance + 0.05);
        return Math.max(contrastWithBlack, contrastWithWhite) >= 4.5;
    }

    private double luminance(String hexColor) {
        int red = Integer.parseInt(hexColor.substring(1, 3), 16);
        int green = Integer.parseInt(hexColor.substring(3, 5), 16);
        int blue = Integer.parseInt(hexColor.substring(5, 7), 16);
        return 0.2126 * linearize(red / 255.0)
                + 0.7152 * linearize(green / 255.0)
                + 0.0722 * linearize(blue / 255.0);
    }

    private double linearize(double channel) {
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    public record LogoContent(byte[] bytes, String contentType) {
    }
}