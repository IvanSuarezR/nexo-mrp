package bo.edu.uagrm.nexomrp.catalog;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@Service
@Transactional
public class CatalogService {

    private final ArticuloRepository articuloRepository;
    private final UnidadMedidaRepository unidadMedidaRepository;
    private final ParametroPlanificacionRepository parametroPlanificacionRepository;
    private final bo.edu.uagrm.nexomrp.saas.service.LimiteService limiteService;
    private final bo.edu.uagrm.nexomrp.inventory.InventoryService inventoryService;
    private final bo.edu.uagrm.nexomrp.inventory.LoteRepository loteRepository;
    private final AbcClassificationCalculator abcClassificationCalculator = new AbcClassificationCalculator();

    public CatalogService(
            ArticuloRepository articuloRepository,
            UnidadMedidaRepository unidadMedidaRepository,
            ParametroPlanificacionRepository parametroPlanificacionRepository,
            bo.edu.uagrm.nexomrp.saas.service.LimiteService limiteService,
            bo.edu.uagrm.nexomrp.inventory.InventoryService inventoryService,
            bo.edu.uagrm.nexomrp.inventory.LoteRepository loteRepository) {
        this.articuloRepository = articuloRepository;
        this.unidadMedidaRepository = unidadMedidaRepository;
        this.parametroPlanificacionRepository = parametroPlanificacionRepository;
        this.limiteService = limiteService;
        this.inventoryService = inventoryService;
        this.loteRepository = loteRepository;
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ArticuloResponse> listArticulos(String query, TipoArticulo tipo, ClasificacionAbc clase) {
        return articuloRepository.findAllWithUnidad().stream()
                .filter(a -> query == null || query.isBlank()
                        || a.getCodigo().toLowerCase().contains(query.trim().toLowerCase())
                        || a.getDescripcion().toLowerCase().contains(query.trim().toLowerCase()))
                .filter(a -> tipo == null || a.getTipo() == tipo)
                .filter(a -> clase == null || a.getClasificacionAbc() == clase)
                .map(a -> CatalogDtos.ArticuloResponse.from(a))
                .toList();
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ArticuloResponse getArticulo(Long id) {
        return CatalogDtos.ArticuloResponse.from(getArticuloOrThrow(id));
    }

    public CatalogDtos.ArticuloResponse createArticulo(CatalogDtos.CreateArticuloRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated()
                    && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
                throw new IllegalStateException("No se puede crear un artículo sin contexto de tenant activo");
            }
            tenantId = TenantContext.requireTenantId();
        }
        Long idEmpresa = tenantId;
        limiteService.validarAltaArticulo(idEmpresa);

        String codigo = request.codigo().trim().toUpperCase();
        if (articuloRepository.existsByIdEmpresaAndCodigoIgnoreCase(idEmpresa, codigo)) {
            throw new ConflictException("Ya existe un artículo con el código: " + codigo);
        }

        UnidadMedida unidad = unidadMedidaRepository.findById(request.idUnidad())
                .orElseThrow(() -> new NotFoundException("Unidad de medida no encontrada con ID: " + request.idUnidad()));

        Articulo articulo = new Articulo(
                idEmpresa,
                unidad,
                codigo,
                request.descripcion().trim(),
                request.tipo(),
                request.origen(),
                request.leadTime(),
                request.consumoAnual()
        );
        articulo.setIdEmpresa(idEmpresa);
        if (Boolean.TRUE.equals(request.manejaLotes())) {
            articulo.setManejaLotes(true);
        }

        Articulo saved = articuloRepository.save(articulo);
        return CatalogDtos.ArticuloResponse.from(saved);
    }

    public CatalogDtos.ArticuloResponse updateArticulo(Long id, CatalogDtos.UpdateArticuloRequest request) {
        Articulo articulo = getArticuloOrThrow(id);

        if (request.activo() != null && !request.activo() && articulo.isActivo()) {
            verificarPermisoDesactivarArticulo();
        }

        Long idEmpresa = articulo.getIdEmpresa() != null ? articulo.getIdEmpresa() : TenantContext.getTenantId();
        if (idEmpresa == null) {
            var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated()
                    && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
                throw new IllegalStateException("No se puede actualizar un artículo sin contexto de tenant activo");
            }
            idEmpresa = TenantContext.requireTenantId();
        }

        String codigo = request.codigo().trim().toUpperCase();
        if (articuloRepository.existsByIdEmpresaAndCodigoIgnoreCaseAndIdNot(idEmpresa, codigo, id)) {
            throw new ConflictException("Ya existe un artículo con el código: " + codigo);
        }

        UnidadMedida unidad = unidadMedidaRepository.findById(request.idUnidad())
                .orElseThrow(() -> new NotFoundException("Unidad de medida no encontrada con ID: " + request.idUnidad()));

        articulo.setUnidadMedida(unidad);
        articulo.setCodigo(codigo);
        articulo.setDescripcion(request.descripcion().trim());
        articulo.setTipo(request.tipo());
        if (request.origen() != null) {
            articulo.setOrigen(request.origen());
        }
        articulo.setLeadTime(request.leadTime());
        if (request.activo() != null) {
            articulo.setActivo(request.activo());
        }
        if (request.consumoAnual() != null) {
            articulo.setConsumoAnual(request.consumoAnual());
        }

