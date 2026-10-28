package bo.edu.uagrm.nexomrp.compras;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.compras.ProveedorDtos.ArticuloProveedorRequest;
import bo.edu.uagrm.nexomrp.compras.ProveedorDtos.ArticuloProveedorResponse;
import bo.edu.uagrm.nexomrp.compras.ProveedorDtos.ArticuloProveedorUpdateRequest;
import bo.edu.uagrm.nexomrp.compras.ProveedorDtos.ProveedorRequest;
import bo.edu.uagrm.nexomrp.compras.ProveedorDtos.ProveedorResponse;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

/**
 * Gestión de proveedores y de los artículos que suministran (HU-25).
 *
 * <p>Las tablas {@code proveedor} y {@code articulo_proveedor} las crea
 * {@code V14__sprint2_5_saas.sql} (esquema autoritativo de {@code db2.5.txt}). La única
 * migración propia es {@code V17__sprint2_proveedores_permisos.sql} (permisos del módulo).</p>
 *
 * <p>Reglas: la razón social es única por empresa; el proveedor se <em>desactiva</em> (baja lógica),
 * no se borra; un artículo solo puede estar activo y pertenecer al tenant; y cada artículo admite
 * como máximo un proveedor predeterminado.</p>
 */
@Service
@Transactional
public class ProveedorService {

    private final ProveedorRepository proveedorRepository;
    private final ArticuloProveedorRepository articuloProveedorRepository;
    private final ArticuloRepository articuloRepository;

    public ProveedorService(
            ProveedorRepository proveedorRepository,
            ArticuloProveedorRepository articuloProveedorRepository,
            ArticuloRepository articuloRepository) {
        this.proveedorRepository = proveedorRepository;
        this.articuloProveedorRepository = articuloProveedorRepository;
        this.articuloRepository = articuloRepository;
    }

    // ------------------------------------------------------------- proveedores

