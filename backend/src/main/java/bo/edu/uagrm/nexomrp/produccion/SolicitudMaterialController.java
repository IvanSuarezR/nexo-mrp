package bo.edu.uagrm.nexomrp.produccion;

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
@RequestMapping("/api/solicitudes-materiales")
public class SolicitudMaterialController {

    private final SolicitudMaterialService service;

    public SolicitudMaterialController(SolicitudMaterialService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_MRP_EJECUTAR')")
    public SolicitudMaterialDtos.SolicitudResponse crear(
            @Valid @RequestBody SolicitudMaterialDtos.CrearSolicitudRequest request) {
        return service.crear(request);
    }

    @GetMapping("/pendientes")
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CONSULTAR')")
    public Page<SolicitudMaterialDtos.SolicitudResumenResponse> pendientes(
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return service.listar(true, pagina, tamano);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISO_MRP_EJECUTAR')")
    public Page<SolicitudMaterialDtos.SolicitudResumenResponse> listar(
            @RequestParam(defaultValue = "false") boolean pendientes,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return service.listar(pendientes, pagina, tamano);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('PERMISO_INVENTARIO_CONSULTAR', 'PERMISO_MRP_EJECUTAR')")
    public SolicitudMaterialDtos.SolicitudResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @GetMapping("/{id}/entregas")
    @PreAuthorize("hasAnyAuthority('PERMISO_INVENTARIO_CONSULTAR', 'PERMISO_MRP_EJECUTAR')")
    public List<SolicitudMaterialDtos.EntregaResponse> entregas(@PathVariable Long id) {
        return service.listarEntregas(id);
    }

    @PostMapping("/{id}/entregas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_INVENTARIO_CREAR')")
    public SolicitudMaterialDtos.EntregaResponse entregar(
            @PathVariable Long id,
            @Valid @RequestBody SolicitudMaterialDtos.RegistrarEntregaRequest request,
            Principal principal) {
        return service.entregar(id, request, principal.getName());
    }
}
