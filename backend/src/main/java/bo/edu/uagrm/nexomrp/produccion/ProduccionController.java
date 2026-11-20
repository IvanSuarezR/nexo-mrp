package bo.edu.uagrm.nexomrp.produccion;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.AnularRequest;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.CandidataMrp;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.CierreRequest;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.ConversionResponse;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.CrearOrdenRequest;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.DesdeMrpRequest;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.DetalleResponse;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.DisponibilidadResponse;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.OrdenProduccionResponse;
import bo.edu.uagrm.nexomrp.produccion.ProduccionDtos.ReporteMermasResponse;
import jakarta.validation.Valid;

/** Órdenes de producción (HU-30 a HU-33). El plan debe incluir el módulo PRODUCCION_BASICA. */
@RestController
@RequestMapping("/api/produccion")
public class ProduccionController {

    private final ProduccionService service;

    public ProduccionController(ProduccionService service) {
        this.service = service;
    }

    @GetMapping("/ordenes")
    @PreAuthorize("hasAuthority('PERMISO_PRODUCCION_CONSULTAR')")
    public List<OrdenProduccionResponse> listar(@RequestParam(required = false) EstadoOrdenProduccion estado) {
        return service.listar(estado);
    }

    @GetMapping("/opciones")
    @PreAuthorize("hasAuthority('PERMISO_PRODUCCION_CONSULTAR')")
    public ProduccionDtos.OpcionesResponse opciones() {
        return service.opciones();
    }

    @GetMapping("/ordenes/{id}")
    @PreAuthorize("hasAuthority('PERMISO_PRODUCCION_CONSULTAR')")
    public DetalleResponse detalle(@PathVariable Long id) {
        return service.detalle(id);
    }

    @PostMapping("/ordenes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_PRODUCCION_CREAR')")
    public OrdenProduccionResponse crear(@Valid @RequestBody CrearOrdenRequest request, Authentication auth) {
        return service.crear(request, auth.getName());
    }

    @GetMapping("/candidatas-mrp")
    @PreAuthorize("hasAuthority('PERMISO_PRODUCCION_CREAR')")
    public List<CandidataMrp> candidatasMrp() {
        return service.candidatasMrp();
    }

    @PostMapping("/ordenes/desde-mrp")
    @PreAuthorize("hasAuthority('PERMISO_PRODUCCION_CREAR')")
    public ConversionResponse desdeMrp(@Valid @RequestBody DesdeMrpRequest request, Authentication auth) {
        return service.desdeMrp(request, auth.getName());
    }

    @GetMapping("/ordenes/{id}/disponibilidad")
    @PreAuthorize("hasAuthority('PERMISO_PRODUCCION_CONSULTAR')")
    public DisponibilidadResponse disponibilidad(@PathVariable Long id) {
        return service.disponibilidad(id);
    }

    @PostMapping("/ordenes/{id}/liberar")
    @PreAuthorize("hasAuthority('PERMISO_PRODUCCION_LIBERAR')")
    public OrdenProduccionResponse liberar(@PathVariable Long id, Authentication auth) {
        return service.liberar(id, auth.getName());
    }

    @PostMapping("/ordenes/{id}/cierres")
    @PreAuthorize("hasAuthority('PERMISO_PRODUCCION_CERRAR')")
    public DetalleResponse cerrar(@PathVariable Long id, @Valid @RequestBody CierreRequest request,
            Authentication auth) {
        return service.cerrar(id, request, auth.getName());
    }

    @PostMapping("/ordenes/{id}/anular")
    @PreAuthorize("hasAuthority('PERMISO_PRODUCCION_CERRAR')")
    public OrdenProduccionResponse anular(@PathVariable Long id, @Valid @RequestBody AnularRequest request,
            Authentication auth) {
        return service.anular(id, request, auth.getName());
    }

    /** HU-33: merma real contra la teórica por componente. */
    @GetMapping("/mermas")
    @PreAuthorize("hasAnyAuthority('PERMISO_PRODUCCION_CONSULTAR', 'PERMISO_REPORTES_CONSULTAR')")
    public ReporteMermasResponse mermas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return service.mermas(desde, hasta);
    }
}
