package bo.edu.uagrm.nexomrp.security;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    @Query("SELECT DISTINCT u FROM Usuario u LEFT JOIN FETCH u.roles r LEFT JOIN FETCH r.permisos WHERE LOWER(u.email) = LOWER(:email)")
    Optional<Usuario> findWithRolesAndPermisosByEmailIgnoreCase(@Param("email") String email);

    @Query("SELECT DISTINCT u FROM Usuario u LEFT JOIN FETCH u.roles WHERE u.id = :id")
    Optional<Usuario> findWithRolesById(@Param("id") Long id);

    @Query("SELECT DISTINCT u FROM Usuario u LEFT JOIN FETCH u.roles ORDER BY u.nombre, u.apellido")
    java.util.List<Usuario> findAllWithRoles();

    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndActivoTrue(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByIdEmpresaIdAndEmailIgnoreCase(Long empresaId, String email);

    boolean existsByIdEmpresaIdAndEmailIgnoreCaseAndIdNot(Long empresaId, String email, Long id);

    @Query("SELECT COUNT(DISTINCT u) FROM Usuario u JOIN u.roles r WHERE r.nombre = 'ADMINISTRADOR' AND u.activo = true AND u.id <> :excludeId")
    long countOtrosAdminsActivos(@Param("excludeId") Long excludeId);
}
