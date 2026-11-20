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
import bo.edu.uagrm.nexomrp.notification.push.EnviadorPush.MensajePush;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Service
@Transactional
public class NotificacionService {
    /** Cada aviso llega a quien puede abrir lo que avisa (el almacenero no ve el MRP, pero sí el stock). */
    private static final String PERMISO_MRP = "MRP_CONSULTAR";
    private static final String PERMISO_INVENTARIO = "INVENTARIO_CONSULTAR";
    /** Cada salida bajo el umbral deja un aviso en la lista; el teléfono suena una vez cada 12 horas por artículo. */
    private static final java.time.Duration SILENCIO_POR_ARTICULO = java.time.Duration.ofHours(12);
    private final NotificacionRepository notificacionRepository;
    private final PreferenciaNotificacionRepository preferenciaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ParametroPlanificacionRepository parametroRepository;
    private final StockRepository stockRepository;
    private final PushService pushService;

    public NotificacionService(NotificacionRepository notificacionRepository,
            PreferenciaNotificacionRepository preferenciaRepository,
            UsuarioRepository usuarioRepository,
            ParametroPlanificacionRepository parametroRepository,
            StockRepository stockRepository,
            PushService pushService) {
        this.notificacionRepository = notificacionRepository;
        this.preferenciaRepository = preferenciaRepository;
        this.usuarioRepository = usuarioRepository;
        this.parametroRepository = parametroRepository;
        this.stockRepository = stockRepository;
        this.pushService = pushService;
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
        // Cifras como se leen en Bolivia (0,2 y no 0.2), con la unidad del artículo.
        String unidad = articulo.getUnidadMedida() != null ? " " + articulo.getUnidadMedida().getSimbolo() : " unidades";
        String detalle = "El artículo %s tiene %s%s disponibles y su umbral de planificación es %s%s."
                .formatted(articulo.getCodigo(), bo.edu.uagrm.nexomrp.common.Formato.numero(disponible), unidad,
                        bo.edu.uagrm.nexomrp.common.Formato.numero(umbral), unidad);
        // Llega a quien ve el inventario: el almacén, compras, producción, planificación.
        crearParaDestinatarios(TipoNotificacion.STOCK_BAJO, severidad,
                "Stock bajo: " + articulo.getCodigo(), detalle, articulo,
                "INVENTARIO", referencia, "/articulos?articuloId=" + articulo.getId(), PERMISO_INVENTARIO, true);
    }

    /** Punto de integración con el cálculo MRP; admite reintentos sin duplicar el mismo mensaje. */
    public void registrarExcepcionMrp(String corridaId, String excepcionId,
            SeveridadNotificacion severidad, String titulo, String detalle,
            Articulo articulo, String rutaDestino) {
        String referencia = "MRP:" + corridaId + ":" + excepcionId;
        // Una corrida deja decenas de excepciones: van a la lista, y al teléfono llega un solo resumen.
        crearParaDestinatarios(TipoNotificacion.EXCEPCION_MRP, severidad, titulo, detalle,
                articulo, "MRP", referencia, rutaDestino, PERMISO_MRP, false);
    }

    /**
     * HU-46: un aviso por corrida oficial con excepciones, en la lista y en el teléfono. Las excepciones una por
     * una siguen en la lista ({@link #registrarExcepcionMrp}); al teléfono no se mandan para no ahogar los quiebres.
     */
    public void notificarCorridaMrp(Long corridaId, String codigoCorrida, int excepciones, int vencidas) {
        if (excepciones <= 0) {
            return;
        }
        String titulo = "Corrida " + codigoCorrida + ": " + excepciones
                + (excepciones == 1 ? " excepción" : " excepciones");
        String detalle = vencidas > 0
                ? vencidas + (vencidas == 1 ? " orden debía liberarse" : " órdenes debían liberarse")
                        + " antes de hoy. Revisa los mensajes de excepción de la corrida."
                : "Revisa los mensajes de excepción de la corrida antes de liberar las órdenes.";
        crearParaDestinatarios(TipoNotificacion.EXCEPCION_MRP,
                vencidas > 0 ? SeveridadNotificacion.CRITICA : SeveridadNotificacion.ADVERTENCIA,
                titulo, detalle, null, "MRP", "MRP:" + corridaId + ":RESUMEN", "/mrp/ejecucion", PERMISO_MRP, true);
    }

    /**
     * Aviso para quienes, además de ver notificaciones, tienen {@code permisoRequerido} (por ejemplo, aprobar
     * compras). Lo usan otros dominios; {@code referencia} evita duplicarlo si el evento se repite.
     */
    public void notificar(TipoNotificacion tipo, SeveridadNotificacion severidad, String titulo, String detalle,
            String origen, String referencia, String rutaDestino, String permisoRequerido, boolean push) {
        crearParaDestinatarios(tipo, severidad, titulo, detalle, null, origen, referencia, rutaDestino,
                permisoRequerido, push);
    }

    /**
     * Destinatarios por permiso, no por nombre de rol: las empresas crean roles propios (AGENTS.md). Antes solo
     * recibían avisos los roles llamados ADMINISTRADOR o PLANIFICADOR, aunque otro rol tuviera el permiso.
     */
    private void crearParaDestinatarios(TipoNotificacion tipo, SeveridadNotificacion severidad,
            String titulo, String detalle, Articulo articulo, String origen,
            String referencia, String rutaDestino, String permisoRequerido, boolean push) {
        List<Long> nuevos = new java.util.ArrayList<>();
        usuarioRepository.findAllWithRolesByIdEmpresa(TenantContext.requireTenantId()).stream()
                .filter(Usuario::isActivo)
                .filter(u -> tienePermiso(u, "NOTIFICACIONES", "CONSULTAR"))
                .filter(u -> permisoRequerido == null || tienePermiso(u, permisoRequerido))
                .filter(u -> estaHabilitada(u, tipo))
                .forEach(u -> {
                    String clave = tipo + ":" + referencia;
                    if (!notificacionRepository.existsByUsuarioIdAndClaveDeduplicacion(u.getId(), clave)) {
                        boolean repetido = articulo != null && notificacionRepository.avisadoDesde(u.getId(), tipo,
                                articulo.getId(), Instant.now().minus(SILENCIO_POR_ARTICULO));
                        notificacionRepository.save(new Notificacion(u, tipo, severidad, titulo,
                                detalle, articulo, origen, referencia, clave, rutaDestino));
                        if (!repetido) {
                            nuevos.add(u.getId());
                        }
                    }
                });
        if (push && !nuevos.isEmpty()) {
            pushService.enviarA(nuevos, new MensajePush(titulo, detalle, rutaDestino == null ? "/notificaciones"
                    : rutaDestino, severidad == SeveridadNotificacion.CRITICA));
        }
    }

    /** {@code permiso} como en el token: {@code MODULO_ACCION}. El Admin de la empresa tiene todos. */
    private static boolean tienePermiso(Usuario usuario, String permiso) {
        int corte = permiso.lastIndexOf('_');
        return tienePermiso(usuario, permiso.substring(0, corte), permiso.substring(corte + 1));
    }

    private static boolean tienePermiso(Usuario usuario, String modulo, String accion) {
        return usuario.getRoles().stream().anyMatch(rol -> "ADMINISTRADOR".equalsIgnoreCase(rol.getNombre())
                || rol.getPermisos().stream().anyMatch(p -> modulo.equalsIgnoreCase(p.getModulo())
                        && accion.equalsIgnoreCase(p.getAccion())));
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
