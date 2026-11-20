package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface StockLoteRepository extends JpaRepository<StockLote, Long> {

    Optional<StockLote> findByLoteIdAndAlmacenId(Long loteId, Long almacenId);

    List<StockLote> findByLoteId(Long loteId);

    List<StockLote> findByAlmacenId(Long almacenId);

    @Query("SELECT sl FROM StockLote sl JOIN FETCH sl.lote l JOIN FETCH sl.almacen a WHERE l.articulo.id = :articuloId")
    List<StockLote> findByArticuloIdWithLoteAndAlmacen(@Param("articuloId") Long articuloId);

    @Query("SELECT sl FROM StockLote sl JOIN FETCH sl.lote l JOIN FETCH sl.almacen a WHERE l.articulo.id = :articuloId AND sl.almacen.id = :almacenId")
    List<StockLote> findByArticuloIdAndAlmacenIdWithLoteAndAlmacen(@Param("articuloId") Long articuloId, @Param("almacenId") Long almacenId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sl FROM StockLote sl WHERE sl.almacen.id = :almacenId AND sl.lote.id IN :loteIds ORDER BY sl.lote.id ASC")
    List<StockLote> findAllByAlmacenIdAndLoteIdInForUpdate(@Param("almacenId") Long almacenId, @Param("loteIds") List<Long> loteIds);

    @Query("SELECT sl.lote.id FROM StockLote sl " +
           "WHERE sl.lote.articulo.id = :articuloId " +
           "  AND sl.almacen.id = :almacenId " +
           "  AND sl.lote.estado = bo.edu.uagrm.nexomrp.inventory.EstadoLote.ACTIVO " +
           "  AND (sl.lote.fechaVencimiento IS NULL OR sl.lote.fechaVencimiento >= :fechaActual) " +
           "  AND sl.cantidadDisponible > 0 " +
           "ORDER BY CASE WHEN sl.lote.fechaVencimiento IS NOT NULL THEN 0 ELSE 1 END ASC, " +
           "         sl.lote.fechaVencimiento ASC, " +
           "         sl.lote.creadoEn ASC, " +
           "         sl.lote.id ASC")
    List<Long> findCandidateLotIdsFefo(
            @Param("articuloId") Long articuloId,
            @Param("almacenId") Long almacenId,
            @Param("fechaActual") LocalDate fechaActual
    );

    @Query("SELECT COALESCE(SUM(sl.cantidadDisponible), 0) FROM StockLote sl WHERE sl.lote.id = :loteId")
    BigDecimal obtenerDisponibleTotalPorLote(@Param("loteId") Long loteId);

    @Query("SELECT sl.cantidadDisponible FROM StockLote sl WHERE sl.lote.id = :loteId AND sl.almacen.id = :almacenId")
    BigDecimal obtenerDisponiblePorLoteYAlmacen(@Param("loteId") Long loteId, @Param("almacenId") Long almacenId);
}
