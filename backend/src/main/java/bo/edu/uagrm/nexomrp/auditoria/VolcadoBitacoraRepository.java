package bo.edu.uagrm.nexomrp.auditoria;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface VolcadoBitacoraRepository extends JpaRepository<VolcadoBitacora, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM VolcadoBitacora v WHERE v.clave = :clave")
    Optional<VolcadoBitacora> bloquear(@Param("clave") String clave);
}
