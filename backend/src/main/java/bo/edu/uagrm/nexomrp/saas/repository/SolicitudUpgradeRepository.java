package bo.edu.uagrm.nexomrp.saas.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import bo.edu.uagrm.nexomrp.saas.model.SolicitudUpgrade;

@Repository
public interface SolicitudUpgradeRepository extends JpaRepository<SolicitudUpgrade, Long> {

    Optional<SolicitudUpgrade> findFirstByIdEmpresaAndEstadoOrderByIdDesc(Long idEmpresa, String estado);

    List<SolicitudUpgrade> findByIdEmpresaOrderByIdDesc(Long idEmpresa);

    boolean existsByReferenciaPago(String referenciaPago);
}
