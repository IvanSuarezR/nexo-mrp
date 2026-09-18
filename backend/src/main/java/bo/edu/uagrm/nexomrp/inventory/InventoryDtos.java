package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public final class InventoryDtos {

    private InventoryDtos() {
    }

    @Schema(name = "ArticleSummaryResponse")
    public record ArticleSummaryResponse(
            UUID id,
            String sku,
            String name,
            String unit) {

        public static ArticleSummaryResponse from(Article article) {
            return new ArticleSummaryResponse(article.getId(), article.getSku(), article.getName(), article.getUnit());
        }
    }

    @Schema(name = "WarehouseSummaryResponse")
    public record WarehouseSummaryResponse(
            UUID id,
            String code,
            String name) {

        public static WarehouseSummaryResponse from(Warehouse warehouse) {
            return new WarehouseSummaryResponse(warehouse.getId(), warehouse.getCode(), warehouse.getName());
        }
    }

    @Schema(name = "InventoryBalanceResponse")
    public record InventoryBalanceResponse(
            UUID articleId,
            String articleSku,
            String articleName,
            String unit,
            UUID warehouseId,
            String warehouseCode,
            String warehouseName,
            BigDecimal availableQuantity) {

        public static InventoryBalanceResponse from(Article article, Warehouse warehouse, BigDecimal availableQuantity) {
            return new InventoryBalanceResponse(
                    article.getId(),
                    article.getSku(),
                    article.getName(),
                    article.getUnit(),
                    warehouse.getId(),
                    warehouse.getCode(),
                    warehouse.getName(),
                    availableQuantity);
        }
    }

    @Schema(name = "InventoryKardexEntryResponse")
    public record InventoryKardexEntryResponse(
            UUID movementId,
            LocalDate movementDate,
            MovementType movementType,
            BigDecimal quantity,
            BigDecimal balanceAfterMovement,
            String referenceCode,
            String notes,
            String articleSku,
            String warehouseCode) {

        public static InventoryKardexEntryResponse from(InventoryMovement movement, BigDecimal balanceAfterMovement) {
            return new InventoryKardexEntryResponse(
                    movement.getId(),
                    movement.getMovementDate(),
                    movement.getMovementType(),
                    movement.getQuantity(),
                    balanceAfterMovement,
                    movement.getReferenceCode(),
                    movement.getNotes(),
                    movement.getArticle().getSku(),
                    movement.getWarehouse().getCode());
        }
    }
}
