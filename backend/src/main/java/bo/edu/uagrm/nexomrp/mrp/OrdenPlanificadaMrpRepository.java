package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface OrdenPlanificadaMrpRepository extends JpaRepository<OrdenPlanificadaMrp, Long> {

    @Query("SELECT o FROM OrdenPlanificadaMrp o JOIN FETCH o.articulo a WHERE o.corrida.id = :corridaId "
            + "AND (:tipo IS NULL OR o.tipoOrden = :tipo) "
            + "AND (:estado IS NULL OR o.estado = :estado) "
            + "ORDER BY o.fechaRequerida ASC, a.codigo ASC")
    List<OrdenPlanificadaMrp> findByCorridaIdAndFilters(
            @Param("corridaId") Long corridaId,
            @Param("tipo") TipoOrdenMrp tipo,
            @Param("estado") EstadoOrdenMrp estado);

    @Query("SELECT o FROM OrdenPlanificadaMrp o JOIN FETCH o.articulo a "
            + "WHERE o.corrida.id = :corridaId ORDER BY o.fechaRequerida ASC, a.id ASC, o.tipoOrden ASC")
    List<OrdenPlanificadaMrp> findByCorridaIdWithArticulo(@Param("corridaId") Long corridaId);

    long countByCorridaId(Long corridaId);

    java.util.Optional<OrdenPlanificadaMrp> findByIdAndEmpresaId(Long id, Long empresaId);
}
