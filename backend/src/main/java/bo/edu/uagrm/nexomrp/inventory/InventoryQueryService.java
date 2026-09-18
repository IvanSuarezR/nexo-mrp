package bo.edu.uagrm.nexomrp.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.InventoryBalanceResponse;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.InventoryKardexEntryResponse;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.ArticleSummaryResponse;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.WarehouseSummaryResponse;

@Service
@Transactional(readOnly = true)
public class InventoryQueryService {

    private final InventoryMovementRepository inventoryMovementRepository;
    private final ArticleRepository articleRepository;
    private final WarehouseRepository warehouseRepository;

    public InventoryQueryService(
            InventoryMovementRepository inventoryMovementRepository,
            ArticleRepository articleRepository,
            WarehouseRepository warehouseRepository) {
        this.inventoryMovementRepository = inventoryMovementRepository;
        this.articleRepository = articleRepository;
        this.warehouseRepository = warehouseRepository;
    }

    public List<ArticleSummaryResponse> findArticles() {
        return articleRepository.findAllByOrderByNameAsc().stream()
                .map(ArticleSummaryResponse::from)
                .toList();
    }

    public List<WarehouseSummaryResponse> findWarehouses() {
        return warehouseRepository.findAllByOrderByNameAsc().stream()
                .map(WarehouseSummaryResponse::from)
                .toList();
    }

    public InventoryBalanceResponse getAvailableBalance(java.util.UUID articleId, java.util.UUID warehouseId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado"));
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado"));

        BigDecimal availableQuantity = inventoryMovementRepository.getAvailableBalance(articleId, warehouseId);
        return InventoryBalanceResponse.from(article, warehouse, availableQuantity);
    }

    public List<InventoryKardexEntryResponse> getKardex(java.util.UUID articleId, java.util.UUID warehouseId,
            LocalDate from, LocalDate to) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado"));
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new NotFoundException("Almacén no encontrado"));

        if (from == null || to == null) {
            throw new IllegalArgumentException("Las fechas de inicio y fin son obligatorias");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("La fecha inicial no puede ser mayor que la fecha final");
        }

        List<InventoryMovement> movements = inventoryMovementRepository
                .findByArticleIdAndWarehouseIdAndMovementDateBetweenOrderByMovementDateAscCreatedAtAsc(
                        articleId, warehouseId, from, to);

        BigDecimal runningBalance = BigDecimal.ZERO;
        List<InventoryKardexEntryResponse> result = new ArrayList<>();
        for (InventoryMovement movement : movements) {
            runningBalance = movement.getBalanceAfterMovement() != null
                    ? movement.getBalanceAfterMovement()
                    : runningBalance.add(movement.getSignedQuantity());
            result.add(InventoryKardexEntryResponse.from(movement, runningBalance));
        }

        return result;
    }
}
