package bo.edu.uagrm.nexomrp.saas.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import bo.edu.uagrm.nexomrp.auth.AuthDtos;
import bo.edu.uagrm.nexomrp.auth.AuthDtos.CurrentUserResponse;
import bo.edu.uagrm.nexomrp.auth.JwtTokenService;
import bo.edu.uagrm.nexomrp.auth.JwtTokenService.IssuedToken;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.notification.AvisosPlataforma;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.ConsumoRecursoDto;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.CambiarEstadoTenantRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.CrearPaymentIntentRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.InfoPagoQrResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.MiSuscripcionResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.PaymentIntentResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.PlanSuscripcionResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.RegistroEmpresaRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.SolicitudUpgradeResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.StripeConfigResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.UpgradePlanRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.TenantResumenDto;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.ModificarSuscripcionRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.MovimientoSuscripcion;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.SuscripcionDetalle;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.TenantDetalleResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.UsoRecurso;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.CrearEmpresaRequest;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.EditarEmpresaRequest;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.MovimientoPago;
import bo.edu.uagrm.nexomrp.saas.model.ConfiguracionUiEmpresa;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PagoAuditoria;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.model.SolicitudUpgrade;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.ConfiguracionUiEmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PagoAuditoriaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SolicitudUpgradeRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolBaseService;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

import bo.edu.uagrm.nexomrp.saas.model.CuestionarioOnboarding;
import bo.edu.uagrm.nexomrp.saas.repository.CuestionarioOnboardingRepository;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.CuestionarioOnboardingResponse;

