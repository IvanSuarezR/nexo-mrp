package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MrpPeggingRepository extends JpaRepository<MrpPegging, Long> {

    /**
     * Pegging de una corrida, opcionalmente acotado a un artículo ({@code -1} = sin filtro). Se
     * evita el parámetro nulo sin tipo de PostgreSQL, igual que en el resto del módulo MRP.
     */
    @Query("""
        SELECT pg FROM MrpPegging pg
          JOIN FETCH pg.ordenPlanificada o
          JOIN FETCH o.corrida c
          JOIN FETCH o.articulo a
          LEFT JOIN FETCH pg.articuloPadre ap
         WHERE c.id = :corridaId
           AND c.empresaId = :empresaId
           AND (:idArticulo = -1L OR a.id = :idArticulo)
         ORDER BY a.codigo ASC, o.semanaPeriodo ASC, pg.id ASC
        """)
    List<MrpPegging> listarPorCorrida(
            @Param("corridaId") Long corridaId,
            @Param("empresaId") Long empresaId,
            @Param("idArticulo") Long idArticulo);
}
