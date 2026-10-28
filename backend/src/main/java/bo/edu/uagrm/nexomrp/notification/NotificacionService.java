package bo.edu.uagrm.nexomrp.notification;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Service
@Transactional
public class NotificacionService {
    private final NotificacionRepository notificacionRepository;
    private final PreferenciaNotificacionRepository preferenciaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ParametroPlanificacionRepository parametroRepository;
    private final StockRepository stockRepository;

    public NotificacionService(NotificacionRepository notificacionRepository,
            PreferenciaNotificacionRepository preferenciaRepository,
            UsuarioRepository usuarioRepository,
            ParametroPlanificacionRepository parametroRepository,
            StockRepository stockRepository) {
        this.notificacionRepository = notificacionRepository;
        this.preferenciaRepository = preferenciaRepository;
        this.usuarioRepository = usuarioRepository;
        this.parametroRepository = parametroRepository;
        this.stockRepository = stockRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificacionDtos.NotificacionResponse> listar(Long usuarioId, TipoNotificacion tipo,
            SeveridadNotificacion severidad, Instant desde, Instant hasta, boolean soloNoLeidas) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new BadRequestException("La fecha desde no puede ser posterior a la fecha hasta.");
        }
        return notificacionRepository.filtrar(usuarioId, tipo, severidad, desde, hasta, soloNoLeidas)
                .stream().map(NotificacionDtos.NotificacionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<NotificacionDtos.NotificacionResponse> listar(String email, TipoNotificacion tipo,
            SeveridadNotificacion severidad, Instant desde, Instant hasta, boolean soloNoLeidas) {
        return listar(usuario(email).getId(), tipo, severidad, desde, hasta, soloNoLeidas);
    }

    @Transactional(readOnly = true)
    public NotificacionDtos.ResumenResponse resumen(Long usuarioId) {
        return new NotificacionDtos.ResumenResponse(
                notificacionRepository.countByUsuarioIdAndLeidaFalse(usuarioId));
    }

    @Transactional(readOnly = true)
    public NotificacionDtos.ResumenResponse resumen(String email) {
        return resumen(usuario(email).getId());
    }

    public NotificacionDtos.NotificacionResponse marcarLeida(Long usuarioId, Long id) {
        Notificacion notificacion = notificacionRepository.findOwned(id, usuarioId)
                .orElseThrow(() -> new NotFoundException("Notificación no encontrada."));
        notificacion.marcarLeida();
        return NotificacionDtos.NotificacionResponse.from(notificacionRepository.save(notificacion));
    }

    public NotificacionDtos.NotificacionResponse marcarLeida(String email, Long id) {
        return marcarLeida(usuario(email).getId(), id);
    }

    public NotificacionDtos.ResumenResponse marcarTodasLeidas(Long usuarioId) {
        notificacionRepository.marcarTodasLeidas(usuarioId, Instant.now());
        return new NotificacionDtos.ResumenResponse(0);
    }

    public NotificacionDtos.ResumenResponse marcarTodasLeidas(String email) {
        return marcarTodasLeidas(usuario(email).getId());
    }

    public List<NotificacionDtos.PreferenciaResponse> obtenerPreferencias(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado con ID: " + usuarioId));
        asegurarPreferencias(usuario);
        return preferenciaRepository.findByUsuarioIdOrderByTipo(usuarioId).stream()
                .map(NotificacionDtos.PreferenciaResponse::from).toList();
    }

    public List<NotificacionDtos.PreferenciaResponse> obtenerPreferencias(String email) {
        return obtenerPreferencias(usuario(email).getId());
    }

    public List<NotificacionDtos.PreferenciaResponse> actualizarPreferencias(Long usuarioId,
            NotificacionDtos.ActualizarPreferenciasRequest request) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado con ID: " + usuarioId));
        asegurarPreferencias(usuario);
        for (NotificacionDtos.PreferenciaItemRequest item : request.preferencias()) {
            PreferenciaNotificacion preferencia = preferenciaRepository
                    .findByUsuarioIdAndTipo(usuarioId, item.tipo())
                    .orElseGet(() -> new PreferenciaNotificacion(usuario, item.tipo()));
            preferencia.setHabilitada(item.habilitada());
            preferenciaRepository.save(preferencia);
        }
        return preferenciaRepository.findByUsuarioIdOrderByTipo(usuarioId).stream()
                .map(NotificacionDtos.PreferenciaResponse::from).toList();
    }

