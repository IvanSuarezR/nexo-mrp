package bo.edu.uagrm.nexomrp.auditoria;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface CadenaAuditoriaRepository extends JpaRepository<CadenaAuditoria, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CadenaAuditoria c WHERE c.clave = :clave")
    Optional<CadenaAuditoria> bloquear(@Param("clave") String clave);
}
