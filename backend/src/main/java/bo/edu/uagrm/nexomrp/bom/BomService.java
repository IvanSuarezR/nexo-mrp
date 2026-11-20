package bo.edu.uagrm.nexomrp.bom;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;

@Service
@Transactional
public class BomService {

    private final BomRepository bomRepository;
    private final BomDetalleRepository bomDetalleRepository;
    private final ArticuloRepository articuloRepository;

    public BomService(
            BomRepository bomRepository,
            BomDetalleRepository bomDetalleRepository,
            ArticuloRepository articuloRepository) {
        this.bomRepository = bomRepository;
        this.bomDetalleRepository = bomDetalleRepository;
        this.articuloRepository = articuloRepository;
    }

    @Transactional(readOnly = true)
    public List<BomDtos.BomResponse> listBoms(Long articuloId) {
        List<Bom> boms = articuloId != null
                ? bomRepository.findByArticuloId(articuloId)
                : bomRepository.findAllWithArticulo();

        return boms.stream().map(b -> {
            List<BomDetalle> dets = bomDetalleRepository.findWithComponenteByBomId(b.getId());
            b.setComponentes(dets);
            return BomDtos.BomResponse.from(b);
        }).toList();
    }

    /**
     * Estructura con la que se fabrica un artículo en una fecha: la que usan la liberación y el cierre de órdenes de
     * producción (Sprint 3). Vacío si el artículo no tiene una lista de materiales activa.
     */
    @Transactional(readOnly = true)
    public java.util.Optional<BomDtos.EstructuraVigente> estructuraVigente(Long articuloId, LocalDate fecha) {
        return versionVigente(articuloId, fecha).map(this::estructura);
    }

    /** La estructura de una versión concreta (la que se guardó en la orden de producción). */
    @Transactional(readOnly = true)
    public java.util.Optional<BomDtos.EstructuraVigente> estructuraDeVersion(Long bomId) {
        return bomRepository.findById(bomId).map(this::estructura);
    }

    /**
     * HU-09: la versión que rige en una fecha: la programada si ya empezó su vigencia; si no, la activa. Sin fecha, hoy.
     */
    @Transactional(readOnly = true)
    public java.util.Optional<Bom> versionVigente(Long articuloId, LocalDate fecha) {
        LocalDate dia = fecha != null ? fecha : LocalDate.now();
        List<Bom> versiones = bomRepository.vigentesYProgramadas(articuloId);
        java.util.Optional<Bom> rige = versiones.stream()
                .filter(b -> b.rigeEl(dia))
                .max(java.util.Comparator.comparing(b -> b.getVigenteDesde() != null ? b.getVigenteDesde() : b.getFecha()));
        // Una fecha anterior a la primera versión registrada (órdenes planificadas que ya debían empezar) usa la activa.
        return rige.or(() -> versiones.stream().filter(b -> b.getEstado() == EstadoBom.ACTIVO).findFirst());
    }

    /** Las versiones activa y programada de un artículo, para que el MRP explote cada semana con la suya. */
    @Transactional(readOnly = true)
    public List<Bom> versionesQueRigen(Long articuloId) {
        return bomRepository.vigentesYProgramadas(articuloId);
    }

    private BomDtos.EstructuraVigente estructura(Bom bom) {
        {
            List<BomDtos.ComponenteVigente> componentes = bomDetalleRepository.findWithComponenteByBomId(bom.getId())
                    .stream()
                    .map(d -> new BomDtos.ComponenteVigente(d.getComponente().getId(), d.getComponente().getCodigo(),
                            d.getComponente().getDescripcion(),
                            d.getComponente().getUnidadMedida() != null
                                    ? d.getComponente().getUnidadMedida().getSimbolo() : null,
                            d.getCantidad(), d.getMerma()))
                    .toList();
            return new BomDtos.EstructuraVigente(bom.getId(), bom.getVigenteDesde() != null ? bom.getVigenteDesde()
                    : bom.getFecha(), componentes);
        }
    }

    // --- HU-09: versiones ---

