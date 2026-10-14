package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MensajeExcepcionMrpRepository extends JpaRepository<MensajeExcepcionMrp, Long> {

    List<MensajeExcepcionMrp> findByCorridaIdOrderByFechaGeneracionAsc(Long corridaId);
}
