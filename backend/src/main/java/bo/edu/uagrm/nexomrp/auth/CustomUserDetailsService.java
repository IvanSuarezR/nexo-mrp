package bo.edu.uagrm.nexomrp.auth;

import java.util.HashSet;
import java.util.Set;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;
    private final PermisoRepository permisoRepository;

    public CustomUserDetailsService(UsuarioRepository usuarioRepository, PermisoRepository permisoRepository) {
        this.usuarioRepository = usuarioRepository;
        this.permisoRepository = permisoRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findWithRolesAndPermisosByEmailIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales inválidas"));

        Set<GrantedAuthority> authorities = new HashSet<>();

        boolean isAdmin = usuario.getRoles().stream()
                .anyMatch(rol -> "ADMINISTRADOR".equalsIgnoreCase(rol.getNombre()));

        for (Rol rol : usuario.getRoles()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + rol.getNombre()));
            authorities.add(new SimpleGrantedAuthority(rol.getNombre()));
            if (rol.getPermisos() != null) {
                for (Permiso permiso : rol.getPermisos()) {
                    authorities.add(new SimpleGrantedAuthority(permiso.getAuthorityName()));
                    authorities.add(new SimpleGrantedAuthority(permiso.getModulo() + "_" + permiso.getAccion()));
                }
            }
        }

        if (isAdmin) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"));
            authorities.add(new SimpleGrantedAuthority("ADMINISTRADOR"));
            for (Permiso permiso : permisoRepository.findAll()) {
                authorities.add(new SimpleGrantedAuthority(permiso.getAuthorityName()));
                authorities.add(new SimpleGrantedAuthority(permiso.getModulo() + "_" + permiso.getAccion()));
            }
        }

        return User.withUsername(usuario.getEmail())
                .password(usuario.getPasswordHash())
                .authorities(authorities)
                .disabled(!usuario.isActivo())
                .build();
    }
}
