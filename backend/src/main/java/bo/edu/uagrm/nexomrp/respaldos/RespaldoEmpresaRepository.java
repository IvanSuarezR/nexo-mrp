package bo.edu.uagrm.nexomrp.respaldos;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RespaldoEmpresaRepository extends JpaRepository<RespaldoEmpresa, Long> {

    List<RespaldoEmpresa> findByIdEmpresaOrderByCreadoEnDesc(Long idEmpresa);

    Optional<RespaldoEmpresa> findByIdAndIdEmpresa(Long id, Long idEmpresa);

    List<RespaldoEmpresa> findByIdEmpresaAndTipoOrderByCreadoEnDesc(Long idEmpresa, String tipo);
}
