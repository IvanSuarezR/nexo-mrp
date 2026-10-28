package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MensajeExcepcionMrpRepository extends JpaRepository<MensajeExcepcionMrp, Long> {

    @Query("SELECT e FROM MensajeExcepcionMrp e WHERE e.corrida.id = :corridaId "
            + "AND (:tipo IS NULL OR e.tipoExcepcion = :tipo) "
            + "AND (:severidad IS NULL OR e.severidad = :severidad) "
            + "ORDER BY e.fechaGeneracion ASC, e.id ASC")
    List<MensajeExcepcionMrp> findByCorridaIdAndFilters(
            @Param("corridaId") Long corridaId,
            @Param("tipo") String tipoExcepcion,
            @Param("severidad") SeveridadExcepcionMrp severidad);
}