    @Transactional(readOnly = true)
    public List<ProveedorResponse> listar(String razonSocial, Boolean activo) {
        String patron = razonSocial != null ? razonSocial.trim().toLowerCase() : null;
        return proveedorRepository.findByEmpresaIdOrderByRazonSocialAsc(idEmpresaActual()).stream()
            .filter(p -> patron == null || patron.isEmpty()
                || p.getRazonSocial().toLowerCase().contains(patron))
            .filter(p -> activo == null || p.isActivo() == activo)
            .map(ProveedorResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public ProveedorResponse obtener(Long id) {
        return ProveedorResponse.from(buscarPorId(id));
    }

    public ProveedorResponse crear(ProveedorRequest request) {
        Long idEmpresa = idEmpresaActual();
        String razonSocial = request.razonSocial().trim();
        if (proveedorRepository.existsByEmpresaIdAndRazonSocialIgnoreCase(idEmpresa, razonSocial)) {
            throw new ConflictException(
                "Ya existe un proveedor con la razón social '" + razonSocial + "'");
        }
        Proveedor proveedor = new Proveedor();
        proveedor.setEmpresaId(idEmpresa);
        aplicar(proveedor, request, razonSocial);
        return ProveedorResponse.from(proveedorRepository.save(proveedor));
    }

    public ProveedorResponse actualizar(Long id, ProveedorRequest request) {
        Long idEmpresa = idEmpresaActual();
        Proveedor proveedor = buscarPorId(id);
        String razonSocial = request.razonSocial().trim();
        if (proveedorRepository.existsByEmpresaIdAndRazonSocialIgnoreCaseAndIdNot(
                idEmpresa, razonSocial, id)) {
            throw new ConflictException(
                "Ya existe un proveedor con la razón social '" + razonSocial + "'");
        }
        aplicar(proveedor, request, razonSocial);
        return ProveedorResponse.from(proveedorRepository.saveAndFlush(proveedor));
    }

    /** Baja lógica: el proveedor se conserva para no romper las órdenes históricas. */
    public void desactivar(Long id) {
        Proveedor proveedor = buscarPorId(id);
        proveedor.setActivo(false);
        proveedorRepository.saveAndFlush(proveedor);
    }

    public ProveedorResponse activar(Long id) {
        Proveedor proveedor = buscarPorId(id);
        proveedor.setActivo(true);
        return ProveedorResponse.from(proveedorRepository.saveAndFlush(proveedor));
    }

    // ------------------------------------------------- artículos suministrados

    @Transactional(readOnly = true)
    public List<ArticuloProveedorResponse> listarArticulos(Long idProveedor) {
        Proveedor proveedor = buscarPorId(idProveedor);
        return articuloProveedorRepository
            .listarPorProveedor(idEmpresaActual(), proveedor.getId()).stream()
            .map(ArticuloProveedorResponse::from)
            .toList();
    }

    public ArticuloProveedorResponse asociarArticulo(Long idProveedor, ArticuloProveedorRequest request) {
        Long idEmpresa = idEmpresaActual();
        Proveedor proveedor = buscarPorId(idProveedor);
        Articulo articulo = validarArticulo(idEmpresa, request.idArticulo());
        if (articuloProveedorRepository
                .findByProveedorIdAndArticuloId(idEmpresa, proveedor.getId(), articulo.getId()).isPresent()) {
            throw new ConflictException("El artículo " + articulo.getCodigo()
                + " ya está asociado al proveedor " + proveedor.getRazonSocial());
        }
        ArticuloProveedor asociacion = new ArticuloProveedor(
            articulo, proveedor, request.precioUnitario(), request.tiempoEntregaDias());
        boolean predeterminado = Boolean.TRUE.equals(request.esPredeterminado());
        if (predeterminado) {
            desmarcarPredeterminados(idEmpresa, articulo.getId(), null);
        }
        asociacion.setEsPredeterminado(predeterminado);
        return ArticuloProveedorResponse.from(articuloProveedorRepository.save(asociacion));
    }

    public ArticuloProveedorResponse actualizarArticulo(
            Long idProveedor, Long idAsociacion, ArticuloProveedorUpdateRequest request) {
        Long idEmpresa = idEmpresaActual();
        buscarPorId(idProveedor);
        ArticuloProveedor asociacion = articuloProveedorRepository
            .findByProveedorIdAndProveedorEmpresaIdAndId(idProveedor, idEmpresa, idAsociacion)
            .orElseThrow(() -> new NotFoundException(
                "Asociación artículo-proveedor no encontrada con ID: " + idAsociacion));
        if (request.precioUnitario() != null) {
            asociacion.setPrecioUnitario(request.precioUnitario());
        }
        if (request.tiempoEntregaDias() != null) {
            asociacion.setTiempoEntregaDias(request.tiempoEntregaDias());
        }
        if (request.esPredeterminado() != null) {
            boolean predeterminado = request.esPredeterminado();
            if (predeterminado && !asociacion.isEsPredeterminado()) {
                desmarcarPredeterminados(idEmpresa, asociacion.getArticulo().getId(), asociacion.getId());
            }
            asociacion.setEsPredeterminado(predeterminado);
        }
        return ArticuloProveedorResponse.from(articuloProveedorRepository.saveAndFlush(asociacion));
    }

    public void eliminarArticulo(Long idProveedor, Long idAsociacion) {
        buscarPorId(idProveedor);
        ArticuloProveedor asociacion = articuloProveedorRepository
            .findByProveedorIdAndProveedorEmpresaIdAndId(idProveedor, idEmpresaActual(), idAsociacion)
            .orElseThrow(() -> new NotFoundException(
                "Asociación artículo-proveedor no encontrada con ID: " + idAsociacion));
        articuloProveedorRepository.delete(asociacion);
    }

    // ------------------------------------------------------------------ apoyo

    private void aplicar(Proveedor proveedor, ProveedorRequest request, String razonSocial) {
        proveedor.setRazonSocial(razonSocial);
        proveedor.setContacto(recortar(request.contacto()));
        proveedor.setTelefono(recortar(request.telefono()));
        proveedor.setEmail(recortar(request.email()));
        proveedor.setLeadTimeDias(request.leadTimeDias() != null ? request.leadTimeDias() : 1);
    }

    private Articulo validarArticulo(Long idEmpresa, Long idArticulo) {
        Articulo articulo = articuloRepository.findWithUnidadById(idArticulo)
            .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + idArticulo));
        if (articulo.getIdEmpresa() != null && !articulo.getIdEmpresa().equals(idEmpresa)) {
            throw new NotFoundException("Artículo no encontrado con ID: " + idArticulo);
        }
        if (!articulo.isActivo()) {
            throw new BadRequestException("El artículo " + articulo.getCodigo() + " está inactivo");
        }
        return articulo;
    }

    /** Deja un único proveedor predeterminado por artículo dentro del tenant. */
    private void desmarcarPredeterminados(Long idEmpresa, Long idArticulo, Long exceptoId) {
        for (ArticuloProveedor predeterminado
                : articuloProveedorRepository.predeterminadosDeArticulo(idEmpresa, idArticulo)) {
            if (exceptoId == null || !predeterminado.getId().equals(exceptoId)) {
                predeterminado.setEsPredeterminado(false);
                articuloProveedorRepository.save(predeterminado);
            }
        }
    }

    private Proveedor buscarPorId(Long id) {
        return proveedorRepository.findByEmpresaIdAndId(idEmpresaActual(), id)
            .orElseThrow(() -> new NotFoundException("Proveedor no encontrado con ID: " + id));
    }

    private Long idEmpresaActual() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
            throw new IllegalStateException("No se puede operar proveedores sin un contexto de tenant activo");
        }
        return TenantContext.requireTenantId();
    }

    private String recortar(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }
}
