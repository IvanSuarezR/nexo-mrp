package bo.edu.uagrm.nexomrp.compras;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    List<Proveedor> findByEmpresaIdOrderByRazonSocialAsc(Long empresaId);

    Optional<Proveedor> findByEmpresaIdAndId(Long empresaId, Long id);

    boolean existsByEmpresaIdAndRazonSocialIgnoreCase(Long empresaId, String razonSocial);

    boolean existsByEmpresaIdAndRazonSocialIgnoreCaseAndIdNot(Long empresaId, String razonSocial, Long id);
}
