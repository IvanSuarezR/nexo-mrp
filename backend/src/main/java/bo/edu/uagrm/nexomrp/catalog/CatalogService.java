package bo.edu.uagrm.nexomrp.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@Service
@Transactional
public class CatalogService {

    private final ArticuloRepository articuloRepository;
    private final UnidadMedidaRepository unidadMedidaRepository;
    private final ParametroPlanificacionRepository parametroPlanificacionRepository;

    public CatalogService(
            ArticuloRepository articuloRepository,
            UnidadMedidaRepository unidadMedidaRepository,
            ParametroPlanificacionRepository parametroPlanificacionRepository) {
        this.articuloRepository = articuloRepository;
        this.unidadMedidaRepository = unidadMedidaRepository;
        this.parametroPlanificacionRepository = parametroPlanificacionRepository;
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ArticuloResponse> listArticulos(String query, TipoArticulo tipo, ClasificacionAbc clase) {
        return articuloRepository.findAllWithUnidad().stream()
                .filter(a -> query == null || query.isBlank()
                        || a.getCodigo().toLowerCase().contains(query.trim().toLowerCase())
                        || a.getDescripcion().toLowerCase().contains(query.trim().toLowerCase()))
                .filter(a -> tipo == null || a.getTipo() == tipo)
                .filter(a -> clase == null || a.getClasificacionAbc() == clase)
                .map(CatalogDtos.ArticuloResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ArticuloResponse getArticulo(Long id) {
        return CatalogDtos.ArticuloResponse.from(getArticuloOrThrow(id));
    }

    public CatalogDtos.ArticuloResponse createArticulo(CatalogDtos.CreateArticuloRequest request) {
        String codigo = request.codigo().trim().toUpperCase();
        if (articuloRepository.existsByCodigoIgnoreCase(codigo)) {
            throw new ConflictException("Ya existe un artículo con el código: " + codigo);
        }

        UnidadMedida unidad = unidadMedidaRepository.findById(request.idUnidad())
                .orElseThrow(() -> new NotFoundException("Unidad de medida no encontrada con ID: " + request.idUnidad()));

        Articulo articulo = new Articulo(
                unidad,
                codigo,
                request.descripcion().trim(),
                request.tipo(),
                request.origen(),
                request.leadTime(),
                request.consumoAnual()
        );

        Articulo saved = articuloRepository.save(articulo);
        return CatalogDtos.ArticuloResponse.from(saved);
    }

    public CatalogDtos.ArticuloResponse updateArticulo(Long id, CatalogDtos.UpdateArticuloRequest request) {
        Articulo articulo = getArticuloOrThrow(id);

        if (request.activo() != null && !request.activo() && articulo.isActivo()) {
            verificarPermisoDesactivarArticulo();
        }

        String codigo = request.codigo().trim().toUpperCase();
        if (articuloRepository.existsByCodigoIgnoreCaseAndIdNot(codigo, id)) {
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

        return CatalogDtos.ArticuloResponse.from(articuloRepository.save(articulo));
    }

    public void disableArticulo(Long id) {
        Articulo articulo = getArticuloOrThrow(id);
        articulo.setActivo(false);
        articuloRepository.save(articulo);
    }

    public CatalogDtos.ArticuloResponse updateClaseAbcManual(Long id, ClasificacionAbc clase) {
        Articulo articulo = getArticuloOrThrow(id);
        articulo.setClasificacionAbc(clase);
        articulo.setAbcManual(true);
        return CatalogDtos.ArticuloResponse.from(articuloRepository.save(articulo));
    }

    public void calcularClasificacionAbc() {
        List<Articulo> articulos = articuloRepository.findActivosForAbcRecalculation();
        if (articulos.isEmpty()) {
            return;
        }

        BigDecimal totalConsumo = articulos.stream()
                .map(Articulo::getConsumoAnual)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalConsumo.compareTo(BigDecimal.ZERO) <= 0) {
            for (Articulo a : articulos) {
                a.setClasificacionAbc(ClasificacionAbc.C);
            }
            articuloRepository.saveAll(articulos);
            return;
        }

        BigDecimal acumulado = BigDecimal.ZERO;
        BigDecimal cien = new BigDecimal("100.0");
        BigDecimal ochenta = new BigDecimal("80.0");
        BigDecimal noventaYCinco = new BigDecimal("95.0");

        for (Articulo a : articulos) {
            BigDecimal previo = acumulado;
            acumulado = acumulado.add(a.getConsumoAnual());
            BigDecimal pctPrevio = previo.multiply(cien).divide(totalConsumo, 4, RoundingMode.HALF_UP);

            if (pctPrevio.compareTo(ochenta) < 0) {
                a.setClasificacionAbc(ClasificacionAbc.A);
            } else if (pctPrevio.compareTo(noventaYCinco) < 0) {
                a.setClasificacionAbc(ClasificacionAbc.B);
            } else {
                a.setClasificacionAbc(ClasificacionAbc.C);
            }
        }

        articuloRepository.saveAll(articulos);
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
