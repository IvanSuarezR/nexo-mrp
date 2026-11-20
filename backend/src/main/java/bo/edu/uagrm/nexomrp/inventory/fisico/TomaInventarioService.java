package bo.edu.uagrm.nexomrp.inventory.fisico;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.InventoryService;
import bo.edu.uagrm.nexomrp.inventory.InventoryService.MovimientoInterno;
import bo.edu.uagrm.nexomrp.inventory.OrigenMovimiento;
import bo.edu.uagrm.nexomrp.inventory.TipoMovimiento;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * HU-15: inventario físico. Al abrir se guarda el saldo del sistema de cada artículo del almacén; se cuenta; al aprobar,
 * el stock queda igual a lo contado con un ajuste positivo o negativo por diferencia (origen INVENTARIO_FISICO).
 */
@Service
@Transactional
public class TomaInventarioService {

    private static final ZoneId ZONA = ZoneId.of("America/La_Paz");

    private final TomaInventarioRepository tomas;
    private final AlmacenRepository almacenes;
    private final ArticuloRepository articulos;
    private final UsuarioRepository usuarios;
    private final InventoryService inventoryService;

    public TomaInventarioService(TomaInventarioRepository tomas, AlmacenRepository almacenes,
            ArticuloRepository articulos, UsuarioRepository usuarios, InventoryService inventoryService) {
        this.tomas = tomas;
        this.almacenes = almacenes;
        this.articulos = articulos;
        this.usuarios = usuarios;
        this.inventoryService = inventoryService;
    }

    @Transactional(readOnly = true)
    public List<TomaResumen> listar() {
        return tomas.listarTodas().stream().map(t -> new TomaResumen(t.getId(), t.getCodigo(), t.getAlmacen().getId(),
                t.getAlmacen().getNombre(), t.getEstado().name(), t.getAbiertaPor(), t.getAprobadaPor(),
                t.getFechaApertura(), t.getFechaCierre(), t.getLineas().size(),
                (int) t.getLineas().stream().filter(l -> l.getCantidadContada() != null).count())).toList();
    }

    @Transactional(readOnly = true)
    public TomaDetalle detalle(Long id) {
        TomaInventario t = buscar(id);
        boolean abierta = t.getEstado() == TomaInventario.Estado.ABIERTA;
        List<LineaDetalle> lineas = t.getLineas().stream()
                .sorted(Comparator.comparing(l -> l.getArticulo().getCodigo()))
                .map(l -> {
                    BigDecimal hoy = abierta ? inventoryService.disponibleEnAlmacen(l.getArticulo().getId(),
                            t.getAlmacen().getId()) : null;
                    BigDecimal base = hoy != null ? hoy : l.getCantidadSistema();
                    BigDecimal diferencia = l.getCantidadContada() == null ? null : l.getCantidadContada().subtract(base);
                    return new LineaDetalle(l.getId(), l.getArticulo().getId(), l.getArticulo().getCodigo(),
                            l.getArticulo().getDescripcion(), l.getArticulo().getUnidadMedida() != null
                                    ? l.getArticulo().getUnidadMedida().getSimbolo() : null,
                            l.getCantidadSistema(), hoy, l.getCantidadContada(), diferencia, l.getContadoPor());
                })
                .toList();
        return new TomaDetalle(t.getId(), t.getCodigo(), t.getAlmacen().getId(), t.getAlmacen().getNombre(),
                t.getEstado().name(), t.getObservaciones(), t.getAbiertaPor(), t.getAprobadaPor(), t.getFechaApertura(),
                t.getFechaCierre(), lineas);
    }

    /** Abre la toma con el saldo actual de cada artículo del almacén. */
    public TomaDetalle abrir(AbrirRequest request, String email) {
        inventoryService.almacenActivo(request.almacenId());
        if (tomas.existsByAlmacenIdAndEstado(request.almacenId(), TomaInventario.Estado.ABIERTA)) {
            throw new ConflictException("Ese almacén ya tiene una toma de inventario abierta: termínala o anúlala.");
        }
        TomaInventario toma = new TomaInventario(siguienteCodigo(), almacenes.getReferenceById(request.almacenId()),
                nombre(email), limpio(request.observaciones()));
        inventoryService.listSaldos(null, request.almacenId()).stream()
                .sorted(Comparator.comparing(s -> s.codigoArticulo()))
                .forEach(s -> toma.agregar(articulos.getReferenceById(s.idArticulo()), s.cantidadDisponible()));
        tomas.save(toma);
        return detalle(toma.getId());
    }