    /** Copia una versión como borrador con el número siguiente, para cambiarla sin tocar la vigente. */
    public BomDtos.BomResponse nuevaVersion(Long id, String nota) {
        Bom base = bomRepository.findWithDetallesById(id)
                .orElseThrow(() -> new NotFoundException("BOM no encontrado con ID: " + id));
        validarArticuloPadre(base.getArticulo());
        Bom nueva = new Bom(base.getArticulo());
        nueva.setFecha(LocalDate.now());
        nueva.setEstado(EstadoBom.BORRADOR);
        nueva.setVersion(bomRepository.ultimaVersion(base.getArticulo().getId()) + 1);
        nueva.setNotaVersion(nota == null || nota.isBlank() ? "Copia de la versión " + base.getVersion() : nota.trim());
        for (BomDetalle d : base.getComponentes()) {
            nueva.addComponente(new BomDetalle(nueva, d.getComponente(), d.getCantidad(), d.getMerma()));
        }
        return BomDtos.BomResponse.from(bomRepository.save(nueva));
    }

    /**
     * Activa una versión desde una fecha. Desde hoy o antes: pasa a ser la activa y la anterior queda inactiva hasta el
     * día previo. Desde una fecha futura: queda programada (reemplaza a otra programada) y la activa sigue rigiendo
     * hasta ese día.
     */
    public BomDtos.BomResponse activarVersion(Long id, LocalDate desde) {
        Bom bom = bomRepository.findWithDetallesById(id)
                .orElseThrow(() -> new NotFoundException("BOM no encontrado con ID: " + id));
        validarArticuloPadre(bom.getArticulo());
        if (bom.getComponentes().isEmpty()) {
            throw new ConflictException("La versión " + bom.getVersion() + " no tiene componentes.");
        }
        LocalDate hoy = LocalDate.now();
        LocalDate inicio = desde != null ? desde : hoy;
        Long articuloId = bom.getArticulo().getId();
        List<Bom> otras = bomRepository.vigentesYProgramadas(articuloId).stream()
                .filter(b -> !b.getId().equals(id)).toList();
        if (!inicio.isAfter(hoy)) {
            for (Bom b : otras) {
                if (b.getEstado() == EstadoBom.ACTIVO) {
                    b.setEstado(EstadoBom.INACTIVO);
                    b.setVigenteHasta(inicio.minusDays(1));
                } else {
                    b.setEstado(EstadoBom.BORRADOR);
                    b.setVigenteDesde(null);
                }
                bomRepository.save(b);
            }
            bom.setEstado(EstadoBom.ACTIVO);
        } else {
            otras.stream().filter(b -> b.getEstado() == EstadoBom.PROGRAMADA).forEach(b -> {
                b.setEstado(EstadoBom.BORRADOR);
                b.setVigenteDesde(null);
                bomRepository.save(b);
            });
            otras.stream().filter(b -> b.getEstado() == EstadoBom.ACTIVO).forEach(b -> {
                b.setVigenteHasta(inicio.minusDays(1));
                bomRepository.save(b);
            });
            bom.setEstado(EstadoBom.PROGRAMADA);
        }
        bom.setVigenteDesde(inicio);
        bom.setVigenteHasta(null);
        Bom guardada = bomRepository.save(bom);
        recalcularLowLevelCodes();
        return BomDtos.BomResponse.from(guardada);
    }

    /** Una versión programada cuya fecha ya llegó pasa a ser la activa (lo hace el MRP antes de calcular). */
    public int promoverProgramadas() {
        LocalDate hoy = LocalDate.now();
        int promovidas = 0;
        for (Bom programada : bomRepository.programadasQueYaRigen(hoy)) {
            bomRepository.vigentesYProgramadas(programada.getArticulo().getId()).stream()
                    .filter(b -> b.getEstado() == EstadoBom.ACTIVO && !b.getId().equals(programada.getId()))
                    .forEach(b -> {
                        b.setEstado(EstadoBom.INACTIVO);
                        if (b.getVigenteHasta() == null) {
                            b.setVigenteHasta(programada.getVigenteDesde().minusDays(1));
                        }
                        bomRepository.save(b);
                    });
            programada.setEstado(EstadoBom.ACTIVO);
            bomRepository.save(programada);
            promovidas++;
        }
        return promovidas;
    }

