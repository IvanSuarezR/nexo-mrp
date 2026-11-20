package bo.edu.uagrm.nexomrp.produccion;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConsumoProduccionRepository extends JpaRepository<ConsumoProduccion, Long> {

    @Query("""
        SELECT c FROM ConsumoProduccion c JOIN FETCH c.articulo a LEFT JOIN FETCH a.unidadMedida
         WHERE c.orden.id = :ordenId ORDER BY c.fecha, a.codigo
        """)
    List<ConsumoProduccion> deOrden(@Param("ordenId") Long ordenId);

    /** HU-33: consumos de un período para comparar la merma real contra la teórica. */
    @Query("""
        SELECT c FROM ConsumoProduccion c JOIN FETCH c.articulo a LEFT JOIN FETCH a.unidadMedida JOIN FETCH c.orden o
         WHERE c.fecha >= :desde AND c.fecha < :hasta
         ORDER BY a.codigo
        """)
    List<ConsumoProduccion> delPeriodo(@Param("desde") Instant desde, @Param("hasta") Instant hasta);
}
