package bo.edu.uagrm.nexomrp.demand;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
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

import bo.edu.uagrm.nexomrp.demand.PedidoClienteDtos.PedidoRequest;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDtos.PedidoResponse;
import jakarta.validation.Valid;

/**
 * Pedidos de clientes (HU-16). Se reutilizan los permisos ARTICULOS_* hasta definir permisos propios.
 */
@RestController
@RequestMapping("/api/pedidos-clientes")
public class PedidoClienteController {

    private final PedidoClienteService pedidoService;

    public PedidoClienteController(PedidoClienteService pedidoService) {
        this.pedidoService = pedidoService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CONSULTAR')")
    public List<PedidoResponse> listar(
            @RequestParam(required = false) EstadoPedido estado,
            @RequestParam(required = false) String cliente,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return pedidoService.listar(estado, cliente, desde, hasta);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CONSULTAR')")
    public PedidoResponse obtener(@PathVariable Long id) {
        return pedidoService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_CREAR')")
    public PedidoResponse crear(@Valid @RequestBody PedidoRequest request) {
        return pedidoService.crear(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_EDITAR')")
    public PedidoResponse actualizar(@PathVariable Long id, @Valid @RequestBody PedidoRequest request) {
        return pedidoService.actualizar(id, request);
    }

    /** Cancela el pedido (baja lógica), igual que el resto de módulos usa DELETE para desactivar. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('PERMISO_ARTICULOS_DESACTIVAR')")
    public void cancelar(@PathVariable Long id) {
        pedidoService.cancelar(id);
    }
}
