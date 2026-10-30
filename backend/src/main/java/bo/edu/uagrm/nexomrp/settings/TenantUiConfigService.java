package bo.edu.uagrm.nexomrp.settings;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.ConfigResponse;
import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.PublicConfigResponse;
import bo.edu.uagrm.nexomrp.settings.TenantUiConfigDtos.UpdateRequest;

@Service
@Transactional
public class TenantUiConfigService {

    private static final int MAX_LOGO_BYTES = 2 * 1024 * 1024;
    private static final String PNG = "image/png";
    private static final String JPEG = "image/jpeg";
    private static final String SVG = "image/svg+xml";
    private static final Pattern CSS_URL = Pattern.compile("(?i)url\\(\\s*['\"]?([^)'\"\\s]+)['\"]?\\s*\\)");

    private final TenantUiConfigRepository configRepository;
    private final EmpresaRepository empresaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ApplicationEventPublisher eventPublisher;

    public TenantUiConfigService(
            TenantUiConfigRepository configRepository,
            EmpresaRepository empresaRepository,
            UsuarioRepository usuarioRepository,
            ApplicationEventPublisher eventPublisher) {
        this.configRepository = configRepository;
        this.empresaRepository = empresaRepository;
        this.usuarioRepository = usuarioRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public ConfigResponse getCurrent() {
        if (TenantContext.isSuperAdmin() && TenantContext.getTenantId() == null) {
            // La consola de plataforma no pertenece a ninguna empresa: usa la apariencia por defecto.
            return defaultResponse();
        }
        Empresa empresa = currentEmpresa();
        return configRepository.findByIdEmpresa(empresa.getId())
                .map(this::toResponse)
                .orElseGet(() -> defaultResponse(empresa.getRazonSocial()));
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
        config.setMenuColapsado(normalizedMenuCollapsed(request.posicionMenu(), request.menuColapsado()));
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
        Empresa empresa = publicEmpresa(hostName).orElse(null);
        if (empresa == null) {
            return neutralPublicConfig();
        }
        return configRepository.findByIdEmpresa(empresa.getId())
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
        return configRepository.findByIdEmpresa(empresa.getId())
                .filter(config -> config.getLogo() != null)
                .map(config -> new LogoContent(config.getLogo(), config.getLogoMimeType()))
                .orElseThrow(() -> new NotFoundException("El tenant no tiene un logotipo personalizado."));
    }

    @Transactional(readOnly = true)
    public LogoContent getPublicLogo(String hostName) {
        Empresa empresa = publicEmpresa(hostName)
                .orElseThrow(() -> new NotFoundException("No existe configuración pública para este dominio."));
        return configRepository.findByIdEmpresa(empresa.getId())
                .filter(config -> config.getLogo() != null)
                .map(config -> new LogoContent(config.getLogo(), config.getLogoMimeType()))
                .orElseThrow(() -> new NotFoundException("El tenant no tiene un logotipo personalizado."));
    }

    private java.util.Optional<Empresa> publicEmpresa(String hostName) {
        return empresaRepository.findByDominioSlug(slugFromHost(hostName));
    }

    private PublicConfigResponse neutralPublicConfig() {
        return new PublicConfigResponse("#475569", "#334155", "#E2E8F0", "CLARO", "es", false, null);
    }

    private TenantUiConfig getOrCreateCurrent() {
        Empresa empresa = currentEmpresa();
        return configRepository.findByIdEmpresa(empresa.getId()).orElseGet(() -> {
            TenantUiConfig config = new TenantUiConfig();
            config.setIdEmpresa(empresa.getId());
            return config;
        });
    }

    private Empresa currentEmpresa() {
        Long empresaId = TenantContext.getTenantId();
        if (empresaId == null) {
            throw new AccessDeniedException("La personalización pertenece al espacio de trabajo de una empresa.");
        }
        return empresaRepository.findById(empresaId)
                .orElseThrow(() -> new NotFoundException("Empresa del tenant no encontrada."));
    }

    private void setAudit(TenantUiConfig config, Jwt jwt, String ip) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new AccessDeniedException("Se requiere una sesión autenticada para modificar la configuración.");
        }
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(jwt.getSubject())
                .orElseThrow(() -> new AccessDeniedException("Usuario autenticado no encontrado."));
        if (usuario.getEmpresaId() == null || !usuario.getEmpresaId().equals(config.getIdEmpresa())) {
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
                saved.getIdEmpresa(), user.getId(), user.getEmail(), operation, ip,
                saved.getActualizadoEn()));
        return toResponse(saved);
    }

    private ConfigResponse toResponse(TenantUiConfig config) {
        String user = config.getActualizadoPor() != null ? config.getActualizadoPor().getEmail() : null;
        return new ConfigResponse(
                config.getColorPrimario(), config.getColorSecundario(), config.getColorAcento(),
                config.getModoTema(), config.getIdiomaDefecto(), config.getPosicionMenu(),
                normalizedMenuCollapsed(config.getPosicionMenu(), config.isMenuColapsado()),
                config.getItemsMenu(), config.getLogo() != null,
                config.getLogo() != null ? "/api/tenant/ui-config/logo" : null,
                config.getActualizadoEn(), user,
                config.getIdEmpresa() == null ? null
                        : empresaRepository.findById(config.getIdEmpresa()).map(Empresa::getRazonSocial).orElse(null));
    }

    private ConfigResponse defaultResponse() {
        return defaultResponse(null);
    }

    /** Apariencia por defecto de una empresa que todavía no guardó su personalización. */
    private ConfigResponse defaultResponse(String nombreEmpresa) {
        return new ConfigResponse("#2563EB", "#0F172A", "#F59E0B", "CLARO", "es", "LATERAL",
                false, Map.of(), false, null, null, null, nombreEmpresa);
    }

    static String detectLogoType(byte[] bytes) {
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
        String text = new String(bytes, StandardCharsets.UTF_8).replaceFirst("^\\uFEFF", "").stripLeading();
        if (text.startsWith("<")) {
            validateSvg(bytes);
            return SVG;
        }
        throw new BadRequestException("Formato de logotipo inválido. Use PNG, JPG o SVG.");
    }

    static void validateSvg(byte[] bytes) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);

            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler() {
                @Override
                public void error(SAXParseException exception) throws SAXException {
                    throw exception;
                }

                @Override
                public void fatalError(SAXParseException exception) throws SAXException {
                    throw exception;
                }
            });
            org.w3c.dom.Document document = builder.parse(new java.io.ByteArrayInputStream(bytes));
            Element root = document.getDocumentElement();
            if (root == null || !"svg".equalsIgnoreCase(root.getLocalName() != null
                    ? root.getLocalName() : root.getTagName())) {
                throw new BadRequestException("El archivo XML no tiene un elemento raíz SVG.");
            }
            validateSvgNodes(document.getChildNodes());
        } catch (ParserConfigurationException | SAXException | java.io.IOException exception) {
            throw new BadRequestException("El SVG no es válido o contiene contenido no permitido.");
        }
    }

    private static void validateSvgNodes(NodeList nodes) {
        for (int index = 0; index < nodes.getLength(); index++) {
            Node node = nodes.item(index);
            if (node.getNodeType() == Node.PROCESSING_INSTRUCTION_NODE) {
                throw new BadRequestException("El SVG no puede incluir instrucciones de procesamiento.");
            }
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element element = (Element) node;
            String elementName = element.getLocalName() != null ? element.getLocalName() : element.getTagName();
            if ("script".equalsIgnoreCase(elementName) || "foreignObject".equalsIgnoreCase(elementName)) {
                throw new BadRequestException("El SVG contiene un elemento activo no permitido.");
            }

            NamedNodeMap attributes = element.getAttributes();
            for (int attributeIndex = 0; attributeIndex < attributes.getLength(); attributeIndex++) {
                Node attribute = attributes.item(attributeIndex);
                String name = attribute.getNodeName().toLowerCase(java.util.Locale.ROOT);
                String value = attribute.getNodeValue().trim();
                String normalizedValue = value.replaceAll("[\\p{Cntrl}\\s]", "")
                        .toLowerCase(java.util.Locale.ROOT);
                if (name.startsWith("on") || normalizedValue.contains("javascript:")
                        || normalizedValue.contains("data:") || name.equals("xml:base")) {
                    throw new BadRequestException("El SVG contiene un atributo o URI peligroso.");
                }
                if (name.equals("href") || name.endsWith(":href")) {
                    if (!value.startsWith("#") || value.length() < 2) {
                        throw new BadRequestException("El SVG solo puede usar referencias internas.");
                    }
                } else if (java.util.Set.of("src", "poster", "data", "action", "formaction", "srcset")
                        .contains(name)) {
                    if (!value.startsWith("#") || value.length() < 2) {
                        throw new BadRequestException("El SVG solo puede usar referencias internas.");
                    }
                }
                Matcher urlMatcher = CSS_URL.matcher(value);
                while (urlMatcher.find()) {
                    String reference = urlMatcher.group(1).trim();
                    if (!reference.startsWith("#") || reference.length() < 2) {
                        throw new BadRequestException("El SVG solo puede usar referencias internas.");
                    }
                }
                if (normalizedValue.contains("@import")) {
                    throw new BadRequestException("El SVG no puede importar recursos externos.");
                }
            }
            validateSvgNodes(element.getChildNodes());
        }
    }

    private String slugFromHost(String hostName) {
        if (hostName == null || hostName.isBlank()) {
            return "";
        }
        String host = hostName.toLowerCase(java.util.Locale.ROOT).replaceFirst(":\\d+$", "");
        int firstDot = host.indexOf('.');
        return firstDot > 0 ? host.substring(0, firstDot) : host;
    }

    private void validateContrast(String primary, String secondary, String accent) {
        if (!hasReadableForeground(primary) || !hasReadableForeground(secondary) || !hasReadableForeground(accent)) {
            throw new BadRequestException("Cada color debe permitir texto legible con contraste mínimo WCAG AA.");
        }
    }

    static boolean hasReadableForeground(String hexColor) {
        String foreground = contrastText(hexColor);
        return contrastRatio(hexColor, foreground) >= 4.5;
    }

    static boolean normalizedMenuCollapsed(String menuPosition, boolean collapsed) {
        return !"SUPERIOR".equals(menuPosition) && collapsed;
    }

    static String contrastText(String hexColor) {
        double blackContrast = contrastRatio(hexColor, "#000000");
        double whiteContrast = contrastRatio(hexColor, "#FFFFFF");
        return blackContrast >= whiteContrast ? "#000000" : "#FFFFFF";
    }

    static double contrastRatio(String background, String foreground) {
        if (background == null || foreground == null
                || !background.matches("^#[0-9A-Fa-f]{6}$")
                || !foreground.matches("^#[0-9A-Fa-f]{6}$")) {
            return 0;
        }
        double backgroundLuminance = luminance(background);
        double foregroundLuminance = luminance(foreground);
        return (Math.max(backgroundLuminance, foregroundLuminance) + 0.05)
                / (Math.min(backgroundLuminance, foregroundLuminance) + 0.05);
    }

    private static double luminance(String hexColor) {
        int red = Integer.parseInt(hexColor.substring(1, 3), 16);
        int green = Integer.parseInt(hexColor.substring(3, 5), 16);
        int blue = Integer.parseInt(hexColor.substring(5, 7), 16);
        return 0.2126 * linearize(red / 255.0)
                + 0.7152 * linearize(green / 255.0)
                + 0.0722 * linearize(blue / 255.0);
    }

    private static double linearize(double channel) {
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    public record LogoContent(byte[] bytes, String contentType) {
    }
}