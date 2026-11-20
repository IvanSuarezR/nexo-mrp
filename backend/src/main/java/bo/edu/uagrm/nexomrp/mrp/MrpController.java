package bo.edu.uagrm.nexomrp.mrp;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.mrp.MrpDtos.EjecutarMrpRequest;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.MensajeExcepcionResponse;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.MrpCorridaResponse;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.MrpMatrizFilaResponse;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.OrdenPlanificadaResponse;
import bo.edu.uagrm.nexomrp.mrp.MrpDtos.PeggingFilaResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/mrp")
public class MrpController {

    private final MrpService mrpService;

    public MrpController(MrpService mrpService) {
        this.mrpService = mrpService;
    }

    @PostMapping("/ejecutar")
    @PreAuthorize("hasAuthority('PERMISO_MRP_EJECUTAR')")
    public ResponseEntity<MrpCorridaResponse> ejecutar(@Valid @RequestBody(required = false) EjecutarMrpRequest request) {
        return ResponseEntity.ok(mrpService.ejecutarMrp(request));
    }

    /** Libera una orden planificada para ejecutarla, la cancela o la devuelve a planificada. */
    @PatchMapping("/ordenes/{id}/estado")
    @PreAuthorize("hasAuthority('PERMISO_MRP_EJECUTAR')")
    public MrpDtos.OrdenPlanificadaResponse cambiarEstadoOrden(@PathVariable Long id,
            @Valid @RequestBody MrpDtos.CambiarEstadoOrdenRequest request) {
        return mrpService.cambiarEstadoOrden(id, request.estado());
    }

    @GetMapping("/corridas")
    @PreAuthorize("hasAnyAuthority('PERMISO_MRP_CONSULTAR', 'PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<List<MrpCorridaResponse>> listarCorridas() {
        return ResponseEntity.ok(mrpService.listarCorridas());
    }

    @GetMapping("/corridas/{id}")
    @PreAuthorize("hasAuthority('PERMISO_MRP_CONSULTAR')")
    public ResponseEntity<MrpCorridaResponse> obtenerCorrida(@PathVariable Long id) {
        return ResponseEntity.ok(mrpService.obtenerCorrida(id));
    }

    @GetMapping("/corridas/{id}/matriz")
    @PreAuthorize("hasAnyAuthority('PERMISO_MRP_CONSULTAR', 'PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<List<MrpMatrizFilaResponse>> obtenerMatriz(
            @PathVariable Long id,
            @RequestParam(required = false) Long articuloId) {
        return ResponseEntity.ok(mrpService.obtenerMatriz(id, articuloId));
    }

    @GetMapping("/corridas/{id}/ordenes")
    @PreAuthorize("hasAuthority('PERMISO_MRP_CONSULTAR')")
    public ResponseEntity<List<OrdenPlanificadaResponse>> obtenerOrdenes(
            @PathVariable Long id,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String estado) {
        return ResponseEntity.ok(mrpService.obtenerOrdenes(id, tipo, estado));
    }

    @GetMapping("/corridas/{id}/excepciones")
    @PreAuthorize("hasAuthority('PERMISO_MRP_CONSULTAR')")
    public ResponseEntity<List<MensajeExcepcionResponse>> obtenerExcepciones(@PathVariable Long id) {
        return ResponseEntity.ok(mrpService.obtenerExcepciones(id));
    }

    /** HU-24: compara la corrida con otra (por defecto, la oficial vigente). */
    @GetMapping("/corridas/{id}/comparar")
    @PreAuthorize("hasAuthority('PERMISO_MRP_CONSULTAR')")
    public MrpDtos.ComparacionResponse comparar(@PathVariable Long id,
            @org.springframework.web.bind.annotation.RequestParam(required = false) Long con) {
        return mrpService.compararCorridas(id, con);
    }

    @GetMapping("/corridas/{id}/pegging")
    @PreAuthorize("hasAuthority('PERMISO_MRP_CONSULTAR')")
    public ResponseEntity<List<PeggingFilaResponse>> obtenerPegging(
            @PathVariable Long id,
            @RequestParam(required = false) Long articuloId) {
        return ResponseEntity.ok(mrpService.obtenerPegging(id, articuloId));
    }
}
