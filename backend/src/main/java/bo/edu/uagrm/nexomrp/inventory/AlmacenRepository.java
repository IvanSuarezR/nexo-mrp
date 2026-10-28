package bo.edu.uagrm.nexomrp.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface AlmacenRepository extends JpaRepository<Almacen, Long> {
    boolean existsByNombreIgnoreCase(String nombre);
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
    List<Almacen> findAllByIdEmpresaAndIdIn(Long empresaId, Collection<Long> ids);
    List<Almacen> findAllByIdIn(Collection<Long> ids);
}
