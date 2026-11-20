package bo.edu.uagrm.nexomrp.inventory;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface RegistroRegularizacionLoteRepository extends JpaRepository<RegistroRegularizacionLote, Long> {

    Optional<RegistroRegularizacionLote> findByClaveIdempotencia(String claveIdempotencia);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RegistroRegularizacionLote r WHERE r.claveIdempotencia = :clave")
    Optional<RegistroRegularizacionLote> findByClaveForUpdate(@Param("clave") String clave);
}
