package bo.edu.uagrm.nexomrp.reports;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface QbeConsultaGuardadaRepository extends JpaRepository<QbeConsultaGuardada, Long> {

    List<QbeConsultaGuardada> findAllByIdEmpresaOrderByFechaCreacionDesc(Long idEmpresa);

    Optional<QbeConsultaGuardada> findByIdAndIdEmpresa(Long id, Long idEmpresa);

    void deleteByIdAndIdEmpresa(Long id, Long idEmpresa);
}
