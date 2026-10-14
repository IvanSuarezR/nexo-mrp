package bo.edu.uagrm.nexomrp.notification;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {
    @Query("""
        SELECT n FROM Notificacion n LEFT JOIN FETCH n.articulo
        WHERE LOWER(n.usuario.email) = LOWER(:email)
          AND (:tipo IS NULL OR n.tipo = :tipo)
          AND (:severidad IS NULL OR n.severidad = :severidad)
          AND (:desde IS NULL OR n.creadaEn >= :desde)
          AND (:hasta IS NULL OR n.creadaEn <= :hasta)
          AND (:soloNoLeidas = FALSE OR n.leida = FALSE)
        ORDER BY n.creadaEn DESC
        """)
    List<Notificacion> filtrar(@Param("email") String email,
            @Param("tipo") TipoNotificacion tipo,
            @Param("severidad") SeveridadNotificacion severidad,
            @Param("desde") Instant desde, @Param("hasta") Instant hasta,
            @Param("soloNoLeidas") boolean soloNoLeidas);

    @Query("SELECT n FROM Notificacion n LEFT JOIN FETCH n.articulo WHERE n.id = :id AND LOWER(n.usuario.email) = LOWER(:email)")
    Optional<Notificacion> findOwned(@Param("id") Long id, @Param("email") String email);

    long countByUsuarioEmailIgnoreCaseAndLeidaFalse(String email);

    boolean existsByUsuarioIdAndClaveDeduplicacion(Long usuarioId, String claveDeduplicacion);

    @Modifying
    @Query("UPDATE Notificacion n SET n.leida = TRUE, n.leidaEn = :ahora WHERE LOWER(n.usuario.email) = LOWER(:email) AND n.leida = FALSE")
    int marcarTodasLeidas(@Param("email") String email, @Param("ahora") Instant ahora);
}
