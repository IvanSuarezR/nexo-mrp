package bo.edu.uagrm.nexomrp.inventory;

import java.security.Principal;
import java.time.Instant;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    // --- Almacenes ---
    @GetMapping("/almacenes")
    @PreAuthorize("hasAuthority('PERMISO_ALMACENES_CONSULTAR')")
    public List<InventoryDtos.AlmacenResponse> listAlmacenes(Principal principal) {
        return inventoryService.listAlmacenes(principal.getName());
    }

    @PostMapping("/almacenes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_ALMACENES_CREAR')")
    public InventoryDtos.AlmacenResponse createAlmacen(
            @Valid @RequestBody InventoryDtos.CreateAlmacenRequest request, Principal principal) {
        return inventoryService.createAlmacen(request, principal.getName());
    }

    @PutMapping("/almacenes/{id}")
    @PreAuthorize("hasAuthority('PERMISO_ALMACENES_EDITAR')")
    public InventoryDtos.AlmacenResponse updateAlmacen(
            @PathVariable Long id, @Valid @RequestBody InventoryDtos.UpdateAlmacenRequest request, Principal principal) {
        return inventoryService.updateAlmacen(id, request, principal.getName());
    }

    @DeleteMapping("/almacenes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('PERMISO_ALMACENES_DESACTIVAR')")
    public void disableAlmacen(@PathVariable Long id, Principal principal) {
        inventoryService.disableAlmacen(id, principal.getName());
    }

    // --- Ubicaciones ---
    @GetMapping("/almacenes/{almacenId}/ubicaciones")
    @PreAuthorize("hasAuthority('PERMISO_ALMACENES_CONSULTAR')")
    public List<InventoryDtos.UbicacionResponse> listUbicaciones(@PathVariable Long almacenId, Principal principal) {
        return inventoryService.listUbicaciones(almacenId, principal.getName());
    }

    @PostMapping("/almacenes/{almacenId}/ubicaciones")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_ALMACENES_CREAR')")
    public InventoryDtos.UbicacionResponse createUbicacion(
            @PathVariable Long almacenId, @Valid @RequestBody InventoryDtos.CreateUbicacionRequest request,
            Principal principal) {
        return inventoryService.createUbicacion(almacenId, request, principal.getName());
    }

    @PutMapping("/almacenes/{almacenId}/ubicaciones/{id}")
    @PreAuthorize("hasAuthority('PERMISO_ALMACENES_EDITAR')")
    public InventoryDtos.UbicacionResponse updateUbicacion(
            @PathVariable Long almacenId, @PathVariable Long id,
            @Valid @RequestBody InventoryDtos.UpdateUbicacionRequest request, Principal principal) {
        return inventoryService.updateUbicacion(almacenId, id, request, principal.getName());
    }

    @DeleteMapping("/almacenes/{almacenId}/ubicaciones/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('PERMISO_ALMACENES_DESACTIVAR')")
    public void deleteUbicacion(@PathVariable Long almacenId, @PathVariable Long id, Principal principal) {
        inventoryService.deleteUbicacion(almacenId, id, principal.getName());
    }

    // --- Saldos ---
    @GetMapping("/saldos")
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CONSULTAR')")
    public List<InventoryDtos.StockResponse> listSaldos(
            @RequestParam(required = false) Long articuloId,
            @RequestParam(required = false) Long almacenId,
            Principal principal) {
        return inventoryService.listSaldos(articuloId, almacenId, principal.getName());
    }

    // --- Movimientos (Kardex y Registro) ---
    @PostMapping("/movimientos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CREAR')")
    public InventoryDtos.MovimientoResponse registrarMovimiento(
            @Valid @RequestBody InventoryDtos.CreateMovimientoRequest request,
            Principal principal) {
        return inventoryService.registrarMovimiento(request, principal.getName());
    }

    @GetMapping("/movimientos")
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CONSULTAR')")
    public List<InventoryDtos.MovimientoResponse> getKardex(
            @RequestParam(required = false) Long articuloId,
            @RequestParam(required = false) Long almacenId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant hasta,
            Principal principal) {
        return inventoryService.getKardex(articuloId, almacenId, desde, hasta, principal.getName());
    }
}