    /** Artículos que hoy tienen una lista de materiales activa (se pueden fabricar). */
    @Transactional(readOnly = true)
    public Set<Long> articulosConEstructuraActiva() {
        Set<Long> ids = new HashSet<>();
        bomRepository.findAllWithArticulo().stream()
                .filter(b -> b.getEstado() == EstadoBom.ACTIVO)
                .forEach(b -> ids.add(b.getArticulo().getId()));
        return ids;
    }

    @Transactional(readOnly = true)
    public BomDtos.BomResponse getBom(Long id) {
        Bom bom = bomRepository.findWithDetallesById(id)
                .orElseThrow(() -> new NotFoundException("BOM no encontrado con ID: " + id));
        return BomDtos.BomResponse.from(bom);
    }

    public BomDtos.BomResponse createBom(BomDtos.CreateBomRequest request) {
        Articulo articulo = articuloRepository.findWithUnidadById(request.idArticulo())
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + request.idArticulo()));
        validarArticuloPadre(articulo);

        EstadoBom estado = request.estado() != null ? request.estado() : EstadoBom.ACTIVO;

        if (estado == EstadoBom.ACTIVO && bomRepository.existsByArticuloIdAndEstado(articulo.getId(), EstadoBom.ACTIVO)) {
            throw new ConflictException("Ya existe un BOM activo para el artículo " + articulo.getCodigo());
        }

        validarComponentes(articulo.getId(), request.componentes());

        Bom bom = new Bom(articulo);
        bom.setFecha(request.fecha() != null ? request.fecha() : LocalDate.now());
        bom.setEstado(estado);
        bom.setVersion(bomRepository.ultimaVersion(articulo.getId()) + 1);
        if (estado == EstadoBom.ACTIVO) {
            bom.setVigenteDesde(bom.getFecha());
        }

        for (BomDtos.BomDetalleRequest det : request.componentes()) {
            Articulo comp = cargarComponenteActivo(det.idComponente());
            bom.addComponente(new BomDetalle(bom, comp, det.cantidad(), det.merma()));
        }

        Bom savedBom = bomRepository.save(bom);
        recalcularLowLevelCodes();

        return BomDtos.BomResponse.from(savedBom);
    }

    public BomDtos.BomResponse updateBom(Long id, BomDtos.UpdateBomRequest request) {
        Bom bom = bomRepository.findWithDetallesById(id)
                .orElseThrow(() -> new NotFoundException("BOM no encontrado con ID: " + id));
        validarArticuloPadre(bom.getArticulo());

        EstadoBom estado = request.estado() != null ? request.estado() : bom.getEstado();

        if (estado == EstadoBom.ACTIVO && bomRepository.existsByArticuloIdAndEstadoAndIdNot(bom.getArticulo().getId(), EstadoBom.ACTIVO, id)) {
            throw new ConflictException("Ya existe otro BOM activo para el artículo " + bom.getArticulo().getCodigo());
        }

        if (estado == EstadoBom.INACTIVO && bom.getEstado() != EstadoBom.INACTIVO) {
            verificarPermisoDesactivarBom();
        }

        Long idPadre = bom.getArticulo().getId();
        validarComponentes(idPadre, request.componentes());

        if (request.fecha() != null) {
            bom.setFecha(request.fecha());
        }
        if (estado == EstadoBom.ACTIVO && bom.getEstado() != EstadoBom.ACTIVO) {
            bom.setVigenteDesde(LocalDate.now());
            bom.setVigenteHasta(null);
        }
        if (estado == EstadoBom.INACTIVO && bom.getEstado() == EstadoBom.ACTIVO && bom.getVigenteHasta() == null) {
            bom.setVigenteHasta(LocalDate.now());
        }
        bom.setEstado(estado);

        Map<Long, BomDetalle> actuales = new HashMap<>();
        for (BomDetalle d : bom.getComponentes()) {
            actuales.put(d.getComponente().getId(), d);
        }

        Set<Long> solicitados = new HashSet<>();
        for (BomDtos.BomDetalleRequest det : request.componentes()) {
            solicitados.add(det.idComponente());
            Articulo comp = cargarComponenteActivo(det.idComponente());

            BomDetalle existente = actuales.get(det.idComponente());
            if (existente != null) {
                existente.setCantidad(det.cantidad());
                existente.setMerma(det.merma() != null ? det.merma() : BigDecimal.ZERO);
            } else {
                bom.addComponente(new BomDetalle(bom, comp, det.cantidad(), det.merma()));
            }
        }

        bom.getComponentes().removeIf(d -> !solicitados.contains(d.getComponente().getId()));

        Bom saved = bomRepository.save(bom);
        recalcularLowLevelCodes();

        return BomDtos.BomResponse.from(saved);
    }

    private void validarArticuloPadre(Articulo articulo) {
        if (!articulo.isActivo()) {
            throw new ConflictException("El artículo está desactivado: " + articulo.getCodigo());
        }
    }

    private void verificarPermisoDesactivarBom() {
        var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean autorizado = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "PERMISO_BOM_DESACTIVAR".equals(a.getAuthority()));
        if (!autorizado) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Se requiere el permiso de desactivación de BOM.");
        }
    }

    private Articulo cargarComponenteActivo(Long idComponente) {
        Articulo comp = articuloRepository.findWithUnidadById(idComponente)
                .orElseThrow(() -> new NotFoundException("Componente no encontrado con ID: " + idComponente));
        if (!comp.isActivo()) {
            throw new ConflictException("El componente está desactivado: " + comp.getCodigo());
        }
        return comp;
    }

    private void validarComponentes(Long idPadre, List<BomDtos.BomDetalleRequest> componentes) {
        Set<Long> vistos = new HashSet<>();
        for (BomDtos.BomDetalleRequest det : componentes) {
            if (det.idComponente().equals(idPadre)) {
                throw new ConflictException("Un artículo no puede ser componente de sí mismo.");
            }
            if (!vistos.add(det.idComponente())) {
                throw new ConflictException("El componente con ID " + det.idComponente() + " está repetido en la lista de materiales.");
            }
            validarReferenciaCircular(idPadre, det.idComponente(), new HashSet<>());
        }
    }

    public void disableBom(Long id) {
        Bom bom = bomRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("BOM no encontrado con ID: " + id));
        bom.setEstado(EstadoBom.INACTIVO);
        bomRepository.save(bom);
        recalcularLowLevelCodes();
    }

    // --- Explosión del Producto ---
    @Transactional(readOnly = true)
    public BomDtos.ExplosionNodoResponse explosion(Long articuloId) {
        Articulo articulo = articuloRepository.findWithUnidadById(articuloId)
                .orElseThrow(() -> new NotFoundException("Artículo no encontrado con ID: " + articuloId));

        return construirArbolExplosion(articulo, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ONE, 0, new HashSet<>());
    }

    private BomDtos.ExplosionNodoResponse construirArbolExplosion(
            Articulo articulo,
            BigDecimal cantPorUnidad,
            BigDecimal merma,
            BigDecimal acumuladoPadre,
            int nivel,
            Set<Long> visitadosEnRama) {

        visitadosEnRama.add(articulo.getId());

        BigDecimal factorMerma = BigDecimal.ONE.add(merma.divide(new BigDecimal("100.0"), 4, RoundingMode.HALF_UP));
        BigDecimal cantRequeridaAcumulada = nivel == 0
                ? BigDecimal.ONE
                : acumuladoPadre.multiply(cantPorUnidad).multiply(factorMerma);

        List<BomDtos.ExplosionNodoResponse> hijos = new ArrayList<>();
        bomRepository.findByArticuloIdAndEstado(articulo.getId(), EstadoBom.ACTIVO).ifPresent(bomActivo -> {
            List<BomDetalle> componentes = bomDetalleRepository.findWithComponenteByBomId(bomActivo.getId());
            for (BomDetalle d : componentes) {
                if (!visitadosEnRama.contains(d.getComponente().getId())) {
                    Set<Long> nuevaRama = new HashSet<>(visitadosEnRama);
                    hijos.add(construirArbolExplosion(d.getComponente(), d.getCantidad(), d.getMerma(), cantRequeridaAcumulada, nivel + 1, nuevaRama));
                }
            }
        });

        String simboloUnidad = articulo.getUnidadMedida() != null ? articulo.getUnidadMedida().getSimbolo() : "";

        return new BomDtos.ExplosionNodoResponse(
                nivel,
                articulo.getId(),
                articulo.getCodigo(),
                articulo.getDescripcion(),
                simboloUnidad,
                cantPorUnidad,
                merma,
                cantRequeridaAcumulada,
                articulo.getLeadTime(),
                articulo.getLowLevelCode(),
                hijos
        );
    }

    // --- Implosión del Producto ("Dónde se usa") ---
    @Transactional(readOnly = true)
    public List<BomDtos.ImplosionItemResponse> implosion(Long componenteId) {
        if (!articuloRepository.existsById(componenteId)) {
            throw new NotFoundException("Componente no encontrado con ID: " + componenteId);
        }

        List<BomDetalle> detalles = bomDetalleRepository.findWhereComponenteIsUsed(componenteId);
        return detalles.stream().map(d -> new BomDtos.ImplosionItemResponse(
                d.getBom().getId(),
                d.getBom().getArticulo().getId(),
                d.getBom().getArticulo().getCodigo(),
                d.getBom().getArticulo().getDescripcion(),
                d.getCantidad(),
                d.getMerma(),
                d.getBom().getEstado()
        )).toList();
    }

    // --- Algoritmo de Detección de Ciclos ---
    private void validarReferenciaCircular(Long idPadre, Long idComponente, Set<Long> visitados) {
        if (idComponente.equals(idPadre)) {
            throw new ConflictException("Referencia circular detectada: el artículo " + idPadre + " no puede ser componente de sí mismo ni de sus descendientes.");
        }
        if (!visitados.add(idComponente)) {
            return;
        }

        bomRepository.findByArticuloIdAndEstado(idComponente, EstadoBom.ACTIVO).ifPresent(bom -> {
            List<BomDetalle> hijos = bomDetalleRepository.findWithComponenteByBomId(bom.getId());
            for (BomDetalle hijo : hijos) {
                validarReferenciaCircular(idPadre, hijo.getComponente().getId(), visitados);
            }
        });
    }

    // --- Algoritmo de Cálculo Automático de Low-Level Code (Sp-29) ---
    public void recalcularLowLevelCodes() {
        List<Articulo> todosArticulos = articuloRepository.findAll();
        Map<Long, Integer> lowLevels = new HashMap<>();

        for (Articulo a : todosArticulos) {
            lowLevels.put(a.getId(), 0);
        }

        // Obtener todos los BOMs activos y sus dependencias
        // Las programadas (HU-09) cuentan: el MRP las explota desde su fecha y sus componentes deben tener nivel.
        List<Bom> bomsActivos = bomRepository.findAll().stream()
                .filter(b -> b.getEstado() == EstadoBom.ACTIVO || b.getEstado() == EstadoBom.PROGRAMADA)
                .toList();

        Map<Long, List<Long>> grafo = new HashMap<>();
        for (Bom b : bomsActivos) {
            List<BomDetalle> dets = bomDetalleRepository.findWithComponenteByBomId(b.getId());
            List<Long> hijos = dets.stream().map(d -> d.getComponente().getId()).toList();
            grafo.put(b.getArticulo().getId(), hijos);
        }

        // BFS / Nivelación Topológica: todos los artículos parten en nivel 0
        Queue<Long> cola = new ArrayDeque<>();
        for (Articulo a : todosArticulos) {
            cola.add(a.getId());
        }

        int iteraciones = 0;
        int maxIteraciones = todosArticulos.size() * 5;

        while (!cola.isEmpty() && iteraciones < maxIteraciones) {
            Long padreId = cola.poll();
            iteraciones++;
            int nivelPadre = lowLevels.getOrDefault(padreId, 0);

            List<Long> hijos = grafo.get(padreId);
            if (hijos != null) {
                for (Long hijoId : hijos) {
                    int nivelActualHijo = lowLevels.getOrDefault(hijoId, 0);
                    if (nivelActualHijo < nivelPadre + 1) {
                        lowLevels.put(hijoId, nivelPadre + 1);
                        cola.add(hijoId);
                    }
                }
            }
        }

        for (Articulo a : todosArticulos) {
            int calculatedLevel = lowLevels.getOrDefault(a.getId(), 0);
            if (!a.getLowLevelCode().equals(calculatedLevel)) {
                a.setLowLevelCode(calculatedLevel);
            }
        }

        articuloRepository.saveAll(todosArticulos);
    }
}
