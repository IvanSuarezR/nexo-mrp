package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, UUID> {

    @Query("""
            select coalesce(sum(case
                when m.movementType = bo.edu.uagrm.nexomrp.inventory.MovementType.ENTRY then m.quantity
                when m.movementType = bo.edu.uagrm.nexomrp.inventory.MovementType.OUTPUT then -m.quantity
                when m.movementType = bo.edu.uagrm.nexomrp.inventory.MovementType.ADJUSTMENT then m.quantity
                else 0
            end), 0)
            from InventoryMovement m
            where m.article.id = :articleId and m.warehouse.id = :warehouseId
            """)
    BigDecimal getAvailableBalance(@Param("articleId") UUID articleId, @Param("warehouseId") UUID warehouseId);

    List<InventoryMovement> findByArticleIdAndWarehouseIdAndMovementDateBetweenOrderByMovementDateAscCreatedAtAsc(
            UUID articleId,
            UUID warehouseId,
            LocalDate startDate,
            LocalDate endDate);
}
