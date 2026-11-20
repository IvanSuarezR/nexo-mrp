package bo.edu.uagrm.nexomrp.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface ArticuloRepository extends JpaRepository<Articulo, Long> {

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT a FROM Articulo a WHERE a.id = :id")
    Optional<Articulo> findByIdForShare(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Articulo a WHERE a.id = :id")
    Optional<Articulo> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT a FROM Articulo a JOIN FETCH a.unidadMedida WHERE a.id = :id")
    Optional<Articulo> findWithUnidadById(@Param("id") Long id);

    @Query("SELECT a FROM Articulo a JOIN FETCH a.unidadMedida WHERE LOWER(a.codigo) = LOWER(:codigo)")
    Optional<Articulo> findWithUnidadByCodigoIgnoreCase(@Param("codigo") String codigo);

    @Query("SELECT a FROM Articulo a JOIN FETCH a.unidadMedida ORDER BY a.codigo")
    List<Articulo> findAllWithUnidad();

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    boolean existsByIdEmpresaAndCodigoIgnoreCase(Long idEmpresa, String codigo);

    boolean existsByIdEmpresaAndCodigoIgnoreCaseAndIdNot(Long idEmpresa, String codigo, Long id);

    @Query(value = "SELECT COUNT(*) FROM articulo WHERE id_empresa = :empresaId", nativeQuery = true)
    long countGlobalByEmpresaId(@Param("empresaId") Long empresaId);

    @Query("SELECT a FROM Articulo a WHERE a.activo = true AND a.abcManual = false "
            + "AND a.idEmpresa = :tenantId ORDER BY a.consumoAnual DESC")
    List<Articulo> findActivosForAbcRecalculation(@Param("tenantId") Long tenantId);
}
