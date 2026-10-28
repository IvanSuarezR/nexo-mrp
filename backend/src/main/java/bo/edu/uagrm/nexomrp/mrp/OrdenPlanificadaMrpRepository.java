package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface OrdenPlanificadaMrpRepository extends JpaRepository<OrdenPlanificadaMrp, Long> {

    @Query("SELECT o FROM OrdenPlanificadaMrp o JOIN o.corrida c JOIN FETCH o.articulo a "
            + "WHERE c.id = :corridaId AND c.empresaId = :empresaId "
            + "AND (:tipo IS NULL OR o.tipoOrden = :tipo) "
            + "AND (:estado IS NULL OR o.estado = :estado) "
            + "ORDER BY o.fechaRequerida ASC, a.codigo ASC")
    List<OrdenPlanificadaMrp> findByCorridaIdAndFilters(
            @Param("corridaId") Long corridaId,
            @Param("empresaId") Long empresaId,
            @Param("tipo") TipoOrdenMrp tipo,
            @Param("estado") EstadoOrdenMrp estado);

    @Query("SELECT COUNT(o) FROM OrdenPlanificadaMrp o JOIN o.corrida c "
            + "WHERE c.id = :corridaId AND c.empresaId = :empresaId")
    long countByCorridaIdAndEmpresaId(
            @Param("corridaId") Long corridaId, @Param("empresaId") Long empresaId);
}