        if (request.manejaLotes() != null) {
            if (request.manejaLotes() && !articulo.isManejaLotes()) {
                String userEmail = "sistema";
                var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getName() != null) {
                    userEmail = auth.getName();
                }
                articulo = inventoryService.activarSeguimientoLotes(id, userEmail);
                articulo.setManejaLotes(true);
            } else if (!request.manejaLotes() && articulo.isManejaLotes()) {
                if (loteRepository.existsByArticuloId(id)) {
                    throw new ConflictException("No es posible desactivar el seguimiento por lotes porque el artículo ya posee lotes registrados.");
                }
                articulo.setManejaLotes(false);
            }
        }

        return CatalogDtos.ArticuloResponse.from(articuloRepository.save(articulo));
    }

    public void disableArticulo(Long id) {
        Articulo articulo = getArticuloOrThrow(id);
        articulo.setActivo(false);
        articuloRepository.save(articulo);
    }

    public CatalogDtos.ArticuloResponse activateArticulo(Long id) {
        Articulo articulo = getArticuloOrThrow(id);
        articulo.setActivo(true);
        return CatalogDtos.ArticuloResponse.from(articuloRepository.saveAndFlush(articulo));
    }

    public CatalogDtos.ArticuloResponse updateClaseAbcManual(Long id, ClasificacionAbc clase) {
        Articulo articulo = getArticuloOrThrow(id);
        articulo.setClasificacionAbc(clase);
        articulo.setAbcManual(true);
        return CatalogDtos.ArticuloResponse.from(articuloRepository.saveAndFlush(articulo));
    }

    public AbcCalculationResult calcularClasificacionAbc() {
        List<Articulo> articulos = articuloRepository.findActivosForAbcRecalculation(
                TenantContext.requireTenantId());
        BigDecimal totalConsumption = articulos.stream()
                .map(a -> a.getConsumoAnual() != null ? a.getConsumoAnual() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, (b1, b2) -> b1.add(b2));
        if (articulos.isEmpty()) {
            throw new BadRequestException(
                    "No se puede realizar la clasificación ABC. No existen artículos activos y elegibles para realizar el cálculo.");
        }
        if (totalConsumption.signum() <= 0) {
            throw new BadRequestException(
                    "No se puede realizar la clasificación ABC. No existen datos de consumo registrados para realizar el cálculo.");
        }

        abcClassificationCalculator.calculate(articulos)
                .forEach((id, classification) -> articulos.stream()
                        .filter(article -> article.getId().equals(id))
                        .findFirst()
                        .ifPresent(article -> article.setClasificacionAbc(classification)));

        articuloRepository.saveAllAndFlush(articulos);
        return new AbcCalculationResult(listArticulos(null, null, null), articulos.size());
    }

    public record AbcCalculationResult(List<CatalogDtos.ArticuloResponse> articles, int processedCount) {
    }

    // --- Parámetros de Planificación ---
    @Transactional(readOnly = true)
    public CatalogDtos.ParametroPlanificacionResponse getParametrosPlanificacion(Long articuloId) {
        Articulo articulo = getArticuloOrThrow(articuloId);
        ParametroPlanificacion param = parametroPlanificacionRepository.findWithArticuloByArticuloId(articuloId)
                .orElseGet(() -> new ParametroPlanificacion(articulo));
        return CatalogDtos.ParametroPlanificacionResponse.from(param);
    }

    public CatalogDtos.ParametroPlanificacionResponse updateParametrosPlanificacion(
            Long articuloId, CatalogDtos.UpdateParametroPlanificacionRequest request) {
        Articulo articulo = getArticuloOrThrow(articuloId);

        if (request.puntoReorden().compareTo(request.stockSeguridad()) < 0) {
            throw new BadRequestException("El punto de reorden no puede ser menor que el stock de seguridad.");
        }

        ParametroPlanificacion param = parametroPlanificacionRepository.findWithArticuloByArticuloId(articuloId)
                .orElseGet(() -> new ParametroPlanificacion(articulo));

        param.setStockSeguridad(request.stockSeguridad());
        param.setPuntoReorden(request.puntoReorden());
        param.setLoteMinimo(request.loteMinimo());
        param.setLoteMultiplo(request.loteMultiplo());
        param.setPoliticaLote(request.politicaLote());
        if (request.periodosPoq() != null) {
            param.setPeriodosPoq(request.periodosPoq());
        }

        return CatalogDtos.ParametroPlanificacionResponse.from(parametroPlanificacionRepository.save(param));
    }

    private Articulo getArticuloOrThrow(Long id) {
        return articuloRepository.findWithUnidadById(id)
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + id));
    }

    private void verificarPermisoDesactivarArticulo() {
        var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean autorizado = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "PERMISO_ARTICULOS_DESACTIVAR".equals(a.getAuthority()));
        if (!autorizado) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Se requiere el permiso de desactivación de artículos.");
        }
    }
}