    public List<NotificacionDtos.PreferenciaResponse> actualizarPreferencias(String email,
            NotificacionDtos.ActualizarPreferenciasRequest request) {
        return actualizarPreferencias(usuario(email).getId(), request);
    }

    /** Se invoca después de confirmar un movimiento de inventario. */
    public void evaluarStockBajo(Long movimientoId, Articulo articulo) {
        var parametros = parametroRepository.findWithArticuloByArticuloId(articulo.getId()).orElse(null);
        if (parametros == null) return;

        BigDecimal disponible = stockRepository.obtenerDisponibleTotal(articulo.getId());
        BigDecimal umbral = parametros.getPuntoReorden().max(parametros.getStockSeguridad());
        if (disponible.compareTo(umbral) > 0) return;

        SeveridadNotificacion severidad = disponible.compareTo(parametros.getStockSeguridad()) <= 0
                ? SeveridadNotificacion.CRITICA : SeveridadNotificacion.ADVERTENCIA;
        String referencia = "MOVIMIENTO_INVENTARIO:" + movimientoId;
        String detalle = "El artículo %s tiene %s unidades disponibles y su umbral de planificación es %s."
                .formatted(articulo.getCodigo(), disponible.stripTrailingZeros().toPlainString(),
                        umbral.stripTrailingZeros().toPlainString());
        crearParaDestinatarios(TipoNotificacion.STOCK_BAJO, severidad,
                "Stock bajo: " + articulo.getCodigo(), detalle, articulo,
                "INVENTARIO", referencia, "/articulos?articuloId=" + articulo.getId());
    }

    /** Punto de integración con el cálculo MRP; admite reintentos sin duplicar el mismo mensaje. */
    public void registrarExcepcionMrp(String corridaId, String excepcionId,
            SeveridadNotificacion severidad, String titulo, String detalle,
            Articulo articulo, String rutaDestino) {
        String referencia = "MRP:" + corridaId + ":" + excepcionId;
        crearParaDestinatarios(TipoNotificacion.EXCEPCION_MRP, severidad, titulo, detalle,
                articulo, "MRP", referencia, rutaDestino);
    }

    private void crearParaDestinatarios(TipoNotificacion tipo, SeveridadNotificacion severidad,
            String titulo, String detalle, Articulo articulo, String origen,
            String referencia, String rutaDestino) {
        usuarioRepository.findAllWithRolesByIdEmpresa(TenantContext.requireTenantId()).stream()
                .filter(Usuario::isActivo)
                .filter(u -> u.getRoles().stream().anyMatch(r ->
                        "ADMINISTRADOR".equals(r.getNombre()) || "PLANIFICADOR".equals(r.getNombre())))
                .filter(u -> estaHabilitada(u, tipo))
                .forEach(u -> {
                    String clave = tipo + ":" + referencia;
                    if (!notificacionRepository.existsByUsuarioIdAndClaveDeduplicacion(u.getId(), clave)) {
                        notificacionRepository.save(new Notificacion(u, tipo, severidad, titulo,
                                detalle, articulo, origen, referencia, clave, rutaDestino));
                    }
                });
    }

    private boolean estaHabilitada(Usuario usuario, TipoNotificacion tipo) {
        return preferenciaRepository.findByUsuarioIdAndTipo(usuario.getId(), tipo)
                .map(PreferenciaNotificacion::isHabilitada).orElse(true);
    }

    private void asegurarPreferencias(Usuario usuario) {
        Arrays.stream(TipoNotificacion.values()).forEach(tipo -> {
            if (preferenciaRepository.findByUsuarioIdAndTipo(usuario.getId(), tipo).isEmpty()) {
                preferenciaRepository.save(new PreferenciaNotificacion(usuario, tipo));
            }
        });
    }

    private Usuario usuario(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado."));
    }
}
