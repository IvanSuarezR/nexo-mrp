package bo.edu.uagrm.nexomrp.saas.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.GuardarPlanRequest;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.ModuloPlanResponse;
import bo.edu.uagrm.nexomrp.saas.dto.PlataformaDtos.PlanAdminResponse;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;

/**
 * El Super Admin crea planes y cambia sus precios, límites y módulos. El cambio vale de inmediato: la API
 * consulta el plan en cada petición y los menús se actualizan al volver a entrar.
 */
@Service
public class PlanAdminService {

    /** Módulos que se venden, en el orden en que se muestran, con lo que necesitan para funcionar. */
    private static final Map<String, String> MODULOS = new LinkedHashMap<>();
    private static final Map<String, Set<String>> REQUIERE = Map.of(
            "MPS", Set.of("DEMANDA_PEDIDOS", "PRODUCCION_BASICA"),
            "MOTOR_MRP", Set.of("MPS", "PRODUCCION_BASICA", "INVENTARIOS"),
            "REPORTES_IA", Set.of("REPORTES"));

    static {
        MODULOS.put("CATALOGO", "Catálogo de artículos");
        MODULOS.put("PRODUCCION_BASICA", "Listas de materiales");
        MODULOS.put("INVENTARIOS", "Almacenes e inventario");
        MODULOS.put("NOTIFICACIONES", "Alertas");
        MODULOS.put("DEMANDA_PEDIDOS", "Pedidos de clientes");
        MODULOS.put("PROVEEDORES", "Proveedores");
        MODULOS.put("MPS", "Plan maestro de producción");
        MODULOS.put("MOTOR_MRP", "Cálculo MRP");
        MODULOS.put("REPORTES", "Reportes y tablero BI");
        MODULOS.put("REPORTES_IA", "Reportes en lenguaje natural y por voz");
        MODULOS.put("RESPALDOS", "Respaldos y restauración");
    }

    private final PlanSuscripcionRepository planes;
    private final SuscripcionEmpresaRepository suscripciones;
    private final SaasService saasService;

    public PlanAdminService(PlanSuscripcionRepository planes, SuscripcionEmpresaRepository suscripciones,
            SaasService saasService) {
        this.planes = planes;
        this.suscripciones = suscripciones;
        this.saasService = saasService;
    }

    public List<ModuloPlanResponse> modulos() {
        return MODULOS.entrySet().stream()
                .map(m -> new ModuloPlanResponse(m.getKey(), m.getValue(), saasService.beneficioDeModulo(m.getKey())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PlanAdminResponse> listar() {
        return planes.findAllByOrderByPrecioMensualAsc().stream().map(this::respuesta).toList();
    }

    @Transactional
    public PlanAdminResponse crear(GuardarPlanRequest request) {
        if (request.nombre() == null || request.nombre().isBlank()) {
            throw new BadRequestException("Escribe el nombre del plan.");
        }
        String nombre = request.nombre().trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        if (planes.findByNombreIgnoreCase(nombre).isPresent()) {
            throw new ConflictException("Ya existe un plan con ese nombre.");
        }
        PlanSuscripcion plan = new PlanSuscripcion();
        plan.setNombre(nombre);
        return respuesta(planes.save(aplicar(plan, request)));
    }

    @Transactional
    public PlanAdminResponse actualizar(Long id, GuardarPlanRequest request) {
        PlanSuscripcion plan = planes.findById(id).orElseThrow(() -> new NotFoundException("El plan no existe."));
        return respuesta(planes.save(aplicar(plan, request)));
    }

    private PlanSuscripcion aplicar(PlanSuscripcion plan, GuardarPlanRequest request) {
        validarModulos(request.modulos());
        // El registro público usa un plan gratuito: no se puede retirar ni ponerle precio al último que queda.
        boolean sigueGratis = request.activo() && request.precioMensual().signum() == 0;
        boolean eraGratis = plan.getId() != null && plan.isActivo() && plan.esGratis();
        if (eraGratis && !sigueGratis && !hayOtroGratisActivo(plan)) {
            throw new ConflictException("Debe quedar un plan gratuito en el catálogo: el registro público lo usa.");
        }
        plan.setDescripcion(request.descripcion() == null || request.descripcion().isBlank()
                ? null : request.descripcion().trim());
        plan.setMaxUsuarios(request.maxUsuarios());
        plan.setMaxAlmacenes(request.maxAlmacenes());
        plan.setMaxArticulos(request.maxArticulos());
        plan.setPrecioMensual(request.precioMensual());
        plan.setPrecioAnual(request.precioAnual());
        plan.setBackupsAutomaticos(request.backupsAutomaticos());
        plan.setReportesVozIa(request.modulos().contains("REPORTES_IA"));
        plan.setActivo(request.activo());
        plan.setModulos(request.modulos());
        return plan;
    }

    private void validarModulos(Set<String> modulos) {
        for (String modulo : modulos) {
            if (!MODULOS.containsKey(modulo)) {
                throw new BadRequestException("El módulo " + modulo + " no existe.");
            }
        }
        if (!modulos.contains("CATALOGO")) {
            throw new BadRequestException("Todo plan necesita el catálogo de artículos.");
        }
        REQUIERE.forEach((modulo, necesarios) -> {
            if (modulos.contains(modulo)) {
                necesarios.stream().filter(n -> !modulos.contains(n)).findFirst().ifPresent(falta -> {
                    throw new BadRequestException(MODULOS.get(modulo) + " necesita " + MODULOS.get(falta) + ".");
                });
            }
        });
    }

    private boolean hayOtroGratisActivo(PlanSuscripcion plan) {
        return planes.findAllByOrderByPrecioMensualAsc().stream()
                .anyMatch(p -> p.isActivo() && p.esGratis() && !p.getId().equals(plan.getId()));
    }

    private PlanAdminResponse respuesta(PlanSuscripcion plan) {
        return new PlanAdminResponse(plan.getId(), plan.getNombre(), saasService.descripcionDe(plan),
                plan.getMaxUsuarios(), plan.getMaxAlmacenes(), plan.getMaxArticulos(), plan.getPrecioMensual(),
                plan.getPrecioAnual(), plan.isBackupsAutomaticos(), plan.isActivo(), plan.getModulos(),
                suscripciones.countByPlanId(plan.getId()));
    }
}
