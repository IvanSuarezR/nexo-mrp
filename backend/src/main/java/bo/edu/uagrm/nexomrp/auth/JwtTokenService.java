package bo.edu.uagrm.nexomrp.auth;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import bo.edu.uagrm.nexomrp.config.AppProperties;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.Usuario;

@Service
public class JwtTokenService {

    private final JwtEncoder encoder;
    private final AppProperties properties;
    private final PermisoRepository permisoRepository;
    private final bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository suscripcionEmpresaRepository;

    public JwtTokenService(
            JwtEncoder encoder,
            AppProperties properties,
            PermisoRepository permisoRepository,
            bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository suscripcionEmpresaRepository) {
        this.encoder = encoder;
        this.properties = properties;
        this.permisoRepository = permisoRepository;
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
    }

    public IssuedToken issue(Usuario user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(properties.jwt().expiration());

        List<String> roleNames = new ArrayList<>();
        List<String> permissionNames = new ArrayList<>();
        List<String> modulosHabilitados = new ArrayList<>();

        if (user.getEmpresaId() != null) {
            suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(user.getEmpresaId())
                    .map(bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa::getPlan)
                    .ifPresent(plan -> {
                        if (plan.getModulos() != null) {
                            modulosHabilitados.addAll(plan.getModulos().stream().sorted().toList());
                        }
                    });
        }

        boolean isAdmin = user.getRoles().stream()
                .anyMatch(rol -> "ADMINISTRADOR".equals(rol.getNombre()));

        for (Rol rol : user.getRoles()) {
            roleNames.add(rol.getNombre());
            if (rol.getPermisos() != null) {
                for (Permiso p : rol.getPermisos()) {
                    String permCode = p.getModulo() + "_" + p.getAccion();
                    if (!permissionNames.contains(permCode)) {
                        permissionNames.add(permCode);
                    }
                }
            }
        }

        if (isAdmin) {
            for (Permiso permiso : permisoRepository.findAll()) {
                if (user.getEmpresaId() == null || isPermisoPermitidoPorPlan(permiso.getModulo(), modulosHabilitados)) {
                    String permissionCode = permiso.getModulo() + "_" + permiso.getAccion();
                    if (!permissionNames.contains(permissionCode)) {
                        permissionNames.add(permissionCode);
                    }
                }
            }
        }

        JwtClaimsSet.Builder claimsBuilder = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer(properties.jwt().issuer())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(user.getEmail())
                .claim("name", user.getFullName())
                .claim("userId", user.getId())
                .claim("roles", roleNames)
                .claim("permisos", permissionNames)
                .claim("modulos", modulosHabilitados)
                .claim("tokenVersion", user.getTokenVersion());

        if (user.getEmpresaId() != null) {
            claimsBuilder.claim("empresaId", user.getEmpresaId());
        }
        if (user.getTipoUsuario() != null) {
            claimsBuilder.claim("tipoUsuario", user.getTipoUsuario());
        }

        JwtClaimsSet claims = claimsBuilder.build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(value, expiresAt);
    }

    private boolean isPermisoPermitidoPorPlan(String permisoModulo, List<String> modulosPlan) {
        if (modulosPlan == null || modulosPlan.isEmpty()) {
            return false;
        }
        return switch (permisoModulo) {
            case "SEGURIDAD", "PARAMETROS_SISTEMA", "ARTICULOS" -> modulosPlan.contains("CATALOGO");
            case "ALMACENES", "INVENTARIO" -> modulosPlan.contains("INVENTARIOS");
            case "BOM" -> modulosPlan.contains("PRODUCCION_BASICA");
            case "PEDIDOS" -> modulosPlan.contains("DEMANDA_PEDIDOS");
            case "MPS" -> modulosPlan.contains("MPS");
            case "MRP" -> modulosPlan.contains("MOTOR_MRP");
            case "PROVEEDORES" -> modulosPlan.contains("PROVEEDORES");
            case "REPORTES" -> modulosPlan.contains("REPORTES");
            case "NOTIFICACIONES" -> modulosPlan.contains("NOTIFICACIONES");
            case "REPORTES_IA" -> modulosPlan.contains("REPORTES_IA");
            default -> true;
        };
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }
}
