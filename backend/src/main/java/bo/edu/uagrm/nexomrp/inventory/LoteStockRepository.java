package bo.edu.uagrm.nexomrp.inventory;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoteStockRepository extends JpaRepository<LoteStock, Long> {

    @Query("SELECT l FROM LoteStock l WHERE l.articulo.id = :articuloId AND l.almacen.id = :almacenId AND l.lote = :lote")
    Optional<LoteStock> buscar(@Param("articuloId") Long articuloId, @Param("almacenId") Long almacenId,
            @Param("lote") String lote);

    /** Primero el que vence antes (FEFO); los que no vencen, al final, por antigüedad. */
    @Query("""
        SELECT l FROM LoteStock l
         WHERE l.articulo.id = :articuloId AND l.almacen.id = :almacenId AND l.cantidad > 0
         ORDER BY CASE WHEN l.fechaVencimiento IS NULL THEN 1 ELSE 0 END, l.fechaVencimiento, l.creadoEn, l.id
        """)
    List<LoteStock> conSaldoFefo(@Param("articuloId") Long articuloId, @Param("almacenId") Long almacenId);

    @Query("""
        SELECT l FROM LoteStock l JOIN FETCH l.articulo a LEFT JOIN FETCH a.unidadMedida JOIN FETCH l.almacen
         WHERE l.cantidad > 0
           AND (:articuloId IS NULL OR a.id = :articuloId)
           AND (:almacenId IS NULL OR l.almacen.id = :almacenId)
         ORDER BY CASE WHEN l.fechaVencimiento IS NULL THEN 1 ELSE 0 END, l.fechaVencimiento, a.codigo
        """)
    List<LoteStock> conSaldo(@Param("articuloId") Long articuloId, @Param("almacenId") Long almacenId);

    @Query("""
        SELECT l FROM LoteStock l JOIN FETCH l.articulo a LEFT JOIN FETCH a.unidadMedida JOIN FETCH l.almacen
         WHERE l.cantidad > 0 AND l.fechaVencimiento IS NOT NULL AND l.fechaVencimiento <= :hasta
         ORDER BY l.fechaVencimiento, a.codigo
        """)
    List<LoteStock> porVencer(@Param("hasta") LocalDate hasta);
}
