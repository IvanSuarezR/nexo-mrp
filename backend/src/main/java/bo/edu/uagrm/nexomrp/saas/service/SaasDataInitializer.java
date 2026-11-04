package bo.edu.uagrm.nexomrp.saas.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.ClasificacionAbc;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.demand.EstadoPedido;
import bo.edu.uagrm.nexomrp.demand.PedidoCliente;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDetalle;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteRepository;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@Component
@Profile({"test", "local"})
public class SaasDataInitializer implements ApplicationRunner {

    private final EmpresaRepository empresaRepository;
    private final PlanSuscripcionRepository planSuscripcionRepository;
    private final SuscripcionEmpresaRepository suscripcionEmpresaRepository;
    private final ArticuloRepository articuloRepository;
    private final UnidadMedidaRepository unidadMedidaRepository;
    private final AlmacenRepository almacenRepository;
    private final StockRepository stockRepository;
    private final PedidoClienteRepository pedidoClienteRepository;
    private final bo.edu.uagrm.nexomrp.security.UsuarioRepository usuarioRepository;
    private final bo.edu.uagrm.nexomrp.security.RolRepository rolRepository;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final org.springframework.core.env.Environment environment;
    private final PlatformTransactionManager transactionManager;

    public SaasDataInitializer(
            EmpresaRepository empresaRepository,
            PlanSuscripcionRepository planSuscripcionRepository,
            SuscripcionEmpresaRepository suscripcionEmpresaRepository,
            ArticuloRepository articuloRepository,
            UnidadMedidaRepository unidadMedidaRepository,
            AlmacenRepository almacenRepository,
            StockRepository stockRepository,
            PedidoClienteRepository pedidoClienteRepository,
            bo.edu.uagrm.nexomrp.security.UsuarioRepository usuarioRepository,
            bo.edu.uagrm.nexomrp.security.RolRepository rolRepository,
            org.springframework.security.crypto.password.PasswordEncoder passwordEncoder,
            org.springframework.core.env.Environment environment,
            PlatformTransactionManager transactionManager) {
        this.empresaRepository = empresaRepository;
        this.planSuscripcionRepository = planSuscripcionRepository;
        this.suscripcionEmpresaRepository = suscripcionEmpresaRepository;
        this.articuloRepository = articuloRepository;
        this.unidadMedidaRepository = unidadMedidaRepository;
        this.almacenRepository = almacenRepository;
        this.stockRepository = stockRepository;
        this.pedidoClienteRepository = pedidoClienteRepository;
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
        this.transactionManager = transactionManager;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Mismos planes que las migraciones V41 y V45: todos tienen el ciclo MRP completo (catálogo, BOM,
        // inventario, pedidos, plan maestro, MRP, alertas y respaldos); cada nivel suma volumen y módulos.
        // Un límite null es ilimitado.
        java.util.Set<String> base = java.util.Set.of("CATALOGO", "PRODUCCION_BASICA", "INVENTARIOS",
                "NOTIFICACIONES", "RESPALDOS", "DEMANDA_PEDIDOS", "MPS", "MOTOR_MRP");
        java.util.Set<String> operacion = union(base, "PROVEEDORES");
        java.util.Set<String> planificacion = union(operacion, "REPORTES");

        asegurarPlan(new String[] {"GRATIS"}, 3, 100, 2, false, false, "0.00", "0.00", base,
                "El ciclo MRP completo para empezar: pedidos, plan maestro y cálculo de materiales. Sin tarjeta y sin vencimiento.");
        asegurarPlan(new String[] {"BASICO"}, 15, 2000, 5, true, false, "19.00", "182.40", operacion,
                "Para talleres y pymes: más usuarios y artículos, proveedores y respaldos automáticos.");
        asegurarPlan(new String[] {"INTERMEDIO", "PROFESIONAL"}, 40, 10000, 15, true, false,
                "49.00", "470.40", planificacion,
                "Para la mediana industria: reportes, consultas y tablero BI con exportación a Excel y PDF.");
        PlanSuscripcion avanzado = asegurarPlan(new String[] {"AVANZADO", "ENTERPRISE"}, null, null, 50, true, true,
                "99.00", "950.40", union(planificacion, "REPORTES_IA"),
                "Todo NexoMRP sin límite de usuarios ni artículos, con reportes en lenguaje natural y por voz.");

        // Asegurar Empresa 1 (DEFAULT)
        Empresa empresaDefault = empresaRepository.findById(1L).orElseGet(() -> {
            Optional<Empresa> byCode = empresaRepository.findByCodigoEmpresa("DEFAULT");
            if (byCode.isPresent()) {
                return byCode.get();
            }
            Empresa emp = new Empresa("DEFAULT", "Empresa Principal Demo", "demo", "MANUFACTURA", "1020304050");
            return empresaRepository.save(emp);
        });
        TenantContext.runAs(empresaDefault.getId(), () -> asegurarSuscripcionAvanzado(empresaDefault, avanzado));

        // Asegurar Empresa 2 (Tenant de pruebas de aislamiento)
        Empresa empresa2 = empresaRepository.findById(2L).orElseGet(() -> {
            Optional<Empresa> byCode = empresaRepository.findByCodigoEmpresa("DEMO-T2");
            if (byCode.isPresent()) {
                return byCode.get();
            }
            Empresa emp = new Empresa("DEMO-T2", "Empresa Dos Demo", "demo-t2", "MANUFACTURA", "2030405060");
            return empresaRepository.save(emp);
        });
        // Asegurar que todas las empresas en entorno local tengan plan AVANZADO activo
        empresaRepository.findAll().forEach(emp ->
                TenantContext.runAs(emp.getId(), () -> asegurarSuscripcionAvanzado(emp, avanzado)));

        // Sembrar datos fabriles demo para la empresa principal solo en entornos que no sean test
        boolean isTest = java.util.Arrays.asList(environment.getActiveProfiles()).contains("test");
        if (!isTest) {
            // La sesión de run() se abrió sin empresa e Hibernate no cambia de inquilino a mitad de una sesión:
            // los datos de la empresa van en una transacción propia, abierta ya con su inquilino.
            TransactionTemplate transaccionPropia = new TransactionTemplate(transactionManager);
            transaccionPropia.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            TenantContext.runAs(empresaDefault.getId(),
                    () -> transaccionPropia.executeWithoutResult(estado -> asegurarDatosFabrilesDemo()));

            // Asegurar cuenta de Administrador de Inquilino Demo en local
            bo.edu.uagrm.nexomrp.security.Rol rolAdmin = rolRepository.findByNombreIgnoreCase("ADMINISTRADOR")
                    .orElseGet(() -> rolRepository.save(new bo.edu.uagrm.nexomrp.security.Rol("ADMINISTRADOR")));

            String emailAdmin = "admin@nexomrp.local";
            bo.edu.uagrm.nexomrp.security.Usuario adminTenant = usuarioRepository.findByEmailIgnoreCase(emailAdmin)
                    .orElseGet(() -> new bo.edu.uagrm.nexomrp.security.Usuario("Admin", "Inquilino", emailAdmin, passwordEncoder.encode("Admin123!")));
            adminTenant.setEmpresaId(empresaDefault.getId());
            adminTenant.setPasswordHash(passwordEncoder.encode("Admin123!"));
            adminTenant.setActivo(true);
            adminTenant.setRoles(new java.util.HashSet<>(java.util.List.of(rolAdmin)));
            usuarioRepository.save(adminTenant);

        }
    }

    private void asegurarDatosFabrilesDemo() {
        if (articuloRepository.count() > 0) {
            return;
        }

        // 1. Unidades de Medida
        UnidadMedida und = unidadMedidaRepository.findAll().stream()
                .filter(u -> "und".equalsIgnoreCase(u.getSimbolo()) || "PZA".equalsIgnoreCase(u.getSimbolo()))
                .findFirst()
                .orElseGet(() -> unidadMedidaRepository.save(new UnidadMedida("Unidad", "und")));

        UnidadMedida kg = unidadMedidaRepository.findAll().stream()
                .filter(u -> "kg".equalsIgnoreCase(u.getSimbolo()))
                .findFirst()
                .orElseGet(() -> unidadMedidaRepository.save(new UnidadMedida("Kilogramo", "kg")));

        UnidadMedida m = unidadMedidaRepository.findAll().stream()
                .filter(u -> "m".equalsIgnoreCase(u.getSimbolo()))
                .findFirst()
                .orElseGet(() -> unidadMedidaRepository.save(new UnidadMedida("Metro", "m")));

        // 2. Almacenes
        Almacen almacen = almacenRepository.findAll().stream()
                .findFirst()
                .orElseGet(() -> {
                    Almacen alm = new Almacen("Almacén Central Planta");
                    alm.setActivo(true);
                    return almacenRepository.save(alm);
                });

        // 3. Artículos
        Articulo pt1 = new Articulo(und, "PT-SILLA-01", "Silla Ergonómica Ejecutiva", TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 4, new BigDecimal("120.00"));
        pt1.setClasificacionAbc(ClasificacionAbc.A);
        pt1.setLowLevelCode(0);
        pt1 = articuloRepository.save(pt1);

        Articulo pt2 = new Articulo(und, "PT-MESA-02", "Mesa de Reuniones Fabril", TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 6, new BigDecimal("250.00"));
        pt2.setClasificacionAbc(ClasificacionAbc.A);
        pt2.setLowLevelCode(0);
        pt2 = articuloRepository.save(pt2);

        Articulo se1 = new Articulo(und, "SE-ESTR-01", "Estructura Metálica Base", TipoArticulo.SUBENSAMBLE, OrigenArticulo.FABRICADO, 3, new BigDecimal("45.00"));
        se1.setClasificacionAbc(ClasificacionAbc.B);
        se1.setLowLevelCode(1);
        se1 = articuloRepository.save(se1);

        Articulo mp1 = new Articulo(m, "MP-MAD-01", "Madera Pino Tratada 2x2", TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 5, new BigDecimal("15.50"));
        mp1.setClasificacionAbc(ClasificacionAbc.B);
        mp1.setLowLevelCode(2);
        mp1 = articuloRepository.save(mp1);

        Articulo mp2 = new Articulo(kg, "MP-ACERO-01", "Tubo de Acero Laminado", TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 8, new BigDecimal("28.00"));
        mp2.setClasificacionAbc(ClasificacionAbc.A);
        mp2.setLowLevelCode(2);
        mp2 = articuloRepository.save(mp2);

        Articulo sum1 = new Articulo(und, "SUM-TORN-01", "Tornillos Autoperforantes 1/2", TipoArticulo.COMPONENTE, OrigenArticulo.COMPRADO, 2, new BigDecimal("0.25"));
        sum1.setClasificacionAbc(ClasificacionAbc.C);
        sum1.setLowLevelCode(2);
        sum1 = articuloRepository.save(sum1);

        // 4. Stock Físico
        Stock st1 = new Stock(pt1, almacen);
        st1.setCantidadDisponible(new BigDecimal("35.00"));
        stockRepository.save(st1);

        Stock st2 = new Stock(pt2, almacen);
        st2.setCantidadDisponible(new BigDecimal("12.00"));
        stockRepository.save(st2);

        Stock st3 = new Stock(se1, almacen);
        st3.setCantidadDisponible(new BigDecimal("25.00"));
        stockRepository.save(st3);

        Stock st4 = new Stock(mp1, almacen);
        st4.setCantidadDisponible(new BigDecimal("140.00"));
        stockRepository.save(st4);

        Stock st5 = new Stock(mp2, almacen);
        st5.setCantidadDisponible(new BigDecimal("80.00"));
        stockRepository.save(st5);

        Stock st6 = new Stock(sum1, almacen);
        st6.setCantidadDisponible(new BigDecimal("500.00"));
        stockRepository.save(st6);

        // 5. Pedidos de Clientes
        PedidoCliente ped1 = new PedidoCliente("PED-2026-001", "Distribuidora Andina SRL", LocalDate.now().plusDays(10));
        ped1.setEstado(EstadoPedido.CONFIRMADO);
        ped1.addDetalle(new PedidoClienteDetalle(pt1, new BigDecimal("20.00")));
        pedidoClienteRepository.save(ped1);

        PedidoCliente ped2 = new PedidoCliente("PED-2026-002", "Muebles del Valle Corp", LocalDate.now().plusDays(15));
        ped2.setEstado(EstadoPedido.EN_PRODUCCION);
        ped2.addDetalle(new PedidoClienteDetalle(pt2, new BigDecimal("8.00")));
        pedidoClienteRepository.save(ped2);

        PedidoCliente ped3 = new PedidoCliente("PED-2026-003", "Constructora Santa Cruz", LocalDate.now().plusDays(25));
        ped3.setEstado(EstadoPedido.CONFIRMADO);
        ped3.addDetalle(new PedidoClienteDetalle(pt1, new BigDecimal("15.00")));
        pedidoClienteRepository.save(ped3);

    }

    private void asegurarSuscripcionAvanzado(Empresa empresa, PlanSuscripcion plan) {
        Optional<SuscripcionEmpresa> suscripcionOpt = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId());
        if (suscripcionOpt.isEmpty()) {
            SuscripcionEmpresa suscripcion = new SuscripcionEmpresa(
                    empresa,
                    plan,
                    LocalDate.now().minusDays(1),
                    LocalDate.now().plusYears(10),
                    "ACTIVA",
                    "MENSUAL",
                    "SISTEMA",
                    BigDecimal.ZERO
            );
            suscripcionEmpresaRepository.save(suscripcion);
        } else {
            SuscripcionEmpresa s = suscripcionOpt.get();
            s.setPlan(plan);
            s.setEstado("ACTIVA");
            s.setFechaFin(LocalDate.now().plusYears(10));
            suscripcionEmpresaRepository.save(s);
        }
    }

