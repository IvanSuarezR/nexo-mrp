package bo.edu.uagrm.nexomrp.compras;

import java.security.Principal;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/ordenes-compra")
public class OrdenCompraController {

    private final OrdenCompraService service;

    public OrdenCompraController(OrdenCompraService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_CREAR')")
    public OrdenCompraDtos.OrdenResponse crear(
            @Valid @RequestBody OrdenCompraDtos.CrearOrdenRequest request) {
        return service.crear(request);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_CONSULTAR')")
    public Page<OrdenCompraDtos.OrdenResumenResponse> listar(
            @RequestParam(defaultValue = "true") boolean pendientes,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return service.listar(pendientes, pagina, tamano);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_CONSULTAR')")
    public OrdenCompraDtos.OrdenResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @GetMapping("/{id}/recepciones")
    @PreAuthorize("hasAuthority('PERMISO_PROVEEDORES_CONSULTAR')")
    public List<OrdenCompraDtos.RecepcionResponse> listarRecepciones(@PathVariable Long id) {
        return service.listarRecepciones(id);
    }

    @PostMapping("/{id}/recepciones")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CREAR')")
    public OrdenCompraDtos.RecepcionResponse recibir(
            @PathVariable Long id,
            @Valid @RequestBody OrdenCompraDtos.RegistrarRecepcionRequest request,
            Principal principal) {
        return service.recibir(id, request, principal.getName());
    }
}