@Service
@Transactional
public class SaasService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SaasService.class);

    private final EmpresaRepository empresaRepository;
    private final PlanSuscripcionRepository planSuscripcionRepository;
    private final SuscripcionEmpresaRepository suscripcionEmpresaRepository;
    private final SolicitudUpgradeRepository solicitudUpgradeRepository;
    private final PagoAuditoriaRepository pagoAuditoriaRepository;
    private final ConfiguracionUiEmpresaRepository configuracionUiEmpresaRepository;
    private final CuestionarioOnboardingRepository cuestionarioOnboardingRepository;
    private final UsuarioRepository usuarioRepository;
    private final RolBaseService rolBaseService;
    private final PasswordEncoder passwordEncoder;
    private final PagoGateway pagoGateway;
    private final StripePaymentService stripePaymentService;
    private final SaasEmpresaSeeder saasEmpresaSeeder;
    private final JwtTokenService jwtTokenService;
    private final ArticuloRepository articuloRepository;
    private final AlmacenRepository almacenRepository;
    private final TransactionTemplate transactionTemplate;
    private final AjustesPlataformaService ajustes;
    /** HU-46: el teléfono del Super Admin avisa de las empresas nuevas y de los pagos por verificar. */
    private final AvisosPlataforma avisosPlataforma;

    @Value("${stripe.currency:USD}")
    private String monedaCobro;

    public SaasService(
            EmpresaRepository empresaRepository,
            PlanSuscripcionRepository planSuscripcionRepository,
            SuscripcionEmpresaRepository suscripcionEmpresaRepository,
            SolicitudUpgradeRepository solicitudUpgradeRepository,
            PagoAuditoriaRepository pagoAuditoriaRepository,
            ConfiguracionUiEmpresaRepository configuracionUiEmpresaRepository,
            CuestionarioOnboardingRepository cuestionarioOnboardingRepository,
            UsuarioRepository usuarioRepository,
            RolBaseService rolBaseService,
            PasswordEncoder passwordEncoder,
            PagoGateway pagoGateway,
            StripePaymentService stripePaymentService,
            SaasEmpresaSeeder saasEmpresaSeeder,
            JwtTokenService jwtTokenService,
            ArticuloRepository articuloRepository,
            AlmacenRepository almacenRepository,
            PlatformTransactionManager transactionManager,
            AjustesPlataformaService ajustes,
            AvisosPlataforma avisosPlataforma) {
        this.ajustes = ajustes;
        this.avisosPlataforma = avisosPlataforma;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.empresaRepository = empresaRepository;
        this.planSuscripcionRepository = planSuscripcionRepository;
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
        this.solicitudUpgradeRepository = solicitudUpgradeRepository;
        this.pagoAuditoriaRepository = pagoAuditoriaRepository;
        this.configuracionUiEmpresaRepository = configuracionUiEmpresaRepository;
        this.cuestionarioOnboardingRepository = cuestionarioOnboardingRepository;
        this.usuarioRepository = usuarioRepository;
        this.rolBaseService = rolBaseService;
        this.passwordEncoder = passwordEncoder;
        this.pagoGateway = pagoGateway;
        this.stripePaymentService = stripePaymentService;
        this.saasEmpresaSeeder = saasEmpresaSeeder;
        this.jwtTokenService = jwtTokenService;
        this.articuloRepository = articuloRepository;
        this.almacenRepository = almacenRepository;
    }

    /** Días que trabaja la empresa por semana (5, 6 o 7), los que eligió al registrarse. */
    @Transactional(readOnly = true)
    public Optional<Integer> diasLaborablesPorSemana(Long idEmpresa) {
        return cuestionarioOnboardingRepository.findByIdEmpresa(idEmpresa)
                .map(bo.edu.uagrm.nexomrp.saas.model.CuestionarioOnboarding::getDiasLaborales);
    }

    @Transactional(readOnly = true)
    public List<PlanSuscripcionResponse> obtenerPlanesDisponibles() {
        return planSuscripcionRepository.findByActivoTrueOrderByPrecioMensualAsc()
                .stream()
                .map(this::mapearPlanResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TenantResumenDto> listarTenantsSuperAdmin() {
        return empresaRepository.findAllByActivoTrueOrderByIdAsc()
                .stream()
                .map(this::mapearTenantResumen)
                .toList();
    }

    /**
     * Ficha de una empresa para el Super Admin: datos de la cuenta, suscripción, consumo frente a los
     * límites del plan, módulos, solicitudes de cambio de plan e historial de la suscripción.
     */
    @Transactional(readOnly = true)
    public TenantDetalleResponse obtenerDetalleTenant(Long empresaId) {
        Empresa empresa = empresaRepository.findById(empresaId)
                .filter(Empresa::isActivo)
                .orElseThrow(() -> new NotFoundException("Empresa no encontrada."));
        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresaId)
                .orElse(null);
        PlanSuscripcion plan = suscripcion == null ? null : suscripcion.getPlan();

        List<UsoRecurso> uso = List.of(
                new UsoRecurso("USUARIOS", usuarioRepository.countByEmpresaId(empresaId),
                        plan == null ? null : plan.getMaxUsuarios()),
                new UsoRecurso("ALMACENES", almacenRepository.countGlobalByEmpresaId(empresaId),
                        plan == null ? null : plan.getMaxAlmacenes()),
                new UsoRecurso("ARTICULOS", articuloRepository.countGlobalByEmpresaId(empresaId),
                        plan == null ? null : plan.getMaxArticulos()));
        SuscripcionDetalle detalle = suscripcion == null ? null : new SuscripcionDetalle(
                suscripcion.getId(),
                plan == null ? null : plan.getId(),
                plan == null ? null : plan.getNombre(),
                suscripcion.getPeriodicidad(),
                suscripcion.getEstado(),
                suscripcion.getEstadoPago(),
                suscripcion.getFechaInicio(),
                suscripcion.getFechaFin(),
                suscripcion.getMetodoPago(),
                suscripcion.getMontoPagado(),
                suscripcion.getReferenciaPago());
        List<MovimientoSuscripcion> historial = pagoAuditoriaRepository.findByIdEmpresaOrderByIdDesc(empresaId)
                .stream()
                .limit(50)
                .map(p -> new MovimientoSuscripcion(p.getId(), p.getFechaUtc(), p.getAccion(),
                        p.getEstadoAnterior(), p.getEstadoNuevo(), p.getEstadoPagoNuevo(), motivoLegible(p.getMotivo()),
                        p.getIpOrigen()))
                .toList();
        List<SolicitudUpgradeResponse> solicitudes = solicitudUpgradeRepository.findByIdEmpresaOrderByIdDesc(empresaId)
                .stream()
                .limit(20)
                .map(SolicitudUpgradeResponse::from)
                .toList();
        List<String> modulos = plan == null || plan.getModulos() == null
                ? List.of()
                : plan.getModulos().stream().sorted().toList();
        return new TenantDetalleResponse(mapearTenantResumen(empresa), empresa.getCodigoEmpresa(),
                empresa.getTipoRubro(), detalle, uso, modulos, historial, solicitudes);
    }

    /**
     * El Super Admin cambia el plan, la periodicidad o la vigencia sin pasar por un pago (cortesías,
     * correcciones, bajas de plan). Si la vigencia nueva no venció, una suscripción vencida vuelve a
     * quedar activa; las suspendidas o canceladas se reactivan con su propia acción.
     */
    public TenantDetalleResponse modificarSuscripcion(Long empresaId, ModificarSuscripcionRequest request,
            String ipOrigen) {
        Empresa empresa = empresaRepository.findById(empresaId)
                .filter(Empresa::isActivo)
                .orElseThrow(() -> new NotFoundException("Empresa no encontrada."));
        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresaId)
                .orElseThrow(() -> new NotFoundException("No se encontró una suscripción para la empresa."));
        PlanSuscripcion plan = planSuscripcionRepository.findById(request.planId())
                .orElseThrow(() -> new NotFoundException("El plan elegido no existe."));
        LocalDate hoy = LocalDate.now();
        if (request.fechaFin() != null && request.fechaFin().isBefore(hoy)) {
            throw new BadRequestException("La vigencia debe terminar hoy o después.");
        }

        String planAnterior = suscripcion.getPlan() == null ? "sin plan" : suscripcion.getPlan().getNombreLegible();
        String estadoAnterior = suscripcion.getEstado();
        String estadoPagoAnterior = suscripcion.getEstadoPago();
        suscripcion.setPlan(plan);
        suscripcion.setPeriodicidad(request.periodicidad());
        if (plan.esGratis()) {
            suscripcion.setFechaFin(null);
        } else if (request.fechaFin() != null) {
            suscripcion.setFechaFin(request.fechaFin());
        } else if (suscripcion.getFechaFin() == null) {
            suscripcion.setFechaFin(calcularFechaFin(hoy, request.periodicidad()));
        }
        boolean vigente = suscripcion.getFechaFin() == null || !suscripcion.getFechaFin().isBefore(hoy);
        if ("VENCIDA".equalsIgnoreCase(estadoAnterior) && vigente) {
            suscripcion.setEstado("ACTIVA");
        }
        suscripcionEmpresaRepository.save(suscripcion);

        String motivo = "Ajuste de la plataforma: " + planAnterior + " → " + plan.getNombreLegible() + " ("
                + request.periodicidad().toLowerCase(Locale.ROOT) + ", "
                + (suscripcion.getFechaFin() == null ? "no vence"
                        : "vence " + suscripcion.getFechaFin().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                + "). "
                + request.motivo().trim();
        registrarAuditoriaPago(empresa.getId(), suscripcion.getId(), null, "AJUSTE_SUPER_ADMIN",
                estadoAnterior, suscripcion.getEstado(), estadoPagoAnterior, suscripcion.getEstadoPago(),
                motivo.length() > 500 ? motivo.substring(0, 500) : motivo, ipOrigen);
        LOGGER.info("Suscripción de la empresa {} ajustada por la plataforma: {} -> {}",
                empresaId, planAnterior, plan.getNombre());
        return obtenerDetalleTenant(empresaId);
    }

    public void cambiarEstadoTenant(Long empresaId, CambiarEstadoTenantRequest request) {
        Empresa empresa = empresaRepository.findById(empresaId)
                .filter(Empresa::isActivo)
                .orElseThrow(() -> new NotFoundException("Empresa no encontrada."));
        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresaId)
                .orElseThrow(() -> new NotFoundException("No se encontró una suscripción para la empresa."));

        String estadoAnterior = suscripcion.getEstado();
        String nuevoEstado = request.nuevoEstado().trim().toUpperCase(Locale.ROOT);

        if ("ACTIVA".equals(nuevoEstado) && "PENDIENTE_VERIFICACION".equalsIgnoreCase(estadoAnterior)) {
            throw new ConflictException(
                    "El pago pendiente debe aprobarse desde la acción de aprobación de comprobante.");
        }

        if ("ACTIVA".equals(nuevoEstado)) {
            LocalDate hoy = LocalDate.now();
            boolean esGratis = suscripcion.getPlan() != null && suscripcion.getPlan().esGratis();
            boolean sinVigencia = suscripcion.getFechaFin() != null
                    && suscripcion.getFechaFin().isBefore(hoy);
            if (!esGratis && ("VENCIDA".equalsIgnoreCase(estadoAnterior) || sinVigencia)) {
                suscripcion.setFechaInicio(hoy);
                suscripcion.setFechaFin(calcularFechaFin(hoy, suscripcion.getPeriodicidad()));
            }
            suscripcion.setEstadoPago("PAGADO");
        } else if ("SUSPENDIDA".equals(nuevoEstado)
                || "CANCELADA".equals(nuevoEstado)
                || "VENCIDA".equals(nuevoEstado)) {
            suscripcion.setEstadoPago(null);
        }

        suscripcion.setEstado(nuevoEstado);
        suscripcionEmpresaRepository.save(suscripcion);

        LOGGER.info("Estado SaaS actualizado para empresa {}: {}. Motivo: {}",
                empresa.getId(), nuevoEstado, request.motivo().trim());
    }

    public void aprobarPago(Long empresaId, String ipOrigen) {
        Empresa empresa = empresaRepository.findById(empresaId)
                .filter(Empresa::isActivo)
                .orElseThrow(() -> new NotFoundException("Empresa no encontrada."));
        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresaId)
                .orElseThrow(() -> new NotFoundException("No se encontró una suscripción para la empresa."));

        if ("PENDIENTE_VERIFICACION".equalsIgnoreCase(suscripcion.getEstado())) {
            aprobarPagoInicial(empresa, suscripcion, ipOrigen);
            return;
        }

        Optional<SolicitudUpgrade> solicitud = solicitudUpgradeRepository
                .findFirstByIdEmpresaAndEstadoOrderByIdDesc(empresaId, "PENDIENTE_VERIFICACION");
        if (solicitud.isEmpty()) {
            throw new ConflictException(
                    "La suscripción no está pendiente de verificación ni tiene una solicitud de upgrade pendiente.");
        }
        aprobarUpgrade(empresa, suscripcion, solicitud.get(), ipOrigen);
    }

    private void aprobarPagoInicial(Empresa empresa, SuscripcionEmpresa suscripcion, String ipOrigen) {
        String estadoAnterior = suscripcion.getEstado();
        String estadoPagoAnterior = suscripcion.getEstadoPago();
        LocalDate hoy = LocalDate.now();
        suscripcion.setEstado("ACTIVA");
        suscripcion.setEstadoPago("PAGADO");
        suscripcion.setFechaInicio(hoy);
        suscripcion.setFechaFin(calcularFechaFin(hoy, suscripcion.getPeriodicidad()));
        suscripcionEmpresaRepository.save(suscripcion);

        registrarAuditoriaPago(
                empresa.getId(),
                suscripcion.getId(),
                null,
                "APROBAR_PAGO",
                estadoAnterior,
                "ACTIVA",
                estadoPagoAnterior,
                "PAGADO",
                "Pago aprobado por el Super Admin",
                ipOrigen);

        LOGGER.info("Pago SaaS aprobado para empresa {} por usuario {}.", empresa.getId(), usuarioActualId());
    }

    private void aprobarUpgrade(
            Empresa empresa,
            SuscripcionEmpresa suscripcion,
            SolicitudUpgrade solicitud,
            String ipOrigen) {
        String estadoAnterior = suscripcion.getEstado();
        String estadoPagoAnterior = suscripcion.getEstadoPago();
        String planNombre = solicitud.getPlanSolicitado().getNombreLegible();
        LocalDate hoy = LocalDate.now();

        suscripcion.setPlan(solicitud.getPlanSolicitado());
        suscripcion.setPeriodicidad(solicitud.getPeriodicidad());
        suscripcion.setFechaInicio(hoy);
        suscripcion.setFechaFin(calcularFechaFin(hoy, solicitud.getPeriodicidad()));
        suscripcion.setMontoPagado(solicitud.getMonto());
        suscripcion.setMetodoPago(solicitud.getMetodoPago());
        suscripcion.setPaymentIntentId(null);
        suscripcion.setReferenciaPago(solicitud.getReferenciaPago());
        suscripcion.setEstadoPago("PAGADO");
        suscripcion.setEstado("ACTIVA");
        suscripcionEmpresaRepository.save(suscripcion);

        solicitud.setEstado("APROBADA");
        solicitud.setFechaResolucion(java.time.OffsetDateTime.now(ZoneOffset.UTC));
        solicitud.setMotivoRechazo(null);
        solicitudUpgradeRepository.save(solicitud);

        registrarAuditoriaPago(
                empresa.getId(),
                suscripcion.getId(),
                solicitud.getId(),
                "APROBAR_UPGRADE",
                estadoAnterior,
                "ACTIVA",
                estadoPagoAnterior,
                "PAGADO",
                "Cambio al plan " + planNombre + " aprobado por el Super Admin",
                ipOrigen);

        LOGGER.info("Solicitud de upgrade SaaS aprobada para empresa {} por usuario {}.",
                empresa.getId(), usuarioActualId());
    }

    public void rechazarPago(Long empresaId, String motivo, String ipOrigen) {
        if (motivo == null || motivo.isBlank()) {
            throw new BadRequestException("El motivo del rechazo es obligatorio.");
        }
        Empresa empresa = empresaRepository.findById(empresaId)
                .filter(Empresa::isActivo)
                .orElseThrow(() -> new NotFoundException("Empresa no encontrada."));
        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresaId)
                .orElseThrow(() -> new NotFoundException("No se encontró una suscripción para la empresa."));

        if ("PENDIENTE_VERIFICACION".equalsIgnoreCase(suscripcion.getEstado())) {
            rechazarPagoInicial(empresa, suscripcion, motivo, ipOrigen);
            return;
        }

        Optional<SolicitudUpgrade> solicitud = solicitudUpgradeRepository
                .findFirstByIdEmpresaAndEstadoOrderByIdDesc(empresaId, "PENDIENTE_VERIFICACION");
        if (solicitud.isEmpty()) {
            throw new ConflictException(
                    "La suscripción no está pendiente de verificación ni tiene una solicitud de upgrade pendiente.");
        }
        rechazarUpgrade(empresa, suscripcion, solicitud.get(), motivo, ipOrigen);
    }

    private void rechazarPagoInicial(
            Empresa empresa,
            SuscripcionEmpresa suscripcion,
            String motivo,
            String ipOrigen) {
        String estadoAnterior = suscripcion.getEstado();
        String estadoPagoAnterior = suscripcion.getEstadoPago();
        String motivoLimpio = motivo.trim();
        suscripcion.setEstado("CANCELADA");
        suscripcion.setEstadoPago("RECHAZADO");
        suscripcionEmpresaRepository.save(suscripcion);

        registrarAuditoriaPago(
                empresa.getId(),
                suscripcion.getId(),
                null,
                "RECHAZAR_PAGO",
                estadoAnterior,
                "CANCELADA",
                estadoPagoAnterior,
                "RECHAZADO",
                motivoLimpio,
                ipOrigen);

        LOGGER.info("Pago SaaS rechazado para empresa {} por usuario {}. Motivo: {}",
                empresa.getId(), usuarioActualId(), motivoLimpio);
    }

    private void rechazarUpgrade(
            Empresa empresa,
            SuscripcionEmpresa suscripcion,
            SolicitudUpgrade solicitud,
            String motivo,
            String ipOrigen) {
        String estadoAnterior = suscripcion.getEstado();
        String estadoPagoAnterior = suscripcion.getEstadoPago();
        String motivoLimpio = motivo.trim();

        solicitud.setEstado("RECHAZADA");
        solicitud.setFechaResolucion(java.time.OffsetDateTime.now(ZoneOffset.UTC));
        solicitud.setMotivoRechazo(motivoLimpio);
        solicitudUpgradeRepository.save(solicitud);

        registrarAuditoriaPago(
                empresa.getId(),
                suscripcion.getId(),
                solicitud.getId(),
                "RECHAZAR_UPGRADE",
                estadoAnterior,
                estadoAnterior,
                estadoPagoAnterior,
                estadoPagoAnterior,
                motivoLimpio,
                ipOrigen);

        LOGGER.info("Solicitud de upgrade SaaS rechazada para empresa {} por usuario {}. Motivo: {}",
                empresa.getId(), usuarioActualId(), motivoLimpio);
    }

    private LocalDate calcularFechaFin(LocalDate fechaInicio, String periodicidad) {
        return "ANUAL".equalsIgnoreCase(periodicidad)
                ? fechaInicio.plusYears(1)
                : fechaInicio.plusMonths(1);
    }

    private void registrarAuditoriaPago(
            Long empresaId,
            Long suscripcionId,
            Long solicitudUpgradeId,
            String accion,
            String estadoAnterior,
            String estadoNuevo,
            String estadoPagoAnterior,
            String estadoPagoNuevo,
            String motivo,
            String ipOrigen) {
        String ip = ipOrigen == null || ipOrigen.isBlank() ? "desconocida" : ipOrigen.trim();
        if (ip.length() > 45) {
            ip = ip.substring(0, 45);
        }
        pagoAuditoriaRepository.save(new PagoAuditoria(
                empresaId,
                suscripcionId,
                solicitudUpgradeId,
                usuarioActualId(),
                ip,
                accion,
                estadoAnterior,
                estadoNuevo,
                estadoPagoAnterior,
                estadoPagoNuevo,
                motivo));
    }

    private Long usuarioActualId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        String email = auth.getName();
        if (email == null || email.isBlank()) {
            return null;
        }
        return usuarioRepository.findByEmailIgnoreCase(email)
                .map(Usuario::getId)
                .orElse(null);
    }

    public StripeConfigResponse obtenerConfiguracionPago() {
        return stripePaymentService.obtenerConfiguracion();
    }

    @Transactional(readOnly = true)
    public PaymentIntentResponse crearPaymentIntent(CrearPaymentIntentRequest request) {
        PlanSuscripcion plan = planSuscripcionRepository.findById(request.planId())
                .orElseThrow(() -> new NotFoundException("Plan de suscripción no encontrado."));
        if (plan.esGratis()) {
            throw new BadRequestException("El plan gratuito no requiere un intento de pago.");
        }

        String periodicidad = normalizarPeriodicidad(request.periodicidad());
        BigDecimal monto = obtenerPrecio(plan, periodicidad);
        if (monto.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("El plan seleccionado no tiene un importe cobrable.");
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Long empresaId = resolverEmpresaId(authentication);
        if (empresaId == null && !estaAutenticado(authentication)) {
            empresaId = request.empresaId();
            if (empresaId != null && !empresaRepository.existsById(empresaId)) {
                throw new BadRequestException("La empresa indicada para el pago no existe.");
            }
        }

        String owner;
        if (empresaId != null) {
            owner = ownerEmpresa(empresaId);
        } else if (estaAutenticado(authentication)) {
            throw new BadRequestException("Se requiere una empresa para iniciar el pago.");
        } else {
            if (request.email() == null || request.email().isBlank()) {
                throw new BadRequestException("El correo es obligatorio para iniciar el pago.");
            }
            owner = ownerEmail(request.email());
        }
        return stripePaymentService.crearIntento(plan, periodicidad, owner, monto);
    }

    @Transactional(readOnly = true)
    public InfoPagoQrResponse obtenerInfoPagoQr(Long planId, String periodo, String nit) {
        PlanSuscripcion plan = planSuscripcionRepository.findById(planId)
                .orElseThrow(() -> new NotFoundException("Plan de suscripción no encontrado."));
        if (plan.esGratis()) {
            throw new BadRequestException("El plan gratuito no requiere pago.");
        }
        String periodicidad = normalizarPeriodicidad(periodo);
        BigDecimal monto = obtenerPrecio(plan, periodicidad);
        String moneda = monedaCobro.trim().toUpperCase(Locale.ROOT);
        String nitGlosa = nit == null || nit.isBlank() ? "NIT" : nit.trim().replaceAll("[^A-Za-z0-9]", "");
        String glosa = "NEXO-" + nitGlosa + "-" + plan.getNombre().toUpperCase(Locale.ROOT);
        String payload = String.join("|",
                "NEXOMRP", ajustes.banco(), ajustes.cuenta(), ajustes.titular(),
                monto.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(), moneda, glosa);
        return new InfoPagoQrResponse(
                monto, moneda, ajustes.banco(), ajustes.cuenta(), ajustes.titular(), glosa, payload);
    }

    private Long resolverEmpresaId(Authentication authentication) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        if (!estaAutenticado(authentication)) {
            return null;
        }
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return empresaIdDesdeClaim(jwt.getClaim("empresaId"));
        }
        String email = authentication.getName();
        if (email == null || email.isBlank()) {
            return null;
        }
        return usuarioRepository.findByEmailIgnoreCase(email)
                .map(Usuario::getEmpresaId)
                .orElse(null);
    }

    private static Long empresaIdDesdeClaim(Object claim) {
        if (claim instanceof Number number) {
            return number.longValue();
        }
        if (claim instanceof String value && !value.isBlank()) {
            try {
                return Long.parseLong(value.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static boolean estaAutenticado(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private static String ownerEmpresa(Long empresaId) {
        return "empresa:" + empresaId;
    }

    private static String ownerEmail(String email) {
        return "email:" + email.trim().toLowerCase(Locale.ROOT);
    }

    private static final java.util.regex.Pattern COMPROBANTE = java.util.regex.Pattern
            .compile("^[A-Za-z0-9][A-Za-z0-9-]{5,59}$");

    private record PagoValidado(String metodo, String paymentIntentId, String referencia, String estadoPago) {
    }

    /**
     * Valida el pago según el método: Stripe (TARJETA) o comprobante bancario
     * (QR/TRANSFERENCIA).
     */
    private PagoValidado validarPago(
            String metodoSolicitado,
            String paymentIntentId,
            String comprobante,
            PlanSuscripcion plan,
            String periodicidad,
            String owner,
            BigDecimal monto) {
        String metodo = metodoSolicitado == null ? "" : metodoSolicitado.trim().toUpperCase(Locale.ROOT);
        switch (metodo) {
            case "TARJETA" -> {
                if (paymentIntentId == null || paymentIntentId.isBlank()) {
                    throw new BadRequestException("El pago con tarjeta requiere el ID de la transacción de Stripe.");
                }
                String intentId = paymentIntentId.trim();
                if (suscripcionEmpresaRepository.existsByPaymentIntentId(intentId)) {
                    throw new ConflictException("Este pago ya fue aplicado a una suscripción.");
                }
                stripePaymentService.verificarIntento(intentId, plan.getId(), periodicidad, owner, monto);
                return new PagoValidado("TARJETA", intentId, null, "PAGADO");
            }
            case "QR", "TRANSFERENCIA" -> {
                String referencia = comprobante == null
                        ? ""
                        : comprobante.trim().toUpperCase(Locale.ROOT);
                if (!COMPROBANTE.matcher(referencia).matches()) {
                    throw new BadRequestException(
                            "El N.° de comprobante es obligatorio (mínimo 6 caracteres alfanuméricos).");
                }
                if (suscripcionEmpresaRepository.existsByReferenciaPago(referencia)
                        || solicitudUpgradeRepository.existsByReferenciaPago(referencia)) {
                    throw new ConflictException("Este comprobante ya fue utilizado en otra suscripción.");
                }
                PagoGateway.ResultadoPago resultado = pagoGateway.procesarPago(referencia, monto, metodo);
                if (!resultado.exitoso()) {
                    throw new BadRequestException("Pago rechazado: " + resultado.mensaje());
                }
                // El banco no avisa a NexoMRP. Con la aprobación automática se confía en el comprobante y el
                // Super Admin lo revisa después en Pagos; sin ella, queda esperando su aprobación.
                return new PagoValidado(metodo, null, referencia,
                        ajustes.aprobarComprobantes() ? "PAGADO" : "PENDIENTE_VERIFICACION");
            }
            default -> throw new BadRequestException("El método de pago debe ser TARJETA, QR o TRANSFERENCIA.");
        }
    }

    public MiSuscripcionResponse actualizarPlan(UpgradePlanRequest request) {
        Long empresaId = TenantContext.getTenantId();
        if (empresaId == null) {
            throw new BadRequestException("Se requiere un contexto de empresa para actualizar el plan.");
        }

        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findTopByEmpresaIdOrderByFechaFinDesc(empresaId)
                .orElseThrow(() -> new NotFoundException("No se encontró una suscripción para la empresa."));
        validarUpgradeSinPendientes(empresaId, suscripcion);
        PlanSuscripcion nuevoPlan = planSuscripcionRepository.findById(request.nuevoPlanId())
                .orElseThrow(() -> new NotFoundException("Plan de suscripción no encontrado."));

        if (!nuevoPlan.isActivo()
                || nuevoPlan.getPrecioMensual().compareTo(suscripcion.getPlan().getPrecioMensual()) <= 0) {
            throw new BadRequestException("Solo se permite cambiar a un plan superior al actual.");
        }

        String periodicidad = normalizarPeriodicidad(request.periodicidad());
        BigDecimal monto = obtenerPrecio(nuevoPlan, periodicidad);
        if (monto.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("El plan seleccionado no tiene un importe cobrable.");
        }

        String metodoSolicitado = request.metodoPago() == null || request.metodoPago().isBlank()
                ? "TARJETA"
                : request.metodoPago();
        PagoValidado pago = validarPago(
                metodoSolicitado,
                request.paymentIntentId(),
                request.comprobantePago(),
                nuevoPlan,
                periodicidad,
                ownerEmpresa(empresaId),
                monto);

        if ("PENDIENTE_VERIFICACION".equalsIgnoreCase(pago.estadoPago())) {
            solicitudUpgradeRepository.save(new SolicitudUpgrade(
                    empresaId,
                    nuevoPlan,
                    periodicidad,
                    monto,
                    pago.metodo(),
                    pago.referencia()));
            LOGGER.info("Solicitud de upgrade SaaS registrada para empresa {}: plan {} ({}).",
                    empresaId, nuevoPlan.getNombre(), periodicidad);
            avisosPlataforma.mejoraPorVerificar(
                    empresaRepository.findById(empresaId).map(Empresa::getRazonSocial).orElse("Empresa " + empresaId),
                    AvisosPlataforma.plan(nuevoPlan.getNombre()), monto, pago.metodo());
            return obtenerMiSuscripcion(empresaId);
        }

        LocalDate fechaInicio = LocalDate.now();
        suscripcion.setPlan(nuevoPlan);
        suscripcion.setFechaInicio(fechaInicio);
        suscripcion.setFechaFin("ANUAL".equals(periodicidad)
                ? fechaInicio.plusYears(1)
                : fechaInicio.plusMonths(1));
        suscripcion.setPeriodicidad(periodicidad);
        suscripcion.setMontoPagado(monto);
        suscripcion.setMetodoPago(pago.metodo());
        suscripcion.setPaymentIntentId(pago.paymentIntentId());
        suscripcion.setReferenciaPago(pago.referencia());
        suscripcion.setEstadoPago(pago.estadoPago());
        String estadoAnterior = suscripcion.getEstado();
        suscripcion.setEstado("ACTIVA");
        suscripcionEmpresaRepository.save(suscripcion);
        registrarCobro(empresaId, suscripcion.getId(), estadoAnterior, pago, nuevoPlan, periodicidad, monto);

        return obtenerMiSuscripcion(empresaId);
    }

    /** El cobro que no pasa por una aprobación (tarjeta o comprobante aprobado solo) queda en Pagos. */
    private void registrarCobro(Long empresaId, Long suscripcionId, String estadoAnterior, PagoValidado pago,
            PlanSuscripcion plan, String periodicidad, BigDecimal monto) {
        boolean tarjeta = "TARJETA".equals(pago.metodo());
        String detalle = "Plan " + plan.getNombreLegible() + " · " + periodicidad.toLowerCase(Locale.ROOT) + " · "
                + monedaCobro.toUpperCase(Locale.ROOT) + " " + monto.setScale(2, java.math.RoundingMode.HALF_UP)
                + (tarjeta ? " · cobrado con tarjeta"
                        : " · comprobante " + pago.referencia() + " aprobado automáticamente: confírmalo en el extracto");
        registrarAuditoriaPago(empresaId, suscripcionId, null, tarjeta ? "PAGO_TARJETA" : "PAGO_COMPROBANTE",
                estadoAnterior, "ACTIVA", null, "PAGADO", detalle, null);
    }

    /** La auditoría de pagos no se reescribe: los motivos viejos se leen con la fecha como hoy, 01/05/2027. */
    private static String motivoLegible(String motivo) {
        return motivo == null ? null : motivo.replaceAll("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b", "$3/$2/$1");
    }

    /** Cobros y decisiones de pago de todas las empresas, del más reciente al más antiguo. */
    @Transactional(readOnly = true)
    public List<MovimientoPago> movimientosDePago() {
        Map<Long, String> empresas = new java.util.HashMap<>();
        empresaRepository.findAll().forEach(e -> empresas.put(e.getId(), e.getRazonSocial()));
        return pagoAuditoriaRepository.findTop300ByOrderByIdDesc().stream()
                .map(p -> new MovimientoPago(p.getId(), p.getFechaUtc(), p.getIdEmpresa(),
                        empresas.getOrDefault(p.getIdEmpresa(), "Empresa " + p.getIdEmpresa()), p.getAccion(),
                        p.getEstadoNuevo(), p.getEstadoPagoNuevo(), motivoLegible(p.getMotivo())))
                .toList();
    }

    /**
     * Alta de una empresa con su Admin desde la consola, sin pago (clientes atendidos en persona, cortesías).
     * La vigencia la elige el Super Admin; sin fecha, la que corresponde a la periodicidad.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public TenantDetalleResponse crearEmpresaDesdePlataforma(CrearEmpresaRequest datos, String ipOrigen) {
        String nit = datos.nit().trim();
        String correo = datos.adminEmail().trim().toLowerCase(Locale.ROOT);
        if (empresaRepository.existsByNit(nit) || usuarioRepository.existsByEmailIgnoreCase(correo)) {
            throw new ConflictException("El NIT o el correo ya están registrados");
        }
        PlanSuscripcion plan = planSuscripcionRepository.findById(datos.planId())
                .orElseThrow(() -> new NotFoundException("El plan elegido no existe."));
        LocalDate hoy = LocalDate.now();
        if (datos.fechaFin() != null && datos.fechaFin().isBefore(hoy)) {
            throw new BadRequestException("La vigencia debe terminar hoy o después.");
        }
        String periodicidad = datos.periodicidad() == null ? "MENSUAL" : datos.periodicidad();
        LocalDate fin = plan.esGratis() ? null
                : datos.fechaFin() != null ? datos.fechaFin() : calcularFechaFin(hoy, periodicidad);
        RegistroEmpresaRequest registro = new RegistroEmpresaRequest(nit, datos.razonSocial(), null, null,
                datos.tipoRubro(), plan.getId(), "PLATAFORMA", null, null, datos.adminNombre(), datos.adminApellido(),
                correo, datos.adminPassword(), datos.adminTelefono(), periodicidad, null, 5, 1, 12, "POR_LOTES", null,
                datos.correoEmpresa(), datos.telefonoEmpresa(), datos.ciudad());
        Long[] ids = crearEmpresaYAdmin(registro, plan, hoy, fin, periodicidad, "PLATAFORMA", BigDecimal.ZERO, null);
        return transactionTemplate.execute(status -> {
            suscripcionEmpresaRepository.findFirstByEmpresaIdOrderByIdDesc(ids[0]).ifPresent(s -> {
                s.setEstadoPago("PAGADO");
                registrarAuditoriaPago(ids[0], s.getId(), null, "ALTA_PLATAFORMA", "SIN_SUSCRIPCION", "ACTIVA", null,
                        "PAGADO", "Alta desde la consola con el plan " + plan.getNombreLegible() + ". " + datos.motivo().trim(),
                        ipOrigen);
            });
            return obtenerDetalleTenant(ids[0]);
        });
    }

    public TenantDetalleResponse editarEmpresa(Long empresaId, EditarEmpresaRequest datos) {
        Empresa empresa = empresaRepository.findById(empresaId)
                .filter(Empresa::isActivo)
                .orElseThrow(() -> new NotFoundException("Empresa no encontrada."));
        String nit = datos.nit().trim();
        if (!nit.equals(empresa.getNit()) && empresaRepository.existsByNit(nit)) {
            throw new ConflictException("Ya existe otra empresa con ese NIT.");
        }
        empresa.setRazonSocial(datos.razonSocial().trim());
        empresa.setNit(nit);
        if (textoOpcional(datos.tipoRubro()) != null) {
            empresa.setTipoRubro(datos.tipoRubro().trim());
        }
        empresa.setCiudad(textoOpcional(datos.ciudad()));
        empresa.setCorreoContacto(textoOpcional(datos.correoContacto()));
        empresa.setTelefono(textoOpcional(datos.telefono()));
        empresaRepository.save(empresa);
        return obtenerDetalleTenant(empresaId);
    }

    private void validarUpgradeSinPendientes(Long empresaId, SuscripcionEmpresa suscripcion) {
        if ("PENDIENTE_VERIFICACION".equalsIgnoreCase(suscripcion.getEstado())) {
            throw new ConflictException(
                    "La suscripción tiene un pago pendiente de verificación; espera su aprobación antes de cambiar de plan.");
        }
        if (solicitudUpgradeRepository
                .findFirstByIdEmpresaAndEstadoOrderByIdDesc(empresaId, "PENDIENTE_VERIFICACION")
                .isPresent()) {
            throw new ConflictException("Ya existe una solicitud de upgrade pendiente de verificación.");
        }
    }

    /** Beneficio de cada módulo, en el orden en que se muestra. */
    private static final Map<String, String> BENEFICIO_MODULO = new LinkedHashMap<>();
    static {
        BENEFICIO_MODULO.put("CATALOGO", "Catálogo de artículos con clasificación ABC");
        BENEFICIO_MODULO.put("PRODUCCION_BASICA", "Listas de materiales (BOM) con explosión e implosión");
        BENEFICIO_MODULO.put("INVENTARIOS", "Almacenes, ubicaciones, movimientos y kárdex");
        BENEFICIO_MODULO.put("NOTIFICACIONES", "Alertas de stock bajo y de excepciones");
        BENEFICIO_MODULO.put("DEMANDA_PEDIDOS", "Pedidos de clientes con fecha comprometida");
        BENEFICIO_MODULO.put("PROVEEDORES", "Proveedores y artículos que suministran");
        BENEFICIO_MODULO.put("MPS", "Plan maestro de producción y promesa de entrega (ATP)");
        BENEFICIO_MODULO.put("MOTOR_MRP", "Cálculo MRP con políticas de lote, excepciones y pegging");
        BENEFICIO_MODULO.put("REPORTES", "Reportes, consultas QBE y tablero BI con exportación a Excel y PDF");
        BENEFICIO_MODULO.put("REPORTES_IA", "Consultas de reportes en lenguaje natural y por voz");
    }

    /** Lo que trae todo plan, sin importar el nivel. */
    private static final List<String> BENEFICIOS_COMUNES = List.of(
            "Roles y permisos por módulo para tu equipo",
            "Bitácora de auditoría con verificación de integridad",
            "Personalización de colores, logo, idioma y menú",
            "App móvil con escáner de códigos de barras y QR");

    /**
     * Descripción y beneficios de un plan armados con sus límites y módulos reales, así lo que se
     * ofrece coincide siempre con lo que el plan habilita.
     */
    public PlanSuscripcionResponse mapearPlanResponse(PlanSuscripcion plan) {
        Set<String> modulos = plan.getModulos() != null ? plan.getModulos() : Set.of();
        List<String> caracteristicas = new ArrayList<>();
        caracteristicas.add(capacidad(plan.getMaxUsuarios(), "usuario", "usuarios"));
        caracteristicas.add(capacidad(plan.getMaxAlmacenes(), "almacén", "almacenes"));
        caracteristicas.add(capacidad(plan.getMaxArticulos(), "artículo", "artículos"));
        BENEFICIO_MODULO.forEach((modulo, beneficio) -> {
            if (modulos.contains(modulo)) {
                caracteristicas.add(beneficio);
            }
        });
        if (modulos.contains("RESPALDOS")) {
            caracteristicas.add(plan.isBackupsAutomaticos()
                    ? "Respaldos manuales y automáticos, con restauración por módulo"
                    : "Respaldos manuales con restauración por módulo");
        }
        caracteristicas.addAll(BENEFICIOS_COMUNES);
        if (plan.esGratis()) {
            caracteristicas.add("Sin tarjeta y sin vencimiento");
        }
        return PlanSuscripcionResponse.from(plan, descripcionDe(plan), caracteristicas);
    }

    public String descripcionDe(PlanSuscripcion plan) {
        return plan.getDescripcion() != null ? plan.getDescripcion() : "Plan de suscripción de NexoMRP.";
    }

    /** Qué aporta un módulo, en palabras de quien lo compra. */
    public String beneficioDeModulo(String modulo) {
        return "RESPALDOS".equals(modulo) ? "Respaldos con restauración por módulo" : BENEFICIO_MODULO.get(modulo);
    }

    /** "Hasta 2.000 artículos" o "Artículos ilimitados" si el plan no tiene tope. */
    private static String capacidad(Integer limite, String singular, String plural) {
        if (limite == null) {
            return Character.toUpperCase(plural.charAt(0)) + plural.substring(1) + " ilimitados";
        }
        String cantidad = NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-BO")).format(limite);
        return "Hasta " + cantidad + " " + (limite == 1 ? singular : plural);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public AuthDtos.LoginResponse registrarEmpresa(RegistroEmpresaRequest request) {
        if (!ajustes.registroAbierto()) {
            throw new ConflictException("El registro de empresas nuevas está cerrado por ahora. Escribe a soporte.");
        }
        String nitClean = request.nit().trim();
        String emailClean = request.adminEmail().trim().toLowerCase(Locale.ROOT);

        // 1-2. Validar NIT y correo únicos
        if (empresaRepository.existsByNit(nitClean) || usuarioRepository.existsByEmailIgnoreCase(emailClean)) {
            throw new ConflictException("El NIT o el correo ya están registrados");
        }

        // 3. Validar plan existente
        if (request.planId() == null) {
            throw new BadRequestException("Debe indicar el plan de suscripción (planId).");
        }
        PlanSuscripcion plan = planSuscripcionRepository.findById(request.planId())
                .orElseThrow(
                        () -> new NotFoundException("Plan de suscripción no encontrado con ID: " + request.planId()));
        if (!plan.isActivo()) {
            throw new BadRequestException("Ese plan ya no se ofrece. Elige otro.");
        }

        // 4. Determinar vigencia, periodicidad y monto según tipo de plan
        boolean esGratis = plan.esGratis();
        LocalDate fechaInicio = LocalDate.now();
        LocalDate fechaFin;
        BigDecimal montoACobrar;
        String periodicidad;
        String metodoPago;
        PagoValidado pagoValidado = null;

        if (esGratis) {
            fechaFin = null; // El plan gratuito no vence: lo limita su volumen.
            montoACobrar = BigDecimal.ZERO;
            metodoPago = "GRATIS";
            periodicidad = "MENSUAL";
        } else {
            if (request.periodicidad() != null && !request.periodicidad().isBlank()
                    && !"MENSUAL".equalsIgnoreCase(request.periodicidad().trim())
                    && !"ANUAL".equalsIgnoreCase(request.periodicidad().trim())) {
                throw new BadRequestException("La periodicidad debe ser MENSUAL o ANUAL.");
            }
            boolean esAnual = request.periodicidad() != null && "ANUAL".equalsIgnoreCase(request.periodicidad().trim());
            if (esAnual) {
                fechaFin = fechaInicio.plusYears(1);
                montoACobrar = (plan.getPrecioAnual() != null && plan.getPrecioAnual().compareTo(BigDecimal.ZERO) > 0)
                        ? plan.getPrecioAnual()
                        : plan.getPrecioMensual().multiply(BigDecimal.valueOf(12));
                periodicidad = "ANUAL";
            } else {
                fechaFin = fechaInicio.plusMonths(1);
                montoACobrar = plan.getPrecioMensual();
                periodicidad = "MENSUAL";
            }
            String comprobante = request.referenciaPago() != null && !request.referenciaPago().isBlank()
                    ? request.referenciaPago()
                    : request.comprobantePago();
            pagoValidado = validarPago(
                    request.metodoPago(),
                    request.paymentIntentId(),
                    comprobante,
                    plan,
                    periodicidad,
                    ownerEmail(emailClean),
                    montoACobrar);
            metodoPago = pagoValidado.metodo();
        }

        Long[] ids = crearEmpresaYAdmin(request, plan, fechaInicio, fechaFin, periodicidad, metodoPago,
                montoACobrar, pagoValidado);
        Long adminId = ids[1];
        avisosPlataforma.empresaNueva(request.razonSocial().trim(), AvisosPlataforma.plan(plan.getNombre()),
                montoACobrar, metodoPago,
                pagoValidado != null && "PENDIENTE_VERIFICACION".equalsIgnoreCase(pagoValidado.estadoPago()));

        // 11. Generar token y respuesta de autenticación
        return transactionTemplate.execute(status -> {
            Usuario admin = usuarioRepository.findById(adminId).orElseThrow();
            IssuedToken token = jwtTokenService.issue(admin);
            return new AuthDtos.LoginResponse(
                    token.value(),
                    "Bearer",
                    token.expiresAt(),
                    CurrentUserResponse.from(admin));
        });
    }

    /** Empresa, suscripción, Admin y datos iniciales. Devuelve el id de la empresa y el del Admin. */
    private Long[] crearEmpresaYAdmin(RegistroEmpresaRequest request, PlanSuscripcion plan, LocalDate fechaInicio,
            LocalDate fechaFin, String periodicidad, String metodoPago, BigDecimal montoACobrar,
            PagoValidado pagoValidado) {
        String nitClean = request.nit().trim();
        String emailClean = request.adminEmail().trim().toLowerCase(Locale.ROOT);

        // 5. Determinar código y slug de empresa
        String codigoEmpresa = (request.codigoEmpresa() != null && !request.codigoEmpresa().isBlank())
                ? request.codigoEmpresa().trim()
                : nitClean;
        if (empresaRepository.existsByCodigoEmpresa(codigoEmpresa)) {
            codigoEmpresa = codigoEmpresa + "-" + System.currentTimeMillis() % 1000;
        }

        String baseSlug = (request.dominioSlug() != null && !request.dominioSlug().isBlank())
                ? slugificar(request.dominioSlug())
                : slugificar(request.razonSocial());
        String dominioSlug = baseSlug;
        if (empresaRepository.existsByDominioSlug(dominioSlug)) {
            dominioSlug = baseSlug + "-" + (System.currentTimeMillis() % 10000);
        }

        String tipoRubro = (request.tipoRubro() != null && !request.tipoRubro().isBlank())
                ? request.tipoRubro().trim()
                : "MANUFACTURA";

        // 6-9. Persistencia principal en su propia transacción, confirmada antes del
        // seed
        // (el seed corre en otra sesión/tenant y necesita ver la empresa ya confirmada
        // por la FK).
        final Long[] ids = new Long[2];
        final String finalCodigo = codigoEmpresa;
        final String finalSlug = dominioSlug;
        final PagoValidado pagoFinal = pagoValidado;
        transactionTemplate.executeWithoutResult(status -> {
            Empresa nueva = new Empresa(finalCodigo, request.razonSocial().trim(), finalSlug, tipoRubro, nitClean);
            nueva.setCorreoContacto(textoOpcional(request.correoEmpresa()) != null
                    ? request.correoEmpresa().trim().toLowerCase(Locale.ROOT)
                    : emailClean);
            nueva.setTelefono(textoOpcional(request.telefonoEmpresa()) != null
                    ? request.telefonoEmpresa().trim()
                    : textoOpcional(request.adminTelefono()));
            nueva.setCiudad(textoOpcional(request.ciudad()));
            Empresa empresa = empresaRepository.save(nueva);

            String estadoInicial = (pagoFinal != null
                    && "PENDIENTE_VERIFICACION".equalsIgnoreCase(pagoFinal.estadoPago()))
                            ? "PENDIENTE_VERIFICACION"
                            : "ACTIVA";
            SuscripcionEmpresa suscripcion = new SuscripcionEmpresa(
                    empresa, plan, fechaInicio, fechaFin, estadoInicial, periodicidad, metodoPago, montoACobrar);
            if (pagoFinal != null) {
                suscripcion.setPaymentIntentId(pagoFinal.paymentIntentId());
                suscripcion.setReferenciaPago(pagoFinal.referencia());
                suscripcion.setEstadoPago(pagoFinal.estadoPago());
            }
            suscripcionEmpresaRepository.save(suscripcion);
            if (pagoFinal != null && "PAGADO".equals(pagoFinal.estadoPago())) {
                registrarCobro(empresa.getId(), suscripcion.getId(), "SIN_SUSCRIPCION", pagoFinal, plan, periodicidad,
                        montoACobrar);
            }

            configuracionUiEmpresaRepository.save(new ConfiguracionUiEmpresa(empresa));

            int dias = request.diasLaborales() != null && request.diasLaborales() > 0 ? request.diasLaborales() : 5;
            int turnos = request.turnosTrabajo() != null && request.turnosTrabajo() > 0 ? request.turnosTrabajo() : 1;
            int horizonte = request.horizonteSemanas() != null && request.horizonteSemanas() > 0 ? request.horizonteSemanas() : 12;
            String rubro = request.tipoRubro() != null && !request.tipoRubro().isBlank() ? request.tipoRubro().trim() : "MANUFACTURA";
            String manufactura = request.tipoManufactura() != null && !request.tipoManufactura().isBlank() ? request.tipoManufactura().trim() : "POR_LOTES";

            cuestionarioOnboardingRepository.save(new CuestionarioOnboarding(
                    empresa.getId(), rubro, dias, turnos, horizonte, manufactura, request.tamanoPersonal()));

            Usuario admin = new Usuario(
                    request.adminNombre().trim(),
                    request.adminApellido().trim(),
                    emailClean,
                    passwordEncoder.encode(request.adminPassword()));
            admin.setEmpresaId(empresa.getId());
            admin.setTipoUsuario("TENANT_ADMIN");
            if (request.adminTelefono() != null && !request.adminTelefono().isBlank()) {
                admin.setTelefono(request.adminTelefono().trim());
            }
            Rol rolAdmin = rolBaseService.asegurarRol(RolBaseService.ADMINISTRADOR);
            admin.getRoles().add(rolAdmin);
            admin = usuarioRepository.save(admin);

            ids[0] = empresa.getId();
            ids[1] = admin.getId();
        });
        Long empresaId = ids[0];
        Long adminId = ids[1];

        // 10. Seed obligatorio de parámetros y calendario en nueva empresa
        // (REQUIRES_NEW)
        TenantContext.set(empresaId, false);
        try {
            int dias = request.diasLaborales() != null && request.diasLaborales() > 0 ? request.diasLaborales() : 5;
            int horizonte = request.horizonteSemanas() != null && request.horizonteSemanas() > 0 ? request.horizonteSemanas() : 12;
            saasEmpresaSeeder.seedEmpresaNueva(empresaId, dias, horizonte);
        } catch (RuntimeException ex) {
            TenantContext.clear();
            eliminarEmpresaRecienCreada(empresaId, adminId);
            throw ex;
        } finally {
            TenantContext.clear();
        }
        return ids;
    }

    private void eliminarEmpresaRecienCreada(Long empresaId, Long adminId) {
        transactionTemplate.executeWithoutResult(status -> {
            usuarioRepository.findById(adminId).ifPresent(usuarioRepository::delete);
            configuracionUiEmpresaRepository.findAll().stream()
                    .filter(c -> c.getEmpresa() != null && empresaId.equals(c.getEmpresa().getId()))
                    .forEach(configuracionUiEmpresaRepository::delete);
            suscripcionEmpresaRepository.findAll().stream()
                    .filter(s -> s.getEmpresa() != null && empresaId.equals(s.getEmpresa().getId()))
                    .forEach(suscripcionEmpresaRepository::delete);
            empresaRepository.deleteById(empresaId);
        });
    }

    @Transactional(readOnly = true)
    public MiSuscripcionResponse obtenerMiSuscripcion(Long empresaId) {
        if (empresaId == null) {
            throw new BadRequestException("Se requiere el contexto de una empresa para consultar la suscripción.");
        }

        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresaId)
                .orElseThrow(() -> new NotFoundException("No se encontró información de suscripción para la empresa."));

        PlanSuscripcion plan = suscripcion.getPlan();

        Long diasRestantes = suscripcion.getFechaFin() != null
                ? Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), suscripcion.getFechaFin()))
                : null;

        // Conteo de recursos
        long usuariosUsados = usuarioRepository.countByEmpresaId(empresaId);

        long articulosUsados = articuloRepository.count();
        long almacenesUsados = almacenRepository.count();

        ConsumoRecursoDto consumoUsuarios = new ConsumoRecursoDto(
                usuariosUsados,
                plan.getMaxUsuarios(),
                plan.getMaxUsuarios() == null);

        ConsumoRecursoDto consumoArticulos = new ConsumoRecursoDto(
                articulosUsados,
                plan.getMaxArticulos(),
                plan.getMaxArticulos() == null);

        ConsumoRecursoDto consumoAlmacenes = new ConsumoRecursoDto(
                almacenesUsados,
                plan.getMaxAlmacenes(),
                plan.getMaxAlmacenes() == null);

        SolicitudUpgradeResponse solicitudPendiente = solicitudUpgradeRepository
                .findFirstByIdEmpresaAndEstadoOrderByIdDesc(empresaId, "PENDIENTE_VERIFICACION")
                .map(SolicitudUpgradeResponse::from)
                .orElse(null);

        return new MiSuscripcionResponse(
                mapearPlanResponse(plan),
                suscripcion.getEstado(),
                suscripcion.getPeriodicidad(),
                suscripcion.getFechaInicio(),
                suscripcion.getFechaFin(),
                diasRestantes,
                consumoUsuarios,
                consumoArticulos,
                consumoAlmacenes,
                solicitudPendiente);
    }

    private TenantResumenDto mapearTenantResumen(Empresa empresa) {
        Long empresaId = empresa.getId();
        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresaId)
                .orElse(null);
        Usuario administrador = usuarioRepository
                .findAdministradoresByEmpresaId(empresaId, PageRequest.of(0, 1))
                .stream()
                .findFirst()
                .orElse(null);
        SolicitudUpgradeResponse solicitudPendiente = solicitudUpgradeRepository
                .findFirstByIdEmpresaAndEstadoOrderByIdDesc(empresaId, "PENDIENTE_VERIFICACION")
                .map(SolicitudUpgradeResponse::from)
                .orElse(null);

        return new TenantResumenDto(
                empresaId,
                empresa.getRazonSocial(),
                empresa.getNit(),
                empresa.getCiudad(),
                empresa.getCorreoContacto(),
                empresa.getTelefono(),
                empresa.getCreadoEn() == null ? null : empresa.getCreadoEn().atZone(ZoneOffset.UTC).toLocalDate(),
                administrador == null ? null : administrador.getFullName(),
                administrador == null ? null : administrador.getEmail(),
                suscripcion == null || suscripcion.getPlan() == null ? null : suscripcion.getPlan().getNombre(),
                suscripcion == null ? null : suscripcion.getPeriodicidad(),
                suscripcion == null ? "SIN_SUSCRIPCION" : suscripcion.getEstado(),
                suscripcion == null ? null : suscripcion.getFechaFin(),
                usuarioRepository.countByEmpresaId(empresaId),
                articuloRepository.countGlobalByEmpresaId(empresaId),
                solicitudPendiente);
    }

    private static String textoOpcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private String slugificar(String input) {
        if (input == null || input.isBlank()) {
            return "empresa-" + System.currentTimeMillis();
        }
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return normalized.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }

    private String normalizarPeriodicidad(String periodicidad) {
        if (periodicidad == null) {
            throw new BadRequestException("La periodicidad debe ser MENSUAL o ANUAL.");
        }
        String normalizada = periodicidad.trim().toUpperCase(Locale.ROOT);
        if (!"MENSUAL".equals(normalizada) && !"ANUAL".equals(normalizada)) {
            throw new BadRequestException("La periodicidad debe ser MENSUAL o ANUAL.");
        }
        return normalizada;
    }

    private BigDecimal obtenerPrecio(PlanSuscripcion plan, String periodicidad) {
        if ("ANUAL".equals(periodicidad)) {
            BigDecimal precioAnual = plan.getPrecioAnual();
            return precioAnual != null && precioAnual.compareTo(BigDecimal.ZERO) > 0
                    ? precioAnual
                    : plan.getPrecioMensual().multiply(BigDecimal.valueOf(12));
        }
        return plan.getPrecioMensual();
    }

    @Transactional(readOnly = true)
    public List<String> obtenerModulosPorEmpresa(Long empresaId) {
        if (empresaId == null) {
            return List.of();
        }
        return suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresaId)
                .map(SuscripcionEmpresa::getPlan)
                .map(PlanSuscripcion::getModulos)
                .map(modulos -> modulos.stream().sorted().toList())
                .orElse(List.of());
    }

    /** HU-53: si la suscripción activa de la empresa incluye respaldos automáticos. */
    @Transactional(readOnly = true)
    public boolean permiteRespaldosAutomaticos(Long empresaId) {
        if (empresaId == null) {
            return false;
        }
        return suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresaId)
                .filter(suscripcion -> "ACTIVA".equals(suscripcion.getEstado()))
                .map(SuscripcionEmpresa::getPlan)
                .map(PlanSuscripcion::isBackupsAutomaticos)
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean tieneModulo(Long empresaId, String modulo) {
        if (empresaId == null || modulo == null) {
            return false;
        }
        return obtenerModulosPorEmpresa(empresaId).contains(modulo.toUpperCase(Locale.ROOT));
    }

    @Transactional(readOnly = true)
    public Optional<CuestionarioOnboardingResponse> obtenerCuestionarioOnboarding(Long empresaId) {
        if (empresaId == null) {
            return Optional.empty();
        }
        return cuestionarioOnboardingRepository.findByIdEmpresa(empresaId)
                .map(CuestionarioOnboardingResponse::from);
    }
}