    /** Crea o actualiza un plan; el primer nombre es el vigente y los demás, nombres anteriores. */
    private PlanSuscripcion asegurarPlan(String[] nombres, Integer usuarios, Integer articulos, Integer almacenes,
            boolean backups, boolean vozIa, String mensual, String anual, java.util.Set<String> modulos,
            String descripcion) {
        PlanSuscripcion plan = java.util.Arrays.stream(nombres)
                .map(planSuscripcionRepository::findByNombreIgnoreCase)
                .flatMap(Optional::stream)
                .findFirst()
                .orElseGet(PlanSuscripcion::new);
        plan.setNombre(nombres[0]);
        plan.setDescripcion(descripcion);
        plan.setMaxUsuarios(usuarios);
        plan.setMaxArticulos(articulos);
        plan.setMaxAlmacenes(almacenes);
        plan.setBackupsAutomaticos(backups);
        plan.setReportesVozIa(vozIa);
        plan.setPrecioMensual(new BigDecimal(mensual));
        plan.setPrecioAnual(new BigDecimal(anual));
        plan.setModulos(new java.util.HashSet<>(modulos));
        return planSuscripcionRepository.save(plan);
    }

    private static java.util.Set<String> union(java.util.Set<String> base, String... extra) {
        java.util.Set<String> resultado = new java.util.HashSet<>(base);
        resultado.addAll(java.util.List.of(extra));
        return java.util.Set.copyOf(resultado);
    }
}
