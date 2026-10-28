package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MensajeExcepcionMrpRepository extends JpaRepository<MensajeExcepcionMrp, Long> {

    @Query("SELECT m FROM MensajeExcepcionMrp m JOIN m.corrida c "
            + "WHERE c.id = :corridaId AND c.empresaId = :empresaId "
            + "ORDER BY m.fechaGeneracion ASC")
    List<MensajeExcepcionMrp> findByCorridaIdOrderByFechaGeneracionAsc(
            @Param("corridaId") Long corridaId, @Param("empresaId") Long empresaId);
}
