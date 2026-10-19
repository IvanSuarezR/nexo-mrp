package bo.edu.uagrm.nexomrp.demand;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDtos.LineaRequest;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDtos.PedidoRequest;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDtos.PedidoResponse;

@Service
@Transactional
public class PedidoClienteService {

    /** El "hoy" de negocio es el de Bolivia; el servidor (Cloud Run) corre en UTC. */
    private static final ZoneId ZONA_NEGOCIO = ZoneId.of("America/La_Paz");
    private static final LocalDate FECHA_MINIMA = LocalDate.of(1900, 1, 1);
    private static final LocalDate FECHA_MAXIMA = LocalDate.of(9999, 12, 31);

    private final PedidoClienteRepository pedidoRepository;
    private final ArticuloRepository articuloRepository;

    public PedidoClienteService(PedidoClienteRepository pedidoRepository, ArticuloRepository articuloRepository) {
        this.pedidoRepository = pedidoRepository;
        this.articuloRepository = articuloRepository;
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> listar(EstadoPedido estado, String cliente, LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new BadRequestException("La fecha 'desde' no puede ser posterior a la fecha 'hasta'");
        }
        Collection<EstadoPedido> estados = estado != null ? List.of(estado) : List.of(EstadoPedido.values());
        String patron = "%" + (cliente == null ? "" : cliente.trim().toLowerCase(Locale.ROOT)) + "%";
        return pedidoRepository
            .buscar(estados, patron, desde != null ? desde : FECHA_MINIMA, hasta != null ? hasta : FECHA_MAXIMA)
            .stream()
            .map(PedidoResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public PedidoResponse obtener(Long id) {
        return PedidoResponse.from(buscarConDetalle(id));
    }

    public PedidoResponse crear(PedidoRequest request) {
        LocalDate hoy = LocalDate.now(ZONA_NEGOCIO);
        validarFechaComprometida(request.fechaComprometida(), hoy);

        PedidoCliente pedido = new PedidoCliente(
            request.clienteNombre().trim(), normalizarContacto(request.clienteContacto()), request.fechaComprometida());
        pedido.setFechaRegistro(hoy);
        cargarLineas(pedido, request.lineas());
        return PedidoResponse.from(pedidoRepository.save(pedido));
    }

    public PedidoResponse actualizar(Long id, PedidoRequest request) {
        PedidoCliente pedido = buscarConDetalle(id);
        if (pedido.getEstado() == EstadoPedido.CANCELADO) {
            throw new ConflictException("No se puede editar un pedido cancelado");
        }
        validarFechaComprometida(request.fechaComprometida(), pedido.getFechaRegistro());

        pedido.setClienteNombre(request.clienteNombre().trim());
        pedido.setClienteContacto(normalizarContacto(request.clienteContacto()));
        pedido.setFechaComprometida(request.fechaComprometida());
        pedido.getDetalles().clear();
        cargarLineas(pedido, request.lineas());
        return PedidoResponse.from(pedidoRepository.saveAndFlush(pedido));
    }

    /** Cancelación lógica: el pedido se conserva con estado CANCELADO. */
    public void cancelar(Long id) {
        PedidoCliente pedido = pedidoRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("Pedido no encontrado con ID: " + id));
        if (pedido.getEstado() == EstadoPedido.CANCELADO) {
            throw new ConflictException("El pedido ya está cancelado");
        }
        pedido.setEstado(EstadoPedido.CANCELADO);
    }

    private PedidoCliente buscarConDetalle(Long id) {
        return pedidoRepository.findConDetalleById(id)
            .orElseThrow(() -> new NotFoundException("Pedido no encontrado con ID: " + id));
    }

    private void validarFechaComprometida(LocalDate fechaComprometida, LocalDate fechaRegistro) {
        if (fechaComprometida.isBefore(fechaRegistro)) {
            throw new BadRequestException("La fecha comprometida no puede ser anterior a la fecha de registro del pedido ("
                + fechaRegistro + ")");
        }
    }

    private void cargarLineas(PedidoCliente pedido, List<LineaRequest> lineas) {
        for (LineaRequest linea : lineas) {
            Articulo articulo = articuloRepository.findWithUnidadById(linea.idArticulo())
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + linea.idArticulo()));
            if (!articulo.isActivo()) {
                throw new BadRequestException("El artículo " + articulo.getCodigo() + " está inactivo");
            }
            if (articulo.getTipo() != TipoArticulo.PRODUCTO_TERMINADO) {
                throw new BadRequestException("El artículo " + articulo.getCodigo() + " no es un producto terminado");
            }
            pedido.addDetalle(new PedidoClienteDetalle(articulo, linea.cantidad()));
        }
    }

    private String normalizarContacto(String contacto) {
        return contacto == null || contacto.isBlank() ? null : contacto.trim();
    }
}
