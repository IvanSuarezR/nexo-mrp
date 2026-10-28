package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockRepository extends JpaRepository<Stock, Long> {

    @Query("SELECT s FROM Stock s JOIN FETCH s.articulo a JOIN FETCH a.unidadMedida JOIN FETCH s.almacen WHERE s.articulo.id = :articuloId AND s.almacen.id = :almacenId")
    Optional<Stock> findByArticuloIdAndAlmacenId(@Param("articuloId") Long articuloId, @Param("almacenId") Long almacenId);

    @Query("SELECT s.cantidadDisponible FROM Stock s WHERE s.articulo.id = :articuloId AND s.almacen.id = :almacenId")
    BigDecimal obtenerDisponible(@Param("articuloId") Long articuloId, @Param("almacenId") Long almacenId);

    @Query("SELECT COALESCE(SUM(s.cantidadDisponible), 0) FROM Stock s WHERE s.articulo.id = :articuloId AND s.almacen.activo = TRUE")
    BigDecimal obtenerDisponibleTotal(@Param("articuloId") Long articuloId);

    boolean existsByAlmacenIdAndCantidadDisponibleGreaterThan(Long almacenId, BigDecimal cantidad);

    @Query("SELECT s FROM Stock s JOIN FETCH s.articulo a JOIN FETCH a.unidadMedida JOIN FETCH s.almacen ORDER BY a.codigo, s.almacen.nombre")
    List<Stock> findAllWithArticuloAndAlmacen();

    @Query("SELECT s FROM Stock s JOIN FETCH s.articulo a JOIN FETCH a.unidadMedida JOIN FETCH s.almacen WHERE s.articulo.id = :articuloId")
    List<Stock> findByArticuloId(@Param("articuloId") Long articuloId);

    @Query("SELECT s FROM Stock s JOIN FETCH s.articulo a JOIN FETCH a.unidadMedida JOIN FETCH s.almacen WHERE s.articulo.id = :articuloId AND s.almacen.id IN :almacenIds")
    List<Stock> findByArticuloIdAndAlmacenIdIn(
            @Param("articuloId") Long articuloId,
            @Param("almacenIds") Collection<Long> almacenIds);

    @Query("SELECT s FROM Stock s JOIN FETCH s.articulo a JOIN FETCH a.unidadMedida JOIN FETCH s.almacen WHERE s.almacen.id IN :almacenIds ORDER BY a.codigo, s.almacen.nombre")
    List<Stock> findAllWithArticuloAndAlmacenByAlmacenIdIn(
            @Param("almacenIds") Collection<Long> almacenIds);

    @Query("SELECT s FROM Stock s JOIN FETCH s.articulo a JOIN FETCH a.unidadMedida JOIN FETCH s.almacen WHERE s.almacen.id = :almacenId")
    List<Stock> findByAlmacenId(@Param("almacenId") Long almacenId);

    @Modifying
    @Query("UPDATE Stock s SET s.cantidadDisponible = s.cantidadDisponible - :cantidad WHERE s.idEmpresa = :empresaId AND s.articulo.id = :articuloId AND s.almacen.id = :almacenId AND s.cantidadDisponible >= :cantidad")
    int descontarStockDisponible(
            @Param("empresaId") Long empresaId,
            @Param("articuloId") Long articuloId,
            @Param("almacenId") Long almacenId,
            @Param("cantidad") BigDecimal cantidad);
}
