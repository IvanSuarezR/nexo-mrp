package bo.edu.uagrm.nexomrp.compras.orden;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.CandidataCompra;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.ConversionResponse;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.DesdeMrpRequest;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.DetalleResponse;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.EvaluacionProveedor;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.MotivoRequest;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.OpcionesResponse;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.OrdenCompraResponse;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.OrdenRequest;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.PrecioProveedor;
import bo.edu.uagrm.nexomrp.compras.orden.ComprasDtos.RecepcionRequest;
import jakarta.validation.Valid;

/** Órdenes de compra (HU-26 a HU-29). El plan debe incluir el módulo PROVEEDORES. */
@RestController
@RequestMapping("/api/compras")
public class OrdenCompraController {

    private final OrdenCompraService service;
    private final OrdenCompraPdf pdf;

    public OrdenCompraController(OrdenCompraService service, OrdenCompraPdf pdf) {
        this.service = service;
        this.pdf = pdf;
    }

    @GetMapping("/ordenes")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_CONSULTAR')")
    public List<OrdenCompraResponse> listar(@RequestParam(required = false) EstadoOrdenCompra estado) {
        return service.listar(estado);
    }

    @GetMapping("/ordenes/{id}")
    @PreAuthorize("hasAnyAuthority('PERMISO_COMPRAS_CONSULTAR', 'PERMISO_COMPRAS_RECIBIR')")
    public DetalleResponse detalle(@PathVariable Long id) {
        return service.detalle(id);
    }

    @GetMapping(value = "/ordenes/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_CONSULTAR')")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        byte[] archivo = pdf.generar(id);
        String codigo = service.detalle(id).orden().codigo();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + codigo + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(archivo);
    }

    @GetMapping("/opciones")
    @PreAuthorize("hasAnyAuthority('PERMISO_COMPRAS_CONSULTAR', 'PERMISO_COMPRAS_RECIBIR')")
    public OpcionesResponse opciones() {
        return service.opciones();
    }

    @GetMapping("/proveedores/{id}/precios")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_CREAR')")
    public List<PrecioProveedor> precios(@PathVariable Long id) {
        return service.precios(id);
    }

    @PostMapping("/ordenes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_CREAR')")
    public OrdenCompraResponse crear(@Valid @RequestBody OrdenRequest request, Authentication auth) {
        return service.crear(request, auth.getName());
    }

    @PutMapping("/ordenes/{id}")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_CREAR')")
    public OrdenCompraResponse actualizar(@PathVariable Long id, @Valid @RequestBody OrdenRequest request) {
        return service.actualizar(id, request);
    }

    @GetMapping("/candidatas-mrp")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_CREAR')")
    public List<CandidataCompra> candidatas() {
        return service.candidatasMrp();
    }

    @PostMapping("/ordenes/desde-mrp")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_CREAR')")
    public ConversionResponse desdeMrp(@Valid @RequestBody DesdeMrpRequest request, Authentication auth) {
        return service.desdeMrp(request.ordenesPlanificadas(), auth.getName());
    }

    @PostMapping("/ordenes/{id}/enviar")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_CREAR')")
    public OrdenCompraResponse enviar(@PathVariable Long id, Authentication auth) {
        return service.enviar(id, auth.getName());
    }

    @PostMapping("/ordenes/{id}/aprobar")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_APROBAR')")
    public OrdenCompraResponse aprobar(@PathVariable Long id, Authentication auth) {
        return service.aprobar(id, auth.getName());
    }

    @PostMapping("/ordenes/{id}/rechazar")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_APROBAR')")
    public OrdenCompraResponse rechazar(@PathVariable Long id, @Valid @RequestBody MotivoRequest request,
            Authentication auth) {
        return service.rechazar(id, request.motivo(), auth.getName());
    }

    @PostMapping("/ordenes/{id}/cancelar")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_CREAR')")
    public OrdenCompraResponse cancelar(@PathVariable Long id, @Valid @RequestBody MotivoRequest request) {
        return service.cancelar(id, request.motivo());
    }

    /** HU-27 y HU-45: recibir total o parcialmente, desde la web o el celular. */
    @PostMapping("/ordenes/{id}/recepciones")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_RECIBIR')")
    public DetalleResponse recibir(@PathVariable Long id, @Valid @RequestBody RecepcionRequest request,
            Authentication auth) {
        return service.recibir(id, request, auth.getName());
    }

    @GetMapping("/por-recibir")
    @PreAuthorize("hasAuthority('PERMISO_COMPRAS_RECIBIR')")
    public List<OrdenCompraResponse> porRecibir() {
        return service.porRecibir();
    }

    /** HU-29: también lo consulta quien solo ve proveedores (ficha del proveedor). */
    @GetMapping("/evaluacion-proveedores")
    @PreAuthorize("hasAnyAuthority('PERMISO_COMPRAS_CONSULTAR', 'PERMISO_PROVEEDORES_CONSULTAR')")
    public List<EvaluacionProveedor> evaluacion(@RequestParam(required = false) Long proveedorId) {
        return service.evaluacion(proveedorId);
    }
}
