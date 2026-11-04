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

    Optional<MrpCorrida> findFirstByEmpresaIdAndEstadoAndTipoOrderByFechaEjecucionDesc(Long empresaId, EstadoCorrida estado,
            TipoCorrida tipo);

    /** La corrida vigente: la última oficial. Una simulación solo cuenta si no hay otra cosa. */
    default Optional<MrpCorrida> corridaVigente(Long empresaId) {
        return findFirstByEmpresaIdAndEstadoAndTipoOrderByFechaEjecucionDesc(empresaId, EstadoCorrida.COMPLETADA, TipoCorrida.OFICIAL)
                .or(() -> findFirstByEmpresaIdAndEstadoOrderByFechaEjecucionDesc(empresaId, EstadoCorrida.COMPLETADA));
    }
}
