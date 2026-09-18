package bo.edu.uagrm.nexomrp.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.InventoryBalanceResponse;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.InventoryKardexEntryResponse;

@ExtendWith(MockitoExtension.class)
class InventoryQueryServiceTest {

    @Mock
    private InventoryMovementRepository inventoryMovementRepository;

    @Mock
    private ArticleRepository articleRepository;

    @Mock
    private WarehouseRepository warehouseRepository;

    private InventoryQueryService inventoryQueryService;
    private UUID articleId;
    private UUID warehouseId;

    @BeforeEach
    void setUp() {
        inventoryQueryService = new InventoryQueryService(
                inventoryMovementRepository,
                articleRepository,
                warehouseRepository);

        articleId = UUID.randomUUID();
        warehouseId = UUID.randomUUID();
    }

    @Test
    void getAvailableBalance_returnsCurrentAvailableQuantity() {
        Article article = new Article("SKU-001", "Tornillo M8", "Unidad");
        Warehouse warehouse = new Warehouse("ALM-01", "Almacén central");
        article.setId(articleId);
        warehouse.setId(warehouseId);

        when(articleRepository.findById(articleId)).thenReturn(Optional.of(article));
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(inventoryMovementRepository.getAvailableBalance(articleId, warehouseId)).thenReturn(new BigDecimal("18.50"));

        InventoryBalanceResponse balance = inventoryQueryService.getAvailableBalance(articleId, warehouseId);

        assertThat(balance.articleId()).isEqualTo(articleId);
        assertThat(balance.warehouseId()).isEqualTo(warehouseId);
        assertThat(balance.availableQuantity()).isEqualByComparingTo("18.50");
    }

    @Test
    void getKardex_filtersByArticleAndDateRange() {
        Article article = new Article("SKU-001", "Tornillo M8", "Unidad");
        Warehouse warehouse = new Warehouse("ALM-01", "Almacén central");
        article.setId(articleId);
        warehouse.setId(warehouseId);

        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 31);

        InventoryMovement first = new InventoryMovement(article, warehouse, MovementType.ENTRY, new BigDecimal("10"),
                LocalDate.of(2026, 1, 5), "OC-01", "Ingreso inicial");
        first.setId(UUID.randomUUID());
        first.setBalanceAfterMovement(new BigDecimal("10"));

        InventoryMovement second = new InventoryMovement(article, warehouse, MovementType.OUTPUT, new BigDecimal("3"),
                LocalDate.of(2026, 1, 10), "SA-01", "Salida a producción");
        second.setId(UUID.randomUUID());
        second.setBalanceAfterMovement(new BigDecimal("7"));

        when(articleRepository.findById(articleId)).thenReturn(Optional.of(article));
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(inventoryMovementRepository.findByArticleIdAndWarehouseIdAndMovementDateBetweenOrderByMovementDateAscCreatedAtAsc(
                articleId, warehouseId, from, to)).thenReturn(List.of(first, second));

        List<InventoryKardexEntryResponse> entries = inventoryQueryService.getKardex(articleId, warehouseId, from, to);

        assertThat(entries).hasSize(2);
        assertThat(entries.get(0).movementType()).isEqualTo(MovementType.ENTRY);
        assertThat(entries.get(1).balanceAfterMovement()).isEqualByComparingTo("7");
    }
}
