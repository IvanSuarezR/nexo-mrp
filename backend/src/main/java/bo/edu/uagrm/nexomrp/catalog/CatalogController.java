package bo.edu.uagrm.nexomrp.catalog;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/articulos")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CONSULTAR')")
    public List<CatalogDtos.ArticuloResponse> listArticulos(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) TipoArticulo tipo,
            @RequestParam(required = false) ClasificacionAbc clase) {
        return catalogService.listArticulos(q, tipo, clase);
    }

    @GetMapping("/por-codigo")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CONSULTAR')")
    public CatalogDtos.ArticuloResponse getArticuloPorCodigo(
            @RequestParam(required = false) String codigo) {
        return catalogService.getArticuloPorCodigo(codigo);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CONSULTAR')")
    public CatalogDtos.ArticuloResponse getArticulo(@PathVariable Long id) {
        return catalogService.getArticulo(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CREAR')")
    public CatalogDtos.ArticuloResponse createArticulo(@Valid @RequestBody CatalogDtos.CreateArticuloRequest request) {
        return catalogService.createArticulo(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_EDITAR')")
    public CatalogDtos.ArticuloResponse updateArticulo(
            @PathVariable Long id, @Valid @RequestBody CatalogDtos.UpdateArticuloRequest request) {
        return catalogService.updateArticulo(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_DESACTIVAR')")
    public void disableArticulo(@PathVariable Long id) {
        catalogService.disableArticulo(id);
    }

    @PutMapping("/{id}/activar")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_EDITAR')")
    public CatalogDtos.ArticuloResponse activateArticulo(@PathVariable Long id) {
        return catalogService.activateArticulo(id);
    }

    @PostMapping("/calcular-abc")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_EDITAR')")
    public ResponseEntity<List<CatalogDtos.ArticuloResponse>> calcularAbc() {
        CatalogService.AbcCalculationResult result = catalogService.calcularClasificacionAbc();
        return ResponseEntity.ok()
                .header("X-ABC-Processed-Count", Integer.toString(result.processedCount()))
                .body(result.articles());
    }

    @PutMapping("/{id}/clase-abc")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_EDITAR')")
    public CatalogDtos.ArticuloResponse updateClaseAbc(
            @PathVariable Long id, @Valid @RequestBody CatalogDtos.UpdateClaseAbcRequest request) {
        return catalogService.updateClaseAbcManual(id, request.clase());
    }

    @GetMapping("/{id}/parametros-planificacion")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CONSULTAR')")
    public CatalogDtos.ParametroPlanificacionResponse getParametrosPlanificacion(@PathVariable Long id) {
        return catalogService.getParametrosPlanificacion(id);
    }

    @PutMapping("/{id}/parametros-planificacion")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_EDITAR')")
    public CatalogDtos.ParametroPlanificacionResponse updateParametrosPlanificacion(
            @PathVariable Long id, @Valid @RequestBody CatalogDtos.UpdateParametroPlanificacionRequest request) {
        return catalogService.updateParametrosPlanificacion(id, request);
    }
}
