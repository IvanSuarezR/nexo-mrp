package bo.edu.uagrm.nexomrp.bom;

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

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class BomController {

    private final BomService bomService;

    public BomController(BomService bomService) {
        this.bomService = bomService;
    }

    @GetMapping("/boms")
    @PreAuthorize("hasAuthority('PERMISO_BOM_CONSULTAR')")
    public List<BomDtos.BomResponse> listBoms(@RequestParam(required = false) Long articuloId) {
        return bomService.listBoms(articuloId);
    }

    @GetMapping("/boms/{id}")
    @PreAuthorize("hasAuthority('PERMISO_BOM_CONSULTAR')")
    public BomDtos.BomResponse getBom(@PathVariable Long id) {
        return bomService.getBom(id);
    }

    @PostMapping("/boms")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_BOM_CREAR')")
    public BomDtos.BomResponse createBom(@Valid @RequestBody BomDtos.CreateBomRequest request) {
        return bomService.createBom(request);
    }

    @PutMapping("/boms/{id}")
    @PreAuthorize("hasAuthority('PERMISO_BOM_EDITAR')")
    public BomDtos.BomResponse updateBom(@PathVariable Long id, @Valid @RequestBody BomDtos.UpdateBomRequest request) {
        return bomService.updateBom(id, request);
    }

    @DeleteMapping("/boms/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('PERMISO_BOM_DESACTIVAR')")
    public void disableBom(@PathVariable Long id) {
        bomService.disableBom(id);
    }

    /** HU-09: nueva versión a partir de esta (borrador con sus componentes). */
    @PostMapping("/boms/{id}/versiones")
    @PreAuthorize("hasAuthority('PERMISO_BOM_CREAR')")
    public BomDtos.BomResponse nuevaVersion(@PathVariable Long id,
            @Valid @RequestBody(required = false) BomDtos.NuevaVersionRequest request) {
        return bomService.nuevaVersion(id, request != null ? request.nota() : null);
    }

    /** HU-09: activar desde una fecha (hoy por defecto); si es futura, queda programada. */
    @PostMapping("/boms/{id}/activar")
    @PreAuthorize("hasAuthority('PERMISO_BOM_EDITAR')")
    public BomDtos.BomResponse activar(@PathVariable Long id,
            @RequestBody(required = false) BomDtos.ActivarVersionRequest request) {
        return bomService.activarVersion(id, request != null ? request.vigenteDesde() : null);
    }

    @GetMapping("/articulos/{id}/explosion")
    @PreAuthorize("hasAuthority('PERMISO_BOM_CONSULTAR')")
    public BomDtos.ExplosionNodoResponse getExplosion(@PathVariable Long id) {
        return bomService.explosion(id);
    }

    @GetMapping("/articulos/{id}/implosion")
    @PreAuthorize("hasAuthority('PERMISO_BOM_CONSULTAR')")
    public List<BomDtos.ImplosionItemResponse> getImplosion(@PathVariable Long id) {
        return bomService.implosion(id);
    }
}
