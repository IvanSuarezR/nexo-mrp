package bo.edu.uagrm.nexomrp.compras;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ArticuloProveedorRepository extends JpaRepository<ArticuloProveedor, Long> {

    List<ArticuloProveedor> findByProveedorId(Long proveedorId);

    List<ArticuloProveedor> findByArticuloId(Long articuloId);

    Optional<ArticuloProveedor> findByIdAndProveedorId(Long id, Long proveedorId);

    boolean existsByArticuloIdAndProveedorId(Long articuloId, Long proveedorId);

    boolean existsByArticuloIdAndProveedorIdAndIdNot(Long articuloId, Long proveedorId, Long id);
}
