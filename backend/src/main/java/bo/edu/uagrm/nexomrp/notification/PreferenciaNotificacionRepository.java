package bo.edu.uagrm.nexomrp.notification;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PreferenciaNotificacionRepository extends JpaRepository<PreferenciaNotificacion, Long> {
    List<PreferenciaNotificacion> findByUsuarioIdOrderByTipo(Long usuarioId);
    Optional<PreferenciaNotificacion> findByUsuarioIdAndTipo(Long usuarioId, TipoNotificacion tipo);
}
