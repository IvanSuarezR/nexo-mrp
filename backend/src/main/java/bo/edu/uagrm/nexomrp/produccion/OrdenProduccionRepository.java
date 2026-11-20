package bo.edu.uagrm.nexomrp.produccion;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrdenProduccionRepository extends JpaRepository<OrdenProduccion, Long> {

    @Query("""
        SELECT o FROM OrdenProduccion o
          JOIN FETCH o.articulo a LEFT JOIN FETCH a.unidadMedida
          LEFT JOIN FETCH o.almacenComponentes JOIN FETCH o.almacenDestino
         ORDER BY o.fechaInicio DESC, o.id DESC
        """)
    List<OrdenProduccion> listarTodas();

    @Query("""
        SELECT o FROM OrdenProduccion o
          JOIN FETCH o.articulo a LEFT JOIN FETCH a.unidadMedida
          LEFT JOIN FETCH o.almacenComponentes JOIN FETCH o.almacenDestino
         WHERE o.id = :id
        """)
    Optional<OrdenProduccion> buscar(@Param("id") Long id);

    long countByCodigoStartingWith(String prefijo);

    boolean existsByCodigo(String codigo);

    @Query("SELECT o.ordenPlanificadaId FROM OrdenProduccion o WHERE o.ordenPlanificadaId IN :ids AND o.estado <> 'ANULADA'")
    List<Long> planificadasConvertidas(@Param("ids") Collection<Long> ids);

    /** Para los indicadores: órdenes cerradas en un período. */
    @Query("SELECT o FROM OrdenProduccion o WHERE o.estado = 'CERRADA' AND o.fechaCierre >= :desde")
    List<OrdenProduccion> cerradasDesde(@Param("desde") Instant desde);
}
