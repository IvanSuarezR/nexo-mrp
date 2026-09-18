package bo.edu.uagrm.nexomrp.settings;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CalendarioFabricaRepository extends JpaRepository<CalendarioFabrica, Long> {
    boolean existsByFecha(LocalDate fecha);
    List<CalendarioFabrica> findByFechaBetweenOrderByFechaAsc(LocalDate desde, LocalDate hasta);
    List<CalendarioFabrica> findAllByOrderByFechaAsc();
}
