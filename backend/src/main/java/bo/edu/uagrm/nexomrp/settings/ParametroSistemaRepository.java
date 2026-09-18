package bo.edu.uagrm.nexomrp.settings;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ParametroSistemaRepository extends JpaRepository<ParametroSistema, Long> {
    @Query("SELECT p FROM ParametroSistema p ORDER BY p.id ASC")
    java.util.List<ParametroSistema> findFirstConfig();

    default Optional<ParametroSistema> findCurrentConfig() {
        java.util.List<ParametroSistema> list = findFirstConfig();
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }
}
