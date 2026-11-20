package bo.edu.uagrm.nexomrp.inventory;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.CatalogDtos;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/inventario")
public class LoteController {

    private final InventoryService inventoryService;

    public LoteController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/lotes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CREAR')")
    public InventoryDtos.LoteResponse createLote(
            @Valid @RequestBody InventoryDtos.CreateLoteRequest request,
            Principal principal) {
        return inventoryService.createLote(request, principal.getName());
    }

    @GetMapping("/articulos/{articuloId}/lotes")
    @PreAuthorize("hasAnyAuthority('PERMISO_INVENTARIO_CONSULTAR', 'PERMISO_INVENTARIO_CREAR')")
    public List<InventoryDtos.LoteResponse> listLotes(@PathVariable Long articuloId) {
        return inventoryService.listLotesByArticulo(articuloId);
    }

    @GetMapping("/articulos/{articuloId}/lotes/saldos")
    @PreAuthorize("hasAnyAuthority('PERMISO_INVENTARIO_CONSULTAR', 'PERMISO_INVENTARIO_CREAR')")
    public List<InventoryDtos.StockLoteResponse> listStockLotes(
            @PathVariable Long articuloId,
            @RequestParam(required = false) Long almacenId) {
        return inventoryService.listStockLotesByArticulo(articuloId, almacenId);
    }

    @PatchMapping("/lotes/{id}/estado")
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_EDITAR')")
    public InventoryDtos.LoteResponse updateEstadoLote(
            @PathVariable Long id,
            @Valid @RequestBody InventoryDtos.UpdateLoteEstadoRequest request,
            Principal principal) {
        return inventoryService.updateEstadoLote(id, request, principal.getName());
    }

    @PostMapping("/articulos/{articuloId}/activar-lotes")
    @PreAuthorize("hasAnyAuthority('PERMISO_INVENTARIO_EDITAR', 'PERMISO_ARTICULOS_EDITAR')")
    public CatalogDtos.ArticuloResponse activarLotes(
            @PathVariable Long articuloId,
            Principal principal) {
        Articulo art = inventoryService.activarSeguimientoLotes(articuloId, principal.getName());
        return CatalogDtos.ArticuloResponse.from(art);
    }

    @GetMapping("/lotes/previsualizar-fefo")
    @PreAuthorize("hasAnyAuthority('PERMISO_INVENTARIO_CONSULTAR', 'PERMISO_INVENTARIO_CREAR')")
    public InventoryDtos.SalidaFefoPreviewResponse previsualizarSalidaFefo(
            @RequestParam(required = false) Long articuloId,
            @RequestParam(required = false) Long idArticulo,
            @RequestParam(required = false) Long almacenId,
            @RequestParam(required = false) Long idAlmacen,
            @RequestParam java.math.BigDecimal cantidad) {
        Long art = articuloId != null ? articuloId : idArticulo;
        Long alm = almacenId != null ? almacenId : idAlmacen;
        return inventoryService.previsualizarSalidaFefo(art, alm, cantidad);
    }

    @PostMapping("/lotes/salida-fefo")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CREAR')")
    public InventoryDtos.SalidaFefoResponse salidaFefo(
            @Valid @RequestBody InventoryDtos.SalidaFefoRequest request,
            Principal principal) {
        return inventoryService.registrarSalidaFefo(request, principal.getName());
    }

    @PostMapping("/lotes/regularizar")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_EDITAR')")
    public InventoryDtos.RegularizacionResponse regularizarLote(
            @Valid @RequestBody InventoryDtos.RegularizacionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Principal principal) {
        String key = idempotencyKey != null && !idempotencyKey.isBlank()
                ? idempotencyKey.trim()
                : java.util.UUID.randomUUID().toString();
        return inventoryService.regularizarLote(request, key, principal.getName());
    }
}
