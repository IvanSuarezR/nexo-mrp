package bo.edu.uagrm.nexomrp.ia;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AnomaliaDetectadaRepository extends JpaRepository<AnomaliaDetectada, Long> {

    boolean existsByClave(String clave);

    @Query("SELECT a FROM AnomaliaDetectada a ORDER BY a.revisada, a.periodo DESC, a.id DESC")
    List<AnomaliaDetectada> recientes();
}