    /** Un artículo que está en el estante pero no en el sistema (saldo cero). */
    public TomaDetalle agregarArticulo(Long id, Long articuloId) {
        TomaInventario toma = abierta(id);
        if (toma.getLineas().stream().anyMatch(l -> l.getArticulo().getId().equals(articuloId))) {
            throw new ConflictException("Ese artículo ya está en la toma.");
        }
        Articulo articulo = articulos.findById(articuloId)
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + articuloId));
        toma.agregar(articulo, inventoryService.disponibleEnAlmacen(articuloId, toma.getAlmacen().getId()));
        tomas.save(toma);
        return detalle(id);
    }

    public TomaDetalle contar(Long id, List<ConteoRequest> conteos, String email) {
        TomaInventario toma = abierta(id);
        Map<Long, TomaInventario.Linea> porId = new HashMap<>();
        toma.getLineas().forEach(l -> porId.put(l.getId(), l));
        String quien = nombre(email);
        for (ConteoRequest c : conteos) {
            TomaInventario.Linea linea = porId.get(c.lineaId());
            if (linea == null) {
                throw new BadRequestException("La línea " + c.lineaId() + " no es de la toma " + toma.getCodigo() + ".");
            }
            linea.contar(c.cantidadContada() == null ? null : c.cantidadContada().setScale(4, RoundingMode.HALF_UP),
                    c.cantidadContada() == null ? null : quien);
        }
        tomas.save(toma);
        return detalle(id);
    }

    /**
     * Sp3-23: ajusta cada artículo contado a lo contado (la diferencia contra el saldo de hoy) y cierra la toma. Lo que
     * no se contó no se toca.
     */
    public TomaDetalle aprobar(Long id, String email) {
        TomaInventario toma = abierta(id);
        long contadas = toma.getLineas().stream().filter(l -> l.getCantidadContada() != null).count();
        if (contadas == 0) {
            throw new BadRequestException("Cuenta al menos un artículo antes de aprobar el ajuste.");
        }
        Long almacen = toma.getAlmacen().getId();
        for (TomaInventario.Linea l : toma.getLineas()) {
            if (l.getCantidadContada() == null) {
                continue;
            }
            BigDecimal hoy = inventoryService.disponibleEnAlmacen(l.getArticulo().getId(), almacen);
            BigDecimal diferencia = l.getCantidadContada().subtract(hoy);
            if (diferencia.signum() == 0) {
                continue;
            }
            inventoryService.registrarMovimientoInterno(new MovimientoInterno(l.getArticulo().getId(), almacen,
                    diferencia.signum() > 0 ? TipoMovimiento.AJUSTE_POSITIVO : TipoMovimiento.AJUSTE_NEGATIVO,
                    diferencia.abs(), "Inventario físico " + toma.getCodigo(), email, OrigenMovimiento.INVENTARIO_FISICO,
                    toma.getCodigo()));
        }
        toma.cerrar(TomaInventario.Estado.APROBADA, nombre(email));
        tomas.save(toma);
        return detalle(id);
    }

    public TomaDetalle anular(Long id, String email) {
        TomaInventario toma = abierta(id);
        toma.cerrar(TomaInventario.Estado.ANULADA, nombre(email));
        tomas.save(toma);
        return detalle(id);
    }

    private TomaInventario buscar(Long id) {
        return tomas.buscar(id).orElseThrow(() -> new NotFoundException("Toma de inventario no encontrada: " + id));
    }

    private TomaInventario abierta(Long id) {
        TomaInventario toma = buscar(id);
        if (toma.getEstado() != TomaInventario.Estado.ABIERTA) {
            throw new ConflictException("La toma " + toma.getCodigo() + " ya está cerrada.");
        }
        return toma;
    }

    /** TI-2026-0001, consecutivo por empresa y año. */
    private String siguienteCodigo() {
        String prefijo = "TI-" + LocalDate.now(ZONA).getYear() + "-";
        long numero = tomas.countByCodigoStartingWith(prefijo);
        String codigo;
        do {
            numero++;
            codigo = prefijo + String.format("%04d", numero);
        } while (tomas.existsByCodigo(codigo));
        return codigo;
    }

    private String nombre(String email) {
        return usuarios.findByEmailIgnoreCase(email).map(u -> (u.getNombre() + " " + u.getApellido()).trim()).orElse(email);
    }

    private static String limpio(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    public record AbrirRequest(@NotNull(message = "Elige el almacén.") Long almacenId, @Size(max = 500) String observaciones) {
    }

    public record ConteoRequest(@NotNull Long lineaId,
            @DecimalMin(value = "0", message = "Lo contado no puede ser negativo.") BigDecimal cantidadContada) {
    }

    public record AgregarRequest(@NotNull Long articuloId) {
    }

    public record TomaResumen(Long id, String codigo, Long almacenId, String almacen, String estado, String abiertaPor,
            String aprobadaPor, Instant fechaApertura, Instant fechaCierre, int articulos, int contados) {
    }

    /**
     * @param cantidadHoy saldo del sistema ahora (solo mientras la toma está abierta): el ajuste se calcula contra él.
     * @param diferencia  lo contado menos el saldo (de hoy si está abierta; el del cierre si ya se aprobó).
     */
    public record LineaDetalle(Long id, Long articuloId, String codigo, String descripcion, String unidad,
            BigDecimal cantidadSistema, BigDecimal cantidadHoy, BigDecimal cantidadContada, BigDecimal diferencia,
            String contadoPor) {
    }

    public record TomaDetalle(Long id, String codigo, Long almacenId, String almacen, String estado,
            String observaciones, String abiertaPor, String aprobadaPor, Instant fechaApertura, Instant fechaCierre,
            List<LineaDetalle> lineas) {
    }
}
