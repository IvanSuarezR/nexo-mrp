package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;
import java.util.Optional;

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

    @Query("""
        SELECT p FROM PlanMaestroProduccion p
          JOIN FETCH p.articulo a
          JOIN FETCH a.unidadMedida
         WHERE p.id = :id
           AND p.empresaId = :empresaId
        """)
    Optional<PlanMaestroProduccion> findByIdAndEmpresaId(
            @Param("id") Long id, @Param("empresaId") Long empresaId);

    /**
     * Listado del MPS acotado al tenant. Los filtros opcionales se sustituyen por centinelas
     * ({@code idArticulo = -1}, {@code anio = -1}) para no enviar parámetros nulos sin tipo a
     * PostgreSQL, igual que hace el módulo de pedidos.
     */
    @Query("""
        SELECT p FROM PlanMaestroProduccion p
          JOIN FETCH p.articulo a
          JOIN FETCH a.unidadMedida
         WHERE p.empresaId = :empresaId
           AND (:idArticulo = -1L OR a.id = :idArticulo)
           AND (:anio = -1 OR p.anio = :anio)
           AND p.semanaPeriodo BETWEEN :semanaDesde AND :semanaHasta
         ORDER BY p.anio ASC, p.semanaPeriodo ASC, a.codigo ASC
        """)
    List<PlanMaestroProduccion> buscar(
            @Param("empresaId") Long empresaId,
            @Param("idArticulo") Long idArticulo,
            @Param("anio") Integer anio,
            @Param("semanaDesde") Integer semanaDesde,
            @Param("semanaHasta") Integer semanaHasta);

    /** Fila del MPS de un artículo en un período (clave única de V14). */
    @Query("""
        SELECT p FROM PlanMaestroProduccion p
          JOIN FETCH p.articulo a
         WHERE p.empresaId = :empresaId
           AND a.id = :idArticulo
           AND p.semanaPeriodo = :semanaPeriodo
           AND p.anio = :anio
        """)
    Optional<PlanMaestroProduccion> findByClave(
            @Param("empresaId") Long empresaId,
            @Param("idArticulo") Long idArticulo,
            @Param("semanaPeriodo") Integer semanaPeriodo,
            @Param("anio") Integer anio);

    boolean existsByEmpresaIdAndArticuloIdAndSemanaPeriodoAndAnio(
            Long empresaId, Long articuloId, Integer semanaPeriodo, Integer anio);

    boolean existsByEmpresaIdAndArticuloIdAndSemanaPeriodoAndAnioAndIdNot(
            Long empresaId, Long articuloId, Integer semanaPeriodo, Integer anio, Long id);
}
