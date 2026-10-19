package bo.edu.uagrm.nexomrp.mrp;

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

import bo.edu.uagrm.nexomrp.mrp.MpsDtos.ConsolidacionResponse;
import bo.edu.uagrm.nexomrp.mrp.MpsDtos.ConsolidarRequest;
import bo.edu.uagrm.nexomrp.mrp.MpsDtos.MpsRequest;
import bo.edu.uagrm.nexomrp.mrp.MpsDtos.MpsResponse;
import jakarta.validation.Valid;

/**
 * Plan Maestro de Producción (HU-17). Permisos propios del módulo MPS.
 */
@RestController
@RequestMapping("/api/mps")
public class MpsController {

    private final MpsService mpsService;

    public MpsController(MpsService mpsService) {
        this.mpsService = mpsService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISO_MPS_CONSULTAR')")
    public List<MpsResponse> listar(
            @RequestParam(required = false) Long idArticulo,
            @RequestParam(required = false) Integer anio,
            @RequestParam(required = false) Integer semanaDesde,
            @RequestParam(required = false) Integer semanaHasta) {
        return mpsService.listar(idArticulo, anio, semanaDesde, semanaHasta);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISO_MPS_CONSULTAR')")
    public MpsResponse obtener(@PathVariable Long id) {
        return mpsService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_MPS_CREAR')")
    public MpsResponse crear(@Valid @RequestBody MpsRequest request) {
        return mpsService.crear(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISO_MPS_EDITAR')")
    public MpsResponse actualizar(@PathVariable Long id, @Valid @RequestBody MpsRequest request) {
        return mpsService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('PERMISO_MPS_ELIMINAR')")
    public void eliminar(@PathVariable Long id) {
        mpsService.eliminar(id);
    }

    /**
     * Consolida los pedidos firmes de clientes como demanda del MPS. Con el cuerpo vacío usa el
     * horizonte configurado (12 semanas por defecto desde la semana actual).
     */
    @PostMapping("/consolidar")
    @PreAuthorize("hasAuthority('PERMISO_MPS_EDITAR')")
    public ConsolidacionResponse consolidar(@Valid @RequestBody(required = false) ConsolidarRequest request) {
        return mpsService.consolidarPedidosFirmes(request);
    }

    /** Disponible para prometer (ATP) de un producto terminado (HU-18). */
    @GetMapping("/atp")
    @PreAuthorize("hasAuthority('PERMISO_MPS_CONSULTAR')")
    public MpsDtos.AtpResponse atp(
            @RequestParam Long idArticulo,
            @RequestParam(required = false) Integer anio,
            @RequestParam(required = false) Integer semanaDesde,
            @RequestParam(required = false) Integer semanaHasta) {
        return mpsService.calcularAtp(idArticulo, anio, semanaDesde, semanaHasta);
    }
}
