package bo.edu.uagrm.nexomrp.security;

import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RolRepository extends JpaRepository<Rol, Long> {
    Optional<Rol> findByNombre(String nombre);

    Optional<Rol> findByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    @Query("SELECT DISTINCT r FROM Rol r LEFT JOIN FETCH r.permisos ORDER BY r.nombre")
    List<Rol> findAllWithPermisos();
}
