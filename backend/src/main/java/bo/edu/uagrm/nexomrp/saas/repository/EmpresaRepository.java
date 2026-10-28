package bo.edu.uagrm.nexomrp.saas.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import bo.edu.uagrm.nexomrp.saas.model.Empresa;

@Repository
public interface EmpresaRepository extends JpaRepository<Empresa, Long> {

    Optional<Empresa> findByNit(String nit);

    boolean existsByNit(String nit);

    boolean existsByCodigoEmpresa(String codigoEmpresa);

    boolean existsByDominioSlug(String dominioSlug);

    Optional<Empresa> findByCodigoEmpresa(String codigoEmpresa);

    Optional<Empresa> findByDominioSlug(String dominioSlug);

    List<Empresa> findAllByActivoTrueOrderByIdAsc();
}
