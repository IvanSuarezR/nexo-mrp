package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MrpCorridaRepository extends JpaRepository<MrpCorrida, Long> {

    List<MrpCorrida> findByEmpresaIdOrderByFechaEjecucionDesc(Long empresaId);

    Optional<MrpCorrida> findByIdAndEmpresaId(Long id, Long empresaId);

    Optional<MrpCorrida> findFirstByEmpresaIdAndEstadoOrderByFechaEjecucionDesc(Long empresaId, EstadoCorrida estado);
}
