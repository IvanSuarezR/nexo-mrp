package bo.edu.uagrm.nexomrp.inventory;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UbicacionRepository extends JpaRepository<Ubicacion, Long> {
    List<Ubicacion> findByAlmacenId(Long almacenId);
    boolean existsByAlmacenIdAndNombreIgnoreCase(Long almacenId, String nombre);
    boolean existsByAlmacenIdAndNombreIgnoreCaseAndIdNot(Long almacenId, String nombre, Long id);
}
