package bo.edu.uagrm.nexomrp.inventory.fisico;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.inventory.fisico.TomaInventarioService.AbrirRequest;
import bo.edu.uagrm.nexomrp.inventory.fisico.TomaInventarioService.AgregarRequest;
import bo.edu.uagrm.nexomrp.inventory.fisico.TomaInventarioService.ConteoRequest;
import bo.edu.uagrm.nexomrp.inventory.fisico.TomaInventarioService.TomaDetalle;
import bo.edu.uagrm.nexomrp.inventory.fisico.TomaInventarioService.TomaResumen;
import jakarta.validation.Valid;

/** HU-15: inventario físico. Contar es de quien registra movimientos; ajustar el stock, de quien aprueba. */
@RestController
@RequestMapping("/api/inventario-fisico")
public class TomaInventarioController {

    private final TomaInventarioService service;

    public TomaInventarioController(TomaInventarioService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CONSULTAR')")
    public List<TomaResumen> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CONSULTAR')")
    public TomaDetalle detalle(@PathVariable Long id) {
        return service.detalle(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CREAR')")
    public TomaDetalle abrir(@Valid @RequestBody AbrirRequest request, Authentication auth) {
        return service.abrir(request, auth.getName());
    }

    @PostMapping("/{id}/articulos")
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CREAR')")
    public TomaDetalle agregar(@PathVariable Long id, @Valid @RequestBody AgregarRequest request) {
        return service.agregarArticulo(id, request.articuloId());
    }

    @PutMapping("/{id}/conteos")
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CREAR')")
    public TomaDetalle contar(@PathVariable Long id, @RequestBody List<@Valid ConteoRequest> conteos,
            Authentication auth) {
        return service.contar(id, conteos, auth.getName());
    }

    @PostMapping("/{id}/aprobar")
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_AJUSTAR')")
    public TomaDetalle aprobar(@PathVariable Long id, Authentication auth) {
        return service.aprobar(id, auth.getName());
    }

    @PostMapping("/{id}/anular")
    @PreAuthorize("hasAnyAuthority('PERMISO_INVENTARIO_AJUSTAR', 'PERMISO_INVENTARIO_CREAR')")
    public TomaDetalle anular(@PathVariable Long id, Authentication auth) {
        return service.anular(id, auth.getName());
    }
}
