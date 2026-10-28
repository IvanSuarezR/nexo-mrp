package bo.edu.uagrm.nexomrp.catalog;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParametroPlanificacionRepository extends JpaRepository<ParametroPlanificacion, Long> {
    @Query("SELECT p FROM ParametroPlanificacion p JOIN FETCH p.articulo a JOIN FETCH a.unidadMedida WHERE a.id = :articuloId")
    Optional<ParametroPlanificacion> findWithArticuloByArticuloId(@Param("articuloId") Long articuloId);

    @Query("SELECT p FROM ParametroPlanificacion p JOIN FETCH p.articulo a LEFT JOIN FETCH a.unidadMedida")
    java.util.List<ParametroPlanificacion> findAllWithArticulo();

    @Query("SELECT p FROM ParametroPlanificacion p JOIN FETCH p.articulo a LEFT JOIN FETCH a.unidadMedida WHERE p.idEmpresa = :empresaId")
    java.util.List<ParametroPlanificacion> findAllByEmpresaIdWithArticulo(@Param("empresaId") Long empresaId);
}
