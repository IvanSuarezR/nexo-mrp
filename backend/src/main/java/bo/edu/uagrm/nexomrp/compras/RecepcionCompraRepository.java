package bo.edu.uagrm.nexomrp.compras;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RecepcionCompraRepository extends JpaRepository<RecepcionCompra, Long> {

    Optional<RecepcionCompra> findByOrdenCompraIdAndClaveIdempotencia(
            Long ordenCompraId, String claveIdempotencia);

    List<RecepcionCompra> findByOrdenCompraIdOrderByRecibidaEnAsc(Long ordenCompraId);
}
