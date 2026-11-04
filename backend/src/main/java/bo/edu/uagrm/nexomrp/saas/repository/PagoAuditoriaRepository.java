package bo.edu.uagrm.nexomrp.saas.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import bo.edu.uagrm.nexomrp.saas.model.PagoAuditoria;

@Repository
public interface PagoAuditoriaRepository extends JpaRepository<PagoAuditoria, Long> {

    List<PagoAuditoria> findTop300ByOrderByIdDesc();

    List<PagoAuditoria> findByIdEmpresaOrderByIdDesc(Long idEmpresa);
}
