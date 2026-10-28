package bo.edu.uagrm.nexomrp.saas.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.saas.exception.LimitePlanExcedidoException;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@Service
@Transactional(readOnly = true)
public class LimiteService {

    private final SuscripcionEmpresaRepository suscripcionEmpresaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ArticuloRepository articuloRepository;
    private final AlmacenRepository almacenRepository;

    public LimiteService(
            SuscripcionEmpresaRepository suscripcionEmpresaRepository,
            UsuarioRepository usuarioRepository,
            ArticuloRepository articuloRepository,
            AlmacenRepository almacenRepository) {
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
        this.usuarioRepository = usuarioRepository;
        this.articuloRepository = articuloRepository;
        this.almacenRepository = almacenRepository;
    }

    public void validarAltaUsuario(Long empresaId) {
        if (empresaId == null) {
            return;
        }
        PlanSuscripcion plan = obtenerPlanActivo(empresaId);
        if (plan == null || plan.getMaxUsuarios() == null) {
            return; // Ilimitado
        }
        int limite = plan.getMaxUsuarios();
        long actual = usuarioRepository.countByEmpresaId(empresaId);
        if (actual >= limite) {
            throw new LimitePlanExcedidoException(
                    "usuarios",
                    limite,
                    actual,
                    "Ha alcanzado el límite máximo de usuarios permitido por su plan (" + limite + ")."
            );
        }
    }

    public void validarAltaArticulo(Long empresaId) {
        if (empresaId == null) {
            return;
        }
        PlanSuscripcion plan = obtenerPlanActivo(empresaId);
        if (plan == null || plan.getMaxArticulos() == null) {
            return; // Ilimitado
        }
        int limite = plan.getMaxArticulos();

        Long currentTenant = TenantContext.getTenantId();
        boolean superAdmin = TenantContext.isSuperAdmin();
        long actual;
        TenantContext.set(empresaId, false);
        try {
            actual = articuloRepository.count();
        } finally {
            TenantContext.set(currentTenant, superAdmin);
        }

        if (actual >= limite) {
            throw new LimitePlanExcedidoException(
                    "articulos",
                    limite,
                    actual,
                    "Ha alcanzado el límite máximo de artículos permitido por su plan (" + limite + ")."
            );
        }
    }

    public void validarAltaAlmacen(Long empresaId) {
        if (empresaId == null) {
            return;
        }
        PlanSuscripcion plan = obtenerPlanActivo(empresaId);
        if (plan == null || plan.getMaxAlmacenes() == null) {
            return; // Ilimitado
        }
        int limite = plan.getMaxAlmacenes();

        Long currentTenant = TenantContext.getTenantId();
        boolean superAdmin = TenantContext.isSuperAdmin();
        long actual;
        TenantContext.set(empresaId, false);
        try {
            actual = almacenRepository.count();
        } finally {
            TenantContext.set(currentTenant, superAdmin);
        }

        if (actual >= limite) {
            throw new LimitePlanExcedidoException(
                    "almacenes",
                    limite,
                    actual,
                    "Ha alcanzado el límite máximo de almacenes permitido por su plan (" + limite + ")."
            );
        }
    }

    private PlanSuscripcion obtenerPlanActivo(Long empresaId) {
        Optional<SuscripcionEmpresa> opt = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresaId);
        return opt.map(SuscripcionEmpresa::getPlan).orElse(null);
    }
}
