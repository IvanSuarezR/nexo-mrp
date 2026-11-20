package bo.edu.uagrm.nexomrp.ia;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SugerenciaParametroRepository extends JpaRepository<SugerenciaParametro, Long> {

    @Query("SELECT s FROM SugerenciaParametro s JOIN FETCH s.articulo a LEFT JOIN FETCH a.unidadMedida "
            + "WHERE s.estado = 'PENDIENTE' ORDER BY a.codigo")
    List<SugerenciaParametro> pendientes();

    @Query("SELECT s FROM SugerenciaParametro s WHERE s.estado = 'PENDIENTE' AND s.articulo.id = :articuloId")
    Optional<SugerenciaParametro> pendienteDe(@Param("articuloId") Long articuloId);
}
