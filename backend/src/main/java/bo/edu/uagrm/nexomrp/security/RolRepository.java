package bo.edu.uagrm.nexomrp.security;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RolRepository extends JpaRepository<Rol, Long> {

    Optional<Rol> findByNombre(String nombre);

    Optional<Rol> findByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    Optional<Rol> findByNombreIgnoreCaseAndEmpresaId(String nombre, Long empresaId);

    boolean existsByNombreIgnoreCaseAndEmpresaIdAndIdNot(String nombre, Long empresaId, Long id);

    @Query("SELECT DISTINCT r FROM Rol r LEFT JOIN FETCH r.permisos ORDER BY r.nombre")
    List<Rol> findAllWithPermisos();

    /**
     * Devuelve los roles de sistema (id_empresa IS NULL) más los roles personalizados
     * de la empresa indicada. Usado por GET /api/roles para un ADMINISTRADOR de tenant.
     */
    @Query("""
            SELECT DISTINCT r FROM Rol r LEFT JOIN FETCH r.permisos
            WHERE r.empresaId IS NULL OR r.empresaId = :empresaId
            ORDER BY r.nombre
            """)
    List<Rol> findSistemaYEmpresa(@Param("empresaId") Long empresaId);

    @Query("SELECT DISTINCT r FROM Rol r LEFT JOIN FETCH r.permisos WHERE r.nombre = :nombre")
    Optional<Rol> findWithPermisosByNombre(@Param("nombre") String nombre);
}
