package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MrpMatrizPeriodoRepository extends JpaRepository<MrpMatrizPeriodo, Long> {

    @Query("SELECT m FROM MrpMatrizPeriodo m JOIN m.corrida c JOIN FETCH m.articulo a JOIN FETCH a.unidadMedida WHERE c.id = :corridaId ORDER BY a.id ASC, m.anio ASC, m.periodoSemana ASC")
    List<MrpMatrizPeriodo> findByCorridaIdWithArticulo(@Param("corridaId") Long corridaId);

    @Query("SELECT m FROM MrpMatrizPeriodo m JOIN m.corrida c JOIN FETCH m.articulo a JOIN FETCH a.unidadMedida WHERE c.id = :corridaId AND a.id = :articuloId ORDER BY m.anio ASC, m.periodoSemana ASC")
    List<MrpMatrizPeriodo> findByCorridaIdAndArticuloIdWithArticulo(@Param("corridaId") Long corridaId, @Param("articuloId") Long articuloId);
}
