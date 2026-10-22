package bo.edu.uagrm.nexomrp.saas.service;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.ConsumoRecursoDto;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.MiSuscripcionResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.PlanSuscripcionResponse;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.RegistroEmpresaRequest;
import bo.edu.uagrm.nexomrp.saas.model.ConfiguracionUiEmpresa;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.ConfiguracionUiEmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Service
@Transactional
public class SaasService {

    private final EmpresaRepository empresaRepository;
    private final PlanSuscripcionRepository planSuscripcionRepository;
    private final SuscripcionEmpresaRepository suscripcionEmpresaRepository;
    private final ConfiguracionUiEmpresaRepository configuracionUiEmpresaRepository;
    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;
    private final PagoGateway pagoGateway;
    private final SaasEmpresaSeeder saasEmpresaSeeder;
    private final JwtTokenService jwtTokenService;
    private final ArticuloRepository articuloRepository;
    private final AlmacenRepository almacenRepository;

    public SaasService(
            EmpresaRepository empresaRepository,
            PlanSuscripcionRepository planSuscripcionRepository,
            SuscripcionEmpresaRepository suscripcionEmpresaRepository,
            ConfiguracionUiEmpresaRepository configuracionUiEmpresaRepository,
            UsuarioRepository usuarioRepository,
            RolRepository rolRepository,
            PasswordEncoder passwordEncoder,
            PagoGateway pagoGateway,
            SaasEmpresaSeeder saasEmpresaSeeder,
            JwtTokenService jwtTokenService,
            ArticuloRepository articuloRepository,
            AlmacenRepository almacenRepository) {
        this.empresaRepository = empresaRepository;
        this.planSuscripcionRepository = planSuscripcionRepository;
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
        this.configuracionUiEmpresaRepository = configuracionUiEmpresaRepository;
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
        this.passwordEncoder = passwordEncoder;
        this.pagoGateway = pagoGateway;
        this.saasEmpresaSeeder = saasEmpresaSeeder;
        this.jwtTokenService = jwtTokenService;
        this.articuloRepository = articuloRepository;
        this.almacenRepository = almacenRepository;
    }

    @Transactional(readOnly = true)
    public List<PlanSuscripcionResponse> obtenerPlanesDisponibles() {
        return planSuscripcionRepository.findAllByOrderByPrecioMensualAsc()
                .stream()
                .map(PlanSuscripcionResponse::from)
                .toList();
    }

