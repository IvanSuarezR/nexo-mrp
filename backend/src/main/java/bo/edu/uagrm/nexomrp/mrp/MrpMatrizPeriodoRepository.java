package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MrpMatrizPeriodoRepository extends JpaRepository<MrpMatrizPeriodo, Long> {

    @Query("SELECT m FROM MrpMatrizPeriodo m JOIN m.corrida c JOIN FETCH m.articulo a "
            + "JOIN FETCH a.unidadMedida WHERE c.id = :corridaId AND c.empresaId = :empresaId "
            + "ORDER BY a.id ASC, m.anio ASC, m.periodoSemana ASC")
    List<MrpMatrizPeriodo> findByCorridaIdWithArticulo(
            @Param("corridaId") Long corridaId, @Param("empresaId") Long empresaId);

    @Query("SELECT m FROM MrpMatrizPeriodo m JOIN m.corrida c JOIN FETCH m.articulo a "
            + "JOIN FETCH a.unidadMedida WHERE c.id = :corridaId AND c.empresaId = :empresaId "
            + "AND a.id = :articuloId ORDER BY m.anio ASC, m.periodoSemana ASC")
    List<MrpMatrizPeriodo> findByCorridaIdAndArticuloIdWithArticulo(
            @Param("corridaId") Long corridaId,
            @Param("articuloId") Long articuloId,
            @Param("empresaId") Long empresaId);

    // Cada artículo planificado deja filas en la matriz (un fantasma no), así que equivale al total de la corrida.
    @Query("SELECT COUNT(DISTINCT m.articulo.id) FROM MrpMatrizPeriodo m "
            + "WHERE m.corrida.id = :corridaId AND m.corrida.empresaId = :empresaId")
    long countArticulosByCorridaIdAndEmpresaId(
            @Param("corridaId") Long corridaId, @Param("empresaId") Long empresaId);
}
