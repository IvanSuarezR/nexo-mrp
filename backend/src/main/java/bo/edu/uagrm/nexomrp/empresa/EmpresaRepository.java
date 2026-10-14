package bo.edu.uagrm.nexomrp.empresa;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EmpresaRepository extends JpaRepository<Empresa, Long> {

    Optional<Empresa> findByCodigoEmpresa(String codigoEmpresa);

    Optional<Empresa> findByDominioSlug(String dominioSlug);
}
