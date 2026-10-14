package bo.edu.uagrm.nexomrp.compras;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    Optional<Proveedor> findByIdAndEmpresaId(Long id, Long empresaId);

    List<Proveedor> findByEmpresaId(Long empresaId);

    boolean existsByEmpresaIdAndRazonSocialIgnoreCase(Long empresaId, String razonSocial);

    boolean existsByEmpresaIdAndRazonSocialIgnoreCaseAndIdNot(Long empresaId, String razonSocial, Long id);
}
