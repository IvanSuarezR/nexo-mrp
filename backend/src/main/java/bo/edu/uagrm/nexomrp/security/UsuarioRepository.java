package bo.edu.uagrm.nexomrp.security;

import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /** Búsqueda global intencional para autenticar antes de conocer el tenant del usuario. */
    @Query("SELECT DISTINCT u FROM Usuario u LEFT JOIN FETCH u.roles r LEFT JOIN FETCH r.permisos WHERE LOWER(u.email) = LOWER(:email)")
    Optional<Usuario> findForAuthenticationByEmail(@Param("email") String email);

    @Query("SELECT DISTINCT u FROM Usuario u LEFT JOIN FETCH u.roles WHERE u.id = :id")
    Optional<Usuario> findGlobalByIdForSuperAdmin(@Param("id") Long id);

    long countByRolesId(Long rolId);

    @Query("SELECT DISTINCT u FROM Usuario u LEFT JOIN FETCH u.roles ORDER BY u.nombre, u.apellido")
    java.util.List<Usuario> findAllWithRoles();

    /** Cuentas del nivel plataforma (HU-49): las únicas que administra el SUPER_ADMIN. */
    @Query("SELECT DISTINCT u FROM Usuario u LEFT JOIN FETCH u.roles "
            + "WHERE u.tipoUsuario = 'SUPER_ADMIN' ORDER BY u.nombre, u.apellido")
    java.util.List<Usuario> findCuentasPlataforma();

    @Query("SELECT COUNT(u) FROM Usuario u "
            + "WHERE u.tipoUsuario = 'SUPER_ADMIN' AND u.activo = true AND u.id <> :excludeId")
    long countOtrosSuperAdminsActivos(@Param("excludeId") Long excludeId);

    @Query("SELECT DISTINCT u FROM Usuario u LEFT JOIN FETCH u.roles "
            + "WHERE u.empresaId = :idEmpresa ORDER BY u.nombre, u.apellido")
    java.util.List<Usuario> findAllWithRolesByIdEmpresa(@Param("idEmpresa") Long idEmpresa);

    @EntityGraph(attributePaths = "roles")
    java.util.List<Usuario> findAllByEmpresaIdOrderByNombreAscApellidoAsc(Long empresaId);

    @EntityGraph(attributePaths = "roles")
    Optional<Usuario> findByIdAndEmpresaId(Long id, Long empresaId);

    Optional<Usuario> findByEmailIgnoreCase(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM Usuario u WHERE LOWER(u.email) = LOWER(:email)")
    Optional<Usuario> findByEmailIgnoreCaseParaRecuperacion(@Param("email") String email);

    @Query("SELECT u.tokenVersion FROM Usuario u WHERE LOWER(u.email) = LOWER(:email) AND u.activo = true")
    Optional<Integer> findTokenVersionActivoPorEmail(@Param("email") String email);

    boolean existsByEmailAndEmpresaId(String email, Long empresaId);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndActivoTrue(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("""
            SELECT COUNT(DISTINCT u)
            FROM Usuario u JOIN u.roles r
            WHERE r.nombre = 'ADMINISTRADOR'
              AND u.activo = true
              AND u.id <> :excludeId
              AND ((:empresaId IS NULL AND u.empresaId IS NULL) OR u.empresaId = :empresaId)
            """)
    long countOtrosAdminsActivos(@Param("excludeId") Long excludeId, @Param("empresaId") Long empresaId);

    long countByEmpresaId(Long empresaId);

    @Query("""
            SELECT DISTINCT u
            FROM Usuario u JOIN u.roles r
            WHERE u.empresaId = :empresaId
              AND r.nombre = 'ADMINISTRADOR'
            ORDER BY u.id
            """)
    List<Usuario> findAdministradoresByEmpresaId(
            @Param("empresaId") Long empresaId,
            Pageable pageable);
}