    public AuthDtos.LoginResponse registrarEmpresa(RegistroEmpresaRequest request) {
        String nitClean = request.nit().trim();
        String emailClean = request.adminEmail().trim().toLowerCase(Locale.ROOT);

        // 1. Validar NIT único
        if (empresaRepository.existsByNit(nitClean)) {
            throw new ConflictException("Ya existe una empresa registrada con el NIT " + request.nit());
        }

        // 2. Validar email único global
        if (usuarioRepository.existsByEmailIgnoreCase(emailClean)) {
            throw new ConflictException("Ya existe un usuario registrado con el correo " + request.adminEmail());
        }

        // 3. Validar plan existente
        PlanSuscripcion plan = planSuscripcionRepository.findById(request.planId())
                .orElseThrow(() -> new NotFoundException("Plan de suscripción no encontrado con ID: " + request.planId()));

        // 4. Procesar pago simulado
        PagoGateway.ResultadoPago resultadoPago = pagoGateway.procesarPago(
                request.referenciaPago(),
                plan.getPrecioMensual(),
                request.metodoPago()
        );
        if (!resultadoPago.exitoso()) {
            throw new BadRequestException("Pago rechazado: " + resultadoPago.mensaje());
        }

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

        // 6. Crear Empresa
        Empresa empresa = new Empresa(codigoEmpresa, request.razonSocial().trim(), dominioSlug, tipoRubro, nitClean);
        empresa = empresaRepository.save(empresa);

        // 7. Crear Suscripción ACTIVA por 1 mes
        LocalDate fechaInicio = LocalDate.now();
        LocalDate fechaFin = fechaInicio.plusMonths(1);
        SuscripcionEmpresa suscripcion = new SuscripcionEmpresa(
                empresa,
                plan,
                fechaInicio,
                fechaFin,
                "ACTIVA",
                request.metodoPago().trim(),
                plan.getPrecioMensual()
        );
        suscripcionEmpresaRepository.save(suscripcion);

        // 8. Crear Configuración UI por defecto
        ConfiguracionUiEmpresa configUi = new ConfiguracionUiEmpresa(empresa);
        configuracionUiEmpresaRepository.save(configUi);

        // 9. Crear Usuario Administrador
        Usuario admin = new Usuario(
                request.adminNombre().trim(),
                request.adminApellido().trim(),
                emailClean,
                passwordEncoder.encode(request.adminPassword())
        );
        admin.setEmpresaId(empresa.getId());
        admin.setTipoUsuario("TENANT_ADMIN");
        if (request.adminTelefono() != null && !request.adminTelefono().isBlank()) {
            admin.setTelefono(request.adminTelefono().trim());
        }

        Rol rolAdmin = rolRepository.findByNombre("ADMINISTRADOR")
                .orElseThrow(() -> new NotFoundException("Rol ADMINISTRADOR no encontrado en el sistema"));
        admin.getRoles().add(rolAdmin);
        admin = usuarioRepository.save(admin);

        // 10. Seed obligatorio de parámetros y calendario en nueva empresa (REQUIRES_NEW)
        TenantContext.set(empresa.getId(), false);
        try {
            saasEmpresaSeeder.seedEmpresaNueva(empresa.getId());
        } finally {
            TenantContext.clear();
        }

        // 11. Generar token y respuesta de autenticación
        IssuedToken token = jwtTokenService.issue(admin);
        return new AuthDtos.LoginResponse(
                token.value(),
                "Bearer",
                token.expiresAt(),
                CurrentUserResponse.from(admin)
        );
    }

    @Transactional(readOnly = true)
    public MiSuscripcionResponse obtenerMiSuscripcion(Long empresaId) {
        if (empresaId == null) {
            throw new BadRequestException("Se requiere el contexto de una empresa para consultar la suscripción.");
        }

        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresaId)
                .orElseThrow(() -> new NotFoundException("No se encontró información de suscripción para la empresa."));

        PlanSuscripcion plan = suscripcion.getPlan();

        long diasRestantes = Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), suscripcion.getFechaFin()));

        // Conteo de recursos
        long usuariosUsados = usuarioRepository.countByEmpresaId(empresaId);

        TenantContext.set(empresaId, false);
        long articulosUsados;
        long almacenesUsados;
        try {
            articulosUsados = articuloRepository.count();
            almacenesUsados = almacenRepository.count();
        } finally {
            TenantContext.clear();
        }

        ConsumoRecursoDto consumoUsuarios = new ConsumoRecursoDto(
                usuariosUsados,
                plan.getMaxUsuarios(),
                plan.getMaxUsuarios() == null
        );

        ConsumoRecursoDto consumoArticulos = new ConsumoRecursoDto(
                articulosUsados,
                plan.getMaxArticulos(),
                plan.getMaxArticulos() == null
        );

        ConsumoRecursoDto consumoAlmacenes = new ConsumoRecursoDto(
                almacenesUsados,
                plan.getMaxAlmacenes(),
                plan.getMaxAlmacenes() == null
        );

        return new MiSuscripcionResponse(
                PlanSuscripcionResponse.from(plan),
                suscripcion.getEstado(),
                suscripcion.getFechaInicio(),
                suscripcion.getFechaFin(),
                diasRestantes,
                consumoUsuarios,
                consumoArticulos,
                consumoAlmacenes
        );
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
}
