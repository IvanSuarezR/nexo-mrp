package bo.edu.uagrm.nexomrp.inventory;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.ArticleSummaryResponse;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.InventoryBalanceResponse;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.InventoryKardexEntryResponse;
import bo.edu.uagrm.nexomrp.inventory.InventoryDtos.WarehouseSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/inventory")
@Tag(name = "Inventario", description = "Consulta de saldos y kardex")
public class InventoryController {

    private final InventoryQueryService inventoryQueryService;

    public InventoryController(InventoryQueryService inventoryQueryService) {
        this.inventoryQueryService = inventoryQueryService;
    }

    @GetMapping("/articles")
    @Operation(summary = "Listado de artículos", description = "Obtiene el catálogo de artículos habilitados para consulta.")
    @ApiResponse(responseCode = "200", description = "Artículos disponibles")
    public List<ArticleSummaryResponse> findArticles() {
        return inventoryQueryService.findArticles();
    }

    @GetMapping("/warehouses")
    @Operation(summary = "Listado de almacenes", description = "Obtiene los almacenes activos disponibles para consulta.")
    @ApiResponse(responseCode = "200", description = "Almacenes disponibles")
    public List<WarehouseSummaryResponse> findWarehouses() {
        return inventoryQueryService.findWarehouses();
    }

    @GetMapping("/balance")
    @Operation(summary = "Saldo disponible", description = "Calcula el saldo disponible de un artículo en un almacén específico.")
    @ApiResponse(responseCode = "200", description = "Saldo calculado con éxito")
    public ResponseEntity<InventoryBalanceResponse> getAvailableBalance(
            @Parameter(description = "Identificador del artículo", required = true)
            @RequestParam UUID articleId,
            @Parameter(description = "Identificador del almacén", required = true)
            @RequestParam UUID warehouseId) {
        return ResponseEntity.ok(inventoryQueryService.getAvailableBalance(articleId, warehouseId));
    }

    @GetMapping("/kardex")
    @Operation(summary = "Historial de movimientos", description = "Devuelve el kardex de un artículo en un almacén filtrado por rango de fechas.")
    @ApiResponse(responseCode = "200", description = "Historial del kardex calculado")
    public ResponseEntity<List<InventoryKardexEntryResponse>> getKardex(
            @Parameter(description = "Identificador del artículo", required = true)
            @RequestParam UUID articleId,
            @Parameter(description = "Identificador del almacén", required = true)
            @RequestParam UUID warehouseId,
            @Parameter(description = "Fecha inicial del rango", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Fecha final del rango", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(inventoryQueryService.getKardex(articleId, warehouseId, from, to));
    }
}
