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
import bo.edu.uagrm.nexomrp.empresa.Empresa;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.Usuario;

@Service
public class JwtTokenService {

    private final JwtEncoder encoder;
    private final AppProperties properties;
    private final PermisoRepository permisoRepository;

    public JwtTokenService(JwtEncoder encoder, AppProperties properties, PermisoRepository permisoRepository) {
        this.encoder = encoder;
        this.properties = properties;
        this.permisoRepository = permisoRepository;
    }

    public IssuedToken issue(Usuario user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(properties.jwt().expiration());

        List<String> roleNames = new ArrayList<>();
        List<String> permissionNames = new ArrayList<>();

        boolean isAdmin = user.getRoles().stream()
                .anyMatch(rol -> "ADMINISTRADOR".equals(rol.getNombre()));

        for (Rol rol : user.getRoles()) {
            roleNames.add(rol.getNombre());
            if (rol.getPermisos() != null) {
                for (Permiso p : rol.getPermisos()) {
                    String permCode = "PERMISO_" + p.getModulo() + "_" + p.getAccion();
                    if (!permissionNames.contains(permCode)) {
                        permissionNames.add(permCode);
                    }
                }
            }
        }

        if (isAdmin) {
            for (Permiso permiso : permisoRepository.findAll()) {
                String permissionCode = "PERMISO_" + permiso.getModulo() + "_" + permiso.getAccion();
                if (!permissionNames.contains(permissionCode)) {
                    permissionNames.add(permissionCode);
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
                .claim("roles", roleNames)
                .claim("permisos", permissionNames);

        Long empresaId = user.getIdEmpresa() != null ? user.getIdEmpresa().getId() : user.getEmpresaId();
        if (empresaId == null && Empresa.defaultEmpresa() != null && Empresa.defaultEmpresa().getId() != null) {
            empresaId = Empresa.defaultEmpresa().getId();
        }
        if (empresaId != null) {
            claimsBuilder.claim("empresaId", empresaId);
            claimsBuilder.claim("idEmpresa", empresaId);
        }
        if (user.getTipoUsuario() != null) {
            claimsBuilder.claim("tipoUsuario", user.getTipoUsuario());
        }

        JwtClaimsSet claims = claimsBuilder.build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(value, expiresAt);
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }
}
