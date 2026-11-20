package bo.edu.uagrm.nexomrp.inventory;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface LoteRepository extends JpaRepository<Lote, Long> {

    Optional<Lote> findByArticuloIdAndNumeroLote(Long articuloId, String numeroLote);

    boolean existsByArticuloId(Long articuloId);

    boolean existsByArticuloIdAndNumeroLoteIgnoreCase(Long articuloId, String numeroLote);

    @Query("SELECT l FROM Lote l WHERE l.articulo.id = :articuloId ORDER BY " +
           "CASE WHEN l.fechaVencimiento IS NOT NULL THEN 0 ELSE 1 END ASC, " +
           "l.fechaVencimiento ASC, l.creadoEn ASC, l.id ASC")
    List<Lote> findByArticuloIdOrderByFefo(@Param("articuloId") Long articuloId);

    List<Lote> findByArticuloId(Long articuloId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM Lote l WHERE l.id = :id")
    Optional<Lote> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM Lote l WHERE l.id IN :ids ORDER BY l.id ASC")
    List<Lote> findAllByIdInForUpdate(@Param("ids") List<Long> ids);
}
