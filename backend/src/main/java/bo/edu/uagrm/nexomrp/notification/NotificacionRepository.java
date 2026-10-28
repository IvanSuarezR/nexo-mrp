package bo.edu.uagrm.nexomrp.notification;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {
    /*
     * Las fechas se comparan contra COALESCE(:desde, n.creadaEn): si el filtro es nulo la
     * comparación resulta trivialmente verdadera. Se evita así el patrón (:desde IS NULL OR ...)
     * porque, con PostgreSQL/pgjdbc, un parámetro que solo aparece dentro de un "IS NULL" queda
     * sin tipo inferible y PostgreSQL aborta con "could not determine data type of parameter"
     * (H2 lo tolera, por eso no lo detectaban las pruebas del perfil test).
     */
    @Query("""
        SELECT n FROM Notificacion n LEFT JOIN FETCH n.articulo
        WHERE n.usuario.id = :usuarioId
          AND (:tipo IS NULL OR n.tipo = :tipo)
          AND (:severidad IS NULL OR n.severidad = :severidad)
          AND n.creadaEn >= COALESCE(:desde, n.creadaEn)
          AND n.creadaEn <= COALESCE(:hasta, n.creadaEn)
          AND (:soloNoLeidas = FALSE OR n.leida = FALSE)
        ORDER BY n.creadaEn DESC
        """)
    List<Notificacion> filtrar(@Param("usuarioId") Long usuarioId,
            @Param("tipo") TipoNotificacion tipo,
            @Param("severidad") SeveridadNotificacion severidad,
            @Param("desde") Instant desde, @Param("hasta") Instant hasta,
            @Param("soloNoLeidas") boolean soloNoLeidas);

    @Query("SELECT n FROM Notificacion n LEFT JOIN FETCH n.articulo WHERE n.id = :id AND n.usuario.id = :usuarioId")
    Optional<Notificacion> findOwned(@Param("id") Long id, @Param("usuarioId") Long usuarioId);

    long countByUsuarioIdAndLeidaFalse(Long usuarioId);

    boolean existsByUsuarioIdAndClaveDeduplicacion(Long usuarioId, String claveDeduplicacion);

    @Modifying
    @Query("UPDATE Notificacion n SET n.leida = TRUE, n.leidaEn = :ahora WHERE n.usuario.id = :usuarioId AND n.leida = FALSE")
    int marcarTodasLeidas(@Param("usuarioId") Long usuarioId, @Param("ahora") Instant ahora);
}
