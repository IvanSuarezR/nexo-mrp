package bo.edu.uagrm.nexomrp.compras;

import java.util.List;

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

import bo.edu.uagrm.nexomrp.compras.ProveedorDtos.ArticuloProveedorRequest;
import bo.edu.uagrm.nexomrp.compras.ProveedorDtos.ArticuloProveedorResponse;
import bo.edu.uagrm.nexomrp.compras.ProveedorDtos.ArticuloProveedorUpdateRequest;
import bo.edu.uagrm.nexomrp.compras.ProveedorDtos.ProveedorRequest;
import bo.edu.uagrm.nexomrp.compras.ProveedorDtos.ProveedorResponse;
import jakarta.validation.Valid;

/**
 * Gestión de proveedores y artículos suministrados (HU-25). Permisos propios del módulo
 * PROVEEDORES.
 */
@RestController
@RequestMapping("/api/proveedores")
public class ProveedorController {

    private final ProveedorService proveedorService;

    public ProveedorController(ProveedorService proveedorService) {
        this.proveedorService = proveedorService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_CONSULTAR')")
    public List<ProveedorResponse> listar(
            @RequestParam(required = false) String razonSocial,
            @RequestParam(required = false) Boolean activo) {
        return proveedorService.listar(razonSocial, activo);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_CONSULTAR')")
    public ProveedorResponse obtener(@PathVariable Long id) {
        return proveedorService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_CREAR')")
    public ProveedorResponse crear(@Valid @RequestBody ProveedorRequest request) {
        return proveedorService.crear(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_EDITAR')")
    public ProveedorResponse actualizar(@PathVariable Long id, @Valid @RequestBody ProveedorRequest request) {
        return proveedorService.actualizar(id, request);
    }

    /** Desactiva (baja lógica) el proveedor. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_DESACTIVAR')")
    public void desactivar(@PathVariable Long id) {
        proveedorService.desactivar(id);
    }

    @PutMapping("/{id}/activar")
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_DESACTIVAR')")
    public ProveedorResponse activar(@PathVariable Long id) {
        return proveedorService.activar(id);
    }

    // ------------------------------------------------- artículos suministrados

    @GetMapping("/{id}/articulos")
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_CONSULTAR')")
    public List<ArticuloProveedorResponse> listarArticulos(@PathVariable Long id) {
        return proveedorService.listarArticulos(id);
    }

    @PostMapping("/{id}/articulos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_CREAR')")
    public ArticuloProveedorResponse asociarArticulo(
            @PathVariable Long id, @Valid @RequestBody ArticuloProveedorRequest request) {
        return proveedorService.asociarArticulo(id, request);
    }

    @PutMapping("/{id}/articulos/{idAsociacion}")
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_EDITAR')")
    public ArticuloProveedorResponse actualizarArticulo(
            @PathVariable Long id,
            @PathVariable Long idAsociacion,
            @Valid @RequestBody ArticuloProveedorUpdateRequest request) {
        return proveedorService.actualizarArticulo(id, idAsociacion, request);
    }

    @DeleteMapping("/{id}/articulos/{idAsociacion}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_EDITAR')")
    public void eliminarArticulo(@PathVariable Long id, @PathVariable Long idAsociacion) {
        proveedorService.eliminarArticulo(id, idAsociacion);
    }
}
