package bo.edu.uagrm.nexomrp.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticuloRepository extends JpaRepository<Articulo, Long> {

    @Query("SELECT a FROM Articulo a JOIN FETCH a.unidadMedida WHERE a.id = :id")
    Optional<Articulo> findWithUnidadById(@Param("id") Long id);

    @Query("SELECT a FROM Articulo a JOIN FETCH a.unidadMedida WHERE LOWER(a.codigo) = LOWER(:codigo)")
    Optional<Articulo> findWithUnidadByCodigoIgnoreCase(@Param("codigo") String codigo);

    @Query("SELECT a FROM Articulo a JOIN FETCH a.unidadMedida ORDER BY a.codigo")
    List<Articulo> findAllWithUnidad();

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    boolean existsByEmpresaIdAndCodigoIgnoreCase(Long empresaId, String codigo);

    boolean existsByEmpresaIdAndCodigoIgnoreCaseAndIdNot(Long empresaId, String codigo, Long id);

    @Query("SELECT COUNT(a) > 0 FROM Articulo a WHERE a.empresa.id = :idEmpresa AND UPPER(a.codigo) = UPPER(:codigo)")
    boolean existsByIdEmpresaAndCodigoIgnoreCase(@Param("idEmpresa") Long idEmpresa, @Param("codigo") String codigo);

    @Query("SELECT COUNT(a) > 0 FROM Articulo a WHERE a.empresa.id = :idEmpresa AND UPPER(a.codigo) = UPPER(:codigo) AND a.id <> :id")
    boolean existsByIdEmpresaAndCodigoIgnoreCaseAndIdNot(@Param("idEmpresa") Long idEmpresa, @Param("codigo") String codigo, @Param("id") Long id);

    @Query("SELECT a FROM Articulo a WHERE a.activo = true AND a.abcManual = false ORDER BY a.consumoAnual DESC")
    List<Articulo> findActivosForAbcRecalculation();
}
