package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Long> {

    @Query("SELECT m FROM MovimientoInventario m " +
           "JOIN FETCH m.articulo a " +
           "JOIN FETCH a.unidadMedida " +
           "JOIN FETCH m.almacen alm " +
           "JOIN FETCH m.usuario u " +
           "LEFT JOIN FETCH m.ubicacion ub " +
           "WHERE (:articuloId = 0 OR a.id = :articuloId) " +
           "AND (:almacenId = 0 OR alm.id = :almacenId) " +
           "AND m.fecha >= :desde " +
           "AND m.fecha <= :hasta " +
           "ORDER BY m.fecha ASC, m.id ASC")
    List<MovimientoInventario> findKardex(
            @Param("articuloId") Long articuloId,
            @Param("almacenId") Long almacenId,
            @Param("desde") Instant desde,
            @Param("hasta") Instant hasta);

    @Query("""
            SELECT m FROM MovimientoInventario m
            JOIN FETCH m.articulo a
            JOIN FETCH a.unidadMedida
            JOIN FETCH m.almacen alm
            JOIN FETCH m.usuario u
            LEFT JOIN FETCH m.ubicacion ub
            WHERE (:articuloId IS NULL OR a.id = :articuloId)
              AND alm.id IN :almacenIds
              AND m.fecha >= :desde
              AND m.fecha <= :hasta
            ORDER BY m.fecha ASC, m.id ASC
            """)
    List<MovimientoInventario> findKardexByAlmacenIds(
            @Param("articuloId") Long articuloId,
            @Param("almacenIds") List<Long> almacenIds,
            @Param("desde") Instant desde,
            @Param("hasta") Instant hasta);

    @Query("SELECT COALESCE(SUM(CASE WHEN m.tipo IN (" +
           "bo.edu.uagrm.nexomrp.inventory.TipoMovimiento.ENTRADA, " +
           "bo.edu.uagrm.nexomrp.inventory.TipoMovimiento.AJUSTE_POSITIVO" +
           ") THEN m.cantidad ELSE -m.cantidad END), 0) " +
           "FROM MovimientoInventario m " +
           "WHERE (:articuloId = 0 OR m.articulo.id = :articuloId) " +
           "AND (:almacenId = 0 OR m.almacen.id = :almacenId) " +
           "AND m.fecha < :desde")
    BigDecimal obtenerSaldoApertura(
            @Param("articuloId") Long articuloId,
            @Param("almacenId") Long almacenId,
            @Param("desde") Instant desde);

    @Query("""
            SELECT COALESCE(SUM(CASE WHEN m.tipo IN (
                    bo.edu.uagrm.nexomrp.inventory.TipoMovimiento.ENTRADA,
                    bo.edu.uagrm.nexomrp.inventory.TipoMovimiento.AJUSTE_POSITIVO
                ) THEN m.cantidad ELSE -m.cantidad END), 0)
            FROM MovimientoInventario m
            WHERE (:articuloId IS NULL OR m.articulo.id = :articuloId)
              AND m.almacen.id IN :almacenIds
              AND m.fecha < :desde
            """)
    BigDecimal obtenerSaldoAperturaPorAlmacenes(
            @Param("articuloId") Long articuloId,
            @Param("almacenIds") List<Long> almacenIds,
            @Param("desde") Instant desde);
}
