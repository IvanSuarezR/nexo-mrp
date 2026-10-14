package bo.edu.uagrm.nexomrp.security;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PermisoRepository extends JpaRepository<Permiso, Long> {
    Optional<Permiso> findByModuloAndAccion(String modulo, String accion);
}
