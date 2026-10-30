package bo.edu.uagrm.nexomrp.auditoria;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RegistroAuditoriaRepository
        extends JpaRepository<RegistroAuditoria, Long>, JpaSpecificationExecutor<RegistroAuditoria> {

    /** Tramo de una cadena en orden, para verificarla por lotes. */
    @Query("SELECT r FROM RegistroAuditoria r WHERE "
            + "((:idEmpresa IS NULL AND r.idEmpresa IS NULL) OR r.idEmpresa = :idEmpresa) "
            + "AND r.id > :desdeId ORDER BY r.id")
    List<RegistroAuditoria> tramoDeCadena(
            @Param("idEmpresa") Long idEmpresa, @Param("desdeId") long desdeId, Pageable pagina);
}
