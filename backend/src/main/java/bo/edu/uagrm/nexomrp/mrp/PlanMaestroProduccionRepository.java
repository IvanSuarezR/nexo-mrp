package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PlanMaestroProduccionRepository extends JpaRepository<PlanMaestroProduccion, Long> {

    @Query("SELECT p FROM PlanMaestroProduccion p JOIN FETCH p.articulo a WHERE p.empresaId = :empresaId AND p.anio = :anio AND p.semanaPeriodo BETWEEN :semanaInicio AND :semanaFin ORDER BY p.semanaPeriodo ASC")
    List<PlanMaestroProduccion> findByEmpresaIdAndAnioAndSemanaBetween(
            @Param("empresaId") Long empresaId,
            @Param("anio") Integer anio,
            @Param("semanaInicio") Integer semanaInicio,
            @Param("semanaFin") Integer semanaFin);
}
